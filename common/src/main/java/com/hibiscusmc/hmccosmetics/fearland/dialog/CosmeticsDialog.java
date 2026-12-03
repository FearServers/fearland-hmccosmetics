package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.api.HMCCosmeticsAPI;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.fearland.Card;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewService;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;

/**
 * The {@code /cosmeticos [categoria]} dialog: the native Minecraft dialog drawn with the art of the /vip dialog
 * (see {@link DialogPainter}). It reads and changes state only through the HMCCosmetics API, so permissions,
 * persistence and the per-server category switch (fearland.yml) stay where they are.
 *
 * <p>The action slots and the mount use {@link DialogActions.Services}; {@link #actions(DialogActions)} can replace it.
 */
public final class CosmeticsDialog implements FearlandFeature {

    private static volatile CosmeticsDialog instance;
    private static volatile DialogActions pluggedActions;

    private Plugin plugin;
    private DialogArt art;
    private volatile DialogConfig config;
    private volatile DialogActions fallback;

    /** The running dialog, or null before the plugin enabled it. */
    public static @Nullable CosmeticsDialog get() {
        return instance;
    }

    /** The integrator's hook: EmoteService/EmojiService for {@code use}, MountService for the mount. Null restores the default. */
    public static void actions(@Nullable DialogActions actions) {
        pluggedActions = actions;
    }

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        this.art = DialogArt.bundled();
        reload();
        PluginCommand command = plugin.getServer().getPluginCommand("cosmeticos");
        if (command == null) {
            plugin.getLogger().warning("The /cosmeticos command is not declared; the dialog cannot be opened.");
        } else {
            CosmeticsCommand executor = new CosmeticsCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        instance = this;
    }

    @Override
    public void stop() {
        instance = null;
        if (plugin == null) return;
        PluginCommand command = plugin.getServer().getPluginCommand("cosmeticos");
        if (command != null) {
            command.setExecutor(null);
            command.setTabCompleter(null);
        }
    }

    /** Re-reads {@code dialog.yml}. */
    @Override
    public void reload() {
        config = DialogConfig.load(new File(plugin.getDataFolder(), "dialog.yml"));
        fallback = new DialogActions.Services();
    }

    @NotNull DialogConfig config() {
        return config;
    }

    private @NotNull DialogActions actions() {
        DialogActions plugged = pluggedActions;
        return plugged != null ? plugged : fallback;
    }

    /**
     * Opens the main menu, or the card named {@code card}: the id or title of a card ("combate") or of one of its
     * categories ("auras", an id of fearland.yml) when it exists.
     */
    public void open(@NotNull Player player, @Nullable String card) {
        if (card == null || card.isBlank()) {
            open(player, DialogView.menu());
            return;
        }
        Card found = DialogCategories.find(card, config);
        if (found == null) {
            player.sendMessage(config.text("feedback.unknown-category", "category", card));
            open(player, DialogView.menu());
        } else {
            open(player, DialogView.of(found));
        }
    }

    /** Draws {@code view} with fresh state and shows it, replacing any dialog the player has open. */
    public void open(@NotNull Player player, @NotNull DialogView view) {
        CosmeticUser user = HMCCosmeticsAPI.getUser(player.getUniqueId());
        if (user == null) {
            player.sendMessage(config.text("feedback.loading"));
            return;
        }
        DialogView shown = view;
        if (view.card() != null && !view.card().available(FearlandSettings.get()::enabled)) {
            player.sendMessage(config.text("feedback.unavailable", "category", config.title(view.card())));
            shown = DialogView.menu();
        }
        DialogModel model = DialogModel.of(user, config, actions().mounted(player));
        Session session = new Session(shown);
        DialogPainter painter = new DialogPainter(art, config, shown, player.getUniqueId(), session);
        player.showDialog(DialogScreen.dialog(art, config, DialogPages.render(painter, model, session)));
    }

    /** One drawn page: its buttons come back here and redraw the same view. */
    private final class Session implements DialogPainter.Navigation, DialogPages.Handlers {

        private final DialogView view;

        Session(DialogView view) {
            this.view = view;
        }

