package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.api.HMCCosmeticsAPI;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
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
 * <p>Integration: the action slots and the mount need the effects and entities features; they plug in through
 * {@link #actions(DialogActions)}. Without it the buttons tell the player the action is not available yet.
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
        fallback = new DialogActions.Feedback(config);
    }

    @NotNull DialogConfig config() {
        return config;
    }

    private @NotNull DialogActions actions() {
        DialogActions plugged = pluggedActions;
        return plugged != null ? plugged : fallback;
    }

    /** Opens the list of categories, or the category {@code id} (a category id of fearland.yml, or its title) when it exists. */
    public void open(@NotNull Player player, @Nullable String category) {
        if (category == null || category.isBlank()) {
            open(player, DialogView.categories());
            return;
        }
        Category found = DialogCategories.find(category, config);
        if (found == null) {
            player.sendMessage(config.text("feedback.unknown-category", "category", category));
            open(player, DialogView.categories());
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
        if (view.category() != null && !FearlandSettings.get().enabled(view.category())) {
            player.sendMessage(config.text("feedback.unavailable", "category", config.title(view.category())));
            shown = DialogView.categories();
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
            CosmeticsDialog.this.open(player, view);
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
            CosmeticsDialog.this.open(player, view);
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
            CosmeticsDialog.this.open(player, view);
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