        @Override
        public void open(@NotNull Player player, @NotNull DialogView next) {
            CosmeticsDialog.this.open(player, next);
        }

        @Override
        public void close(@NotNull Player player) {
            player.closeDialog();
        }

        @Override
        public void equip(@NotNull Player player, @NotNull String id) {
            Cosmetic cosmetic = HMCCosmeticsAPI.getCosmetic(id);
            CosmeticUser user = HMCCosmeticsAPI.getUser(player.getUniqueId());
            if (!usable(player, cosmetic, user)) return;
            HMCCosmeticsAPI.equipCosmetic(user, cosmetic);
            redraw(player);
        }

        @Override
        public void remove(@NotNull Player player, @NotNull String id) {
            Cosmetic cosmetic = HMCCosmeticsAPI.getCosmetic(id);
            CosmeticUser user = HMCCosmeticsAPI.getUser(player.getUniqueId());
            if (cosmetic == null) {
                player.sendMessage(config.text("feedback.gone"));
            } else if (user != null) {
                Cosmetic worn = user.getCosmetic(cosmetic.getSlot());
                if (worn != null && worn.getId().equals(cosmetic.getId())) HMCCosmeticsAPI.unequipCosmetic(user, cosmetic.getSlot());
            }
            redraw(player);
        }

        @Override
        public void preview(@NotNull Player player, @NotNull String id) {
            Cosmetic cosmetic = HMCCosmeticsAPI.getCosmetic(id);
            if (cosmetic == null) {
                player.sendMessage(config.text("feedback.gone"));
                CosmeticsDialog.this.open(player, view);
                return;
            }
            Category category = Category.of(cosmetic.getSlot());
            if (category != null && !FearlandSettings.get().enabled(category)) {
                player.sendMessage(config.text("feedback.unavailable", "category", config.title(category)));
                CosmeticsDialog.this.open(player, view);
                return;
            }
            player.closeDialog(); // the player has to see the world to see the preview
            if (!PreviewService.preview(player, id)) {
                player.sendMessage(config.text("feedback.preview-failed", "name", DialogText.nameOf(cosmetic)));
            }
        }

        @Override
        public void use(@NotNull Player player, @NotNull String id) {
            Cosmetic cosmetic = HMCCosmeticsAPI.getCosmetic(id);
            CosmeticUser user = HMCCosmeticsAPI.getUser(player.getUniqueId());
            if (!usable(player, cosmetic, user)) return;
            if (cosmetic instanceof FearlandCosmetic fearland) {
                player.closeDialog(); // the animation or the emoji is the answer: nothing should stay over it
                actions().use(player, fearland);
            } else {
                CosmeticsDialog.this.open(player, view);
            }
        }

        @Override
        public void summon(@NotNull Player player) {
            player.closeDialog();
            actions().summon(player);
        }

        @Override
        public void dismiss(@NotNull Player player) {
            actions().dismiss(player);
            redraw(player);
        }

        /**
         * Draws the page again from the player's cosmetics as they are one tick later: whatever equipping or removing
         * set off (an accessory replacing another, a mount leaving) has finished, and the model is read anew.
         */
        private void redraw(Player player) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) CosmeticsDialog.this.open(player, view);
            });
        }

        /** The click may be minutes old: the cosmetic, the permission and the server's switch are checked again. */
        private boolean usable(Player player, @Nullable Cosmetic cosmetic, @Nullable CosmeticUser user) {
            if (user == null) {
                player.sendMessage(config.text("feedback.loading"));
                return false;
            }
            if (cosmetic == null) {
                player.sendMessage(config.text("feedback.gone"));
                CosmeticsDialog.this.open(player, view);
                return false;
            }
            Category category = Category.of(cosmetic.getSlot());
            if (category != null && !FearlandSettings.get().enabled(category)) {
                player.sendMessage(config.text("feedback.unavailable", "category", config.title(category)));
                CosmeticsDialog.this.open(player, view);
                return false;
            }
            if (!user.canEquipCosmetic(cosmetic)) {
                player.sendMessage(config.text("feedback.locked", "name", DialogText.nameOf(cosmetic)));
                CosmeticsDialog.this.open(player, view);
                return false;
            }
            return true;
        }
    }
}
