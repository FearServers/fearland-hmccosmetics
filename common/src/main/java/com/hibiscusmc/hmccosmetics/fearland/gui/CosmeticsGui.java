package com.hibiscusmc.hmccosmetics.fearland.gui;

import br.fearland.paper.dialog.Sheet;
import br.fearland.core.Services;
import br.fearland.essentials.texture.LiteTexture;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import br.fearland.paper.dialog.DialogArt;
import br.fearland.paper.dialog.DialogScreen;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.situation.Situations;
import com.hibiscusmc.hmccosmetics.fearland.Permissions;
import com.hibiscusmc.hmccosmetics.fearland.effect.ViewerPrefs;
import com.hibiscusmc.hmccosmetics.fearland.service.AdminCommands;
import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Notice;
import com.hibiscusmc.hmccosmetics.fearland.gui.GuiState.Tab;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * The {@code /cosmeticos [colecao|loja|presets|top]} dialog: the native Minecraft dialog drawn in glyphs (see
 * {@link Pages}). It talks to the backend only through {@link CosmeticsService}; every click asks the backend and
 * redraws from what it answers, and futures come back to the main thread before anything touches Bukkit.
 */
public final class CosmeticsGui implements FearlandFeature, Actions {

    private static volatile CosmeticsGui instance;

    private Plugin plugin;
    private Spin spin;
    private java.util.Set<String> turnable = java.util.Set.of();
    private DialogArt art;
    private SampleArt samples;
    private Tips tips;
    private final java.util.Map<java.util.UUID, Integer> drawn = new java.util.concurrent.ConcurrentHashMap<>();

    /** The running GUI, or null before the plugin enabled it. */
    public static @Nullable CosmeticsGui get() {
        return instance;
    }

    @Override
    public void start(@NotNull Plugin plugin) {
        spin = new Spin(plugin);
        turnable = turnable(plugin);
        this.plugin = plugin;
        this.art = GuiArt.bundled();
        this.samples = SampleArt.bundled();
        this.tips = new ItemTips(samples, art);
        PluginCommand command = plugin.getServer().getPluginCommand("cosmeticos");
        if (command == null) {
            plugin.getLogger().warning("The /cosmeticos command is not declared; the dialog cannot be opened.");
        } else {
            Executor executor = new Executor();
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        instance = this;
    }

    @Override
    public void stop() {
        instance = null;
        if (spin != null) spin.stopAll();
        drawn.clear();
        if (plugin == null) return;
        PluginCommand command = plugin.getServer().getPluginCommand("cosmeticos");
        if (command != null) {
            command.setExecutor(null);
            command.setTabCompleter(null);
        }
    }

    /** Opens the dialog on {@code tab}. */
    public void open(@NotNull Player player, @NotNull Tab tab) {
        open(player, GuiState.of(tab));
    }

    @Override
    public void open(@NotNull Player player, @NotNull GuiState state) {
        CosmeticsService service = service(player);
        if (service == null) return;
        show(player, state);
    }

    /** Draws {@code state} with fresh data and shows it, replacing any dialog the player has open. */
    private void show(@NotNull Player player, @NotNull GuiState state) {
        show(player, state, true);
    }

    private void show(@NotNull Player player, @NotNull GuiState state, boolean warm) {
        if (!player.isOnline()) return;
        CosmeticsService service = service(player);
        if (service == null) return;
        int generation = drawn.merge(player.getUniqueId(), 1, Integer::sum); // any later draw makes a pending skin redraw stale
        // a collection hidden by a reload while it was open: back to the categories
        if (state.collection() != null && !service.collections().containsKey(state.collection())) state = state.withCollection(null);
        GuiState shown = state;
        try {
            Snapshot snap = Snapshot.collect(service, player, shown, Instant.now());
            if (BedrockList.is(player.getUniqueId())) {
                BedrockList.show(player, this, snap, shown);
                return;
            }
            Sheet sheet = Pages.sheet(art, shown);
            Painter painter = new Painter(sheet, samples, tips, this, snap, shown, player.getUniqueId());
            if (player.getProtocolVersion() >= Spin.MIN_PROTOCOL && FearlandSettings.get().girar() && !lite(player)) painter.turns = turnable::contains;
            painter.busy = busy(player);
            Pages.draw(painter);
            if (painter.turning == null) {
                spin.stop(player);
                player.showDialog(DialogScreen.dialog(art, Texts.t("gui.titulo"), sheet));
            } else {
                var item = Spin.item(painter.turning);
                spin.start(player, item);
                player.showDialog(Spin.dialog(art, Texts.t("gui.titulo"), sheet, item));
            }
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "could not draw /cosmeticos for " + player.getName(), e);
            player.sendMessage(net.kyori.adventure.text.Component.text(Texts.t("gui.erro.abrir"), net.kyori.adventure.text.format.NamedTextColor.RED));
        }
    }

    private @Nullable CosmeticsService service(@NotNull Player player) {
        try {
            return CosmeticsService.get();
        } catch (IllegalStateException e) {
            player.sendMessage(net.kyori.adventure.text.Component.text(Texts.t("gui.erro.iniciando"), net.kyori.adventure.text.format.NamedTextColor.RED));
            return null;
        }
    }

    private void mainThread(@NotNull Runnable run) {
        if (Bukkit.isPrimaryThread()) run.run();
        else plugin.getServer().getScheduler().runTask(plugin, run);
    }

    // ---- actions

    private @NotNull GuiState with(@NotNull GuiState state, @NotNull String text, boolean good) {
        return state.withNotice(new Notice(text, good));
    }

    private @NotNull String nameOf(@NotNull CosmeticsService service, @NotNull String id) {
        return service.entry(id).map(CatalogEntry::name).orElse(id);
    }

    @Override
    public void equip(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {
        CosmeticsService service = service(player);
        if (service == null) return;
        // Equipar is never a blind toggle: a stale "Equipar" that arrives when the item is already worn does nothing (CDR-21)
        if (service.state(player, cosmeticId) == OwnState.EQUIPPED) {
            open(player, state);
            return;
        }
        EquipResult result = service.toggle(player, cosmeticId);
        String name = nameOf(service, cosmeticId);
        GuiState next = switch (result) {
            case EQUIPPED -> with(state, Texts.t("gui.aviso.equipado", name), true);
            case REMOVED -> with(state, Texts.t("gui.aviso.removido", name), true);
            case NOT_OWNED -> with(state, Texts.t("gui.aviso.sem-cosmetico", name), false);
            case UNAVAILABLE_HERE -> with(state, Texts.t("gui.aviso.indisponivel-aqui"), false);
            case UNKNOWN -> with(state, Texts.t("gui.aviso.desconhecido"), false);
        };
        // turned on in "Meu visual": it shows on the player right away
        if (result == EquipResult.EQUIPPED && state.tab() == Tab.VISUAL && showOnMe(player, next, cosmeticId)) return;
        open(player, next);
    }

    /** Removes {@code cosmeticId} only when worn (CDR-21); the lists redraw from the backend, so a stale click finds it gone. */
    @Override
    public void unequip(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {
        CosmeticsService service = service(player);
        if (service == null) return;
        boolean removed = service.unequip(player, cosmeticId);
        String name = nameOf(service, cosmeticId);
        open(player, removed ? with(state, Texts.t("gui.aviso.removido", name), true) : state);
    }

    /**
     * The click of "Confirmar" (CDR-16). The question is gone from the state before anything runs, so a second click
     * on the same redraw cannot ask again; what the player was shown is checked against the backend first, and only
     * then the existing service call runs (it charges once and refuses a purchase already in flight).
     */
    @Override
    public void confirm(@NotNull Player player, @NotNull GuiState state) {
        Confirm c = state.confirm();
        CosmeticsService service = service(player);
        if (c == null || service == null) return;
        GuiState page = state.withConfirm(null);
        String refusal = Confirmations.refusal(service, player, c, Instant.now());
        if (refusal != null) {
            open(player, with(page, refusal, false));
            return;
        }
        switch (c.kind()) {
            case BUY -> buy(player, page, c.id());
            case UNLOCK -> unlockPreset(player, page, c.slot());
            case UPDATE -> savePreset(player, page, c.slot(), true);
        }
    }

    private void buy(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {
        CosmeticsService service = service(player);
        if (service == null) return;
        String name = nameOf(service, cosmeticId);
        long clicked = System.nanoTime();
        finish(player, state, () -> service.buy(player, cosmeticId), result -> switch (result) {
            case SUCCESS -> {
                GuiState done = with(state, Texts.t("gui.aviso.comprou", name), true);
                // bought in the Loja: the piece shows on the player right away (CMN-05), while they are still looking
                if (state.tab() != Tab.LOJA || System.nanoTime() - clicked > REDRAW_WINDOW_NANOS) yield done;
                yield showOnMe(player, done, cosmeticId) ? null : done;
            }
            case ALREADY_OWNED -> with(state, Texts.t("gui.aviso.ja-tem", name), false);
            case INSUFFICIENT_FUNDS -> with(state, Texts.t("gui.aviso.saldo"), false);
            case NOT_FOR_SALE -> with(state, Texts.t("gui.aviso.nao-vende", name), false);
            case IN_PROGRESS -> with(state, Texts.t("gui.aviso.em-andamento"), false);
            case ECONOMY_UNAVAILABLE -> with(state, Texts.t("gui.aviso.economia"), false);
            case FAILED -> with(state, Texts.t("gui.aviso.falhou"), false);
            case UNCERTAIN -> uncertain(player, state, PurchaseResult.reference(player.getUniqueId(), cosmeticId));
        });
    }

    /** The header line is one short row (the text is cut to fit), so the full message with the reference goes to the chat too. */
    private @NotNull GuiState uncertain(@NotNull Player player, @NotNull GuiState state, @NotNull String reference) {
        player.sendMessage(net.kyori.adventure.text.Component.text(Texts.t("gui.aviso.incerto-chat", reference),
            net.kyori.adventure.text.format.NamedTextColor.RED));
        return with(state, Texts.t("gui.aviso.incerto"), false);
    }

    private void unlockPreset(@NotNull Player player, @NotNull GuiState state, int slot) {
        CosmeticsService service = service(player);
        if (service == null) return;
        finish(player, state, () -> service.unlockPreset(player, slot), result -> switch (result) {
            case SUCCESS -> with(state, Texts.t("gui.aviso.preset-desbloqueado", slot), true);
            case ALREADY_OWNED -> with(state, Texts.t("gui.aviso.preset-ja"), false);
            case INSUFFICIENT_FUNDS -> with(state, Texts.t("gui.aviso.saldo"), false);
            case NOT_FOR_SALE -> with(state, Texts.t("gui.aviso.preset-nao-vende"), false);
            case IN_PROGRESS -> with(state, Texts.t("gui.aviso.em-andamento"), false);
            case ECONOMY_UNAVAILABLE -> with(state, Texts.t("gui.aviso.economia"), false);
            case FAILED -> with(state, Texts.t("gui.aviso.preset-falhou"), false);
            case UNCERTAIN -> uncertain(player, state, PurchaseResult.presetReference(player.getUniqueId(), slot));
        });
    }

    /** Saves in an empty slot at once; overwriting a saved preset goes through {@link #confirm} ({@code updated} true). */
    @Override
    public void savePreset(@NotNull Player player, @NotNull GuiState state, int slot) {
        savePreset(player, state, slot, false);
    }

    private void savePreset(@NotNull Player player, @NotNull GuiState state, int slot, boolean updated) {
        CosmeticsService service = service(player);
        if (service == null) return;
        finish(player, state, () -> service.savePreset(player, slot), ok -> ok
                ? with(state, Texts.t(updated ? "gui.aviso.preset-atualizado" : "gui.aviso.preset-salvo", slot), true)
                : with(state, Texts.t("gui.aviso.preset-nao-salvou"), false));
    }

    @Override
    public void applyPreset(@NotNull Player player, @NotNull GuiState state, int slot) {
        CosmeticsService service = service(player);
        if (service == null) return;
        finish(player, state, () -> service.applyPreset(player, slot), count -> count > 0
                ? with(state, Texts.t("gui.aviso.preset-equipado", slot, count), true)
                : with(state, Texts.t("gui.aviso.preset-vazio"), false));
    }

    @Override
    public void activate(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {
        CosmeticsService service = service(player);
        if (service == null) return;
        if (!service.entry(cosmeticId).map(e -> service.enabledHere(e.category())).orElse(false)) {
            open(player, with(state, Texts.t("gui.aviso.indisponivel-aqui"), false));
            return;
        }
        service.activateCapsule(player, cosmeticId).thenAccept(spent -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (spent && service.state(player, cosmeticId) != OwnState.EQUIPPED) equip(player, state, cosmeticId);
            else open(player, state);
        }));
    }

    @Override
    public void preview(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {
        if (service(player) != null && !showOnMe(player, state, cosmeticId)) {
            open(player, with(state, Texts.t("gui.erro.previa"), false));
        }
    }

    /**
     * Closes the panel and shows the piece on the player; a click or the timeout brings the dialog back on
     * {@code state}. False when it cannot be shown now (in combat, in a match, or no preview).
     */
    private boolean showOnMe(@NotNull Player player, @NotNull GuiState state, @NotNull String cosmeticId) {
        CosmeticsService service = service(player);
        if (service == null || busy(player) || !service.preview(player, cosmeticId, () -> open(player, state))) return false;
        spin.stop(player);
        player.closeDialog(); // the NPC preview is in the world: get the dialog out of the way
        return true;
    }

    /** An answer later than this after the click is told in the chat: the player may have closed the dialog meanwhile. */
    private static final long REDRAW_WINDOW_NANOS = java.util.concurrent.TimeUnit.SECONDS.toNanos(2);

    /**
     * Runs a backend call that answers later, then redraws on the main thread with what it said. Paper cannot say
     * whether the player still has the dialog open, so the dialog is redrawn only when the answer arrives within
     * 2 s of the click; later answers are sent to the chat instead of forcing the dialog open again.
     */
    private <T> void finish(@NotNull Player player, @NotNull GuiState state, @NotNull Supplier<CompletableFuture<T>> call,
                            @NotNull java.util.function.Function<T, GuiState> next) {
        long clicked = System.nanoTime();
        CompletableFuture<T> future;
        try {
            future = call.get();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "cosmetics action failed", e);
            open(player, with(state, Texts.t("gui.erro.generico"), false));
            return;
        }
        future.whenComplete((value, error) -> mainThread(() -> {
            GuiState result;
            if (error != null) {
                plugin.getLogger().log(Level.WARNING, "cosmetics action failed", error);
                result = with(state, Texts.t("gui.erro.generico"), false);
            } else {
                result = next.apply(value);
            }
            if (result != null) reply(player, result, System.nanoTime() - clicked <= REDRAW_WINDOW_NANOS);
        }));
    }

    private void reply(@NotNull Player player, @NotNull GuiState result, boolean redraw) {
        if (redraw) {
            open(player, result);
            return;
        }
        Notice notice = result.notice();
        if (notice != null && player.isOnline()) {
            player.sendMessage(net.kyori.adventure.text.Component.text(notice.text(),
                notice.good() ? net.kyori.adventure.text.format.NamedTextColor.GREEN : net.kyori.adventure.text.format.NamedTextColor.RED));
        }
    }

    /** The Lite texture shows the sample, still (ESTILO.md). */
    private static boolean lite(Player player) {
        return Services.find(LiteTexture.class).map(lite -> lite.uses(player.getUniqueId())).orElse(false);
    }

    /** In combat or in a match (the same rule that hides what is worn). */
    private static boolean busy(Player player) {
        return Situations.hides(player.getUniqueId(), CosmeticSlot.BACKPACK);
    }

    private static java.util.Set<String> turnable(Plugin plugin) {
        try (var in = plugin.getResource("fearland/spin.txt")) {
            return in == null ? java.util.Set.of() : new java.util.HashSet<>(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** A click on a shop mannequin: asks to buy, or puts the piece on and off. */
    private void fromMannequin(@NotNull Player player, @NotNull String id) {
        CosmeticsService service = service(player);
        CatalogEntry entry = service == null ? null : service.entry(id).orElse(null);
        if (entry == null) return;
        GuiState shop = GuiState.of(Tab.LOJA);
        if (service.state(player, id) == OwnState.LOCKED) {
            MannequinConfirm.ask(plugin, service, player, entry);
            return;
        }
        EquipResult result = service.toggle(player, id);
        if (result == EquipResult.EQUIPPED || result == EquipResult.REMOVED) {
            String key = result == EquipResult.EQUIPPED ? "gui.aviso.equipado" : "gui.aviso.removido";
            player.sendActionBar(net.kyori.adventure.text.Component.text(Texts.t(key, entry.name())));
        } else {
            open(player, shop);
        }
    }

    // ---- command

    private final class Executor implements TabExecutor {
        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
            if (args.length > 1 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("manequim")) {
                com.hibiscusmc.hmccosmetics.fearland.mannequin.MannequinFeature.admin(sender, java.util.Arrays.copyOfRange(args, 2, args.length));
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("admin")) {
                AdminCommands.run(plugin, sender, java.util.Arrays.copyOfRange(args, 1, args.length));
                return true;
            }
            if (!(sender instanceof Player player)) {
                sender.sendMessage(Texts.t("gui.erro.so-jogador"));
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("efeitos")) {
                ViewerPrefs.Intensity intensity = ViewerPrefs.Intensity.byId(args.length > 1 ? args[1] : null);
                ViewerPrefs.Prefs prefs = ViewerPrefs.get(player.getUniqueId());
                if (intensity == null) say(player, NamedTextColor.GRAY, Texts.t("gui.efeitos.uso", label, prefs.intensity().id()));
                else save(player, new ViewerPrefs.Prefs(intensity, prefs.showOthers()), Texts.t("gui.efeitos." + intensity.id()));
                return true;
            }
            if (args.length > 0 && args[0].equalsIgnoreCase("outros")) {
                ViewerPrefs.Prefs prefs = ViewerPrefs.get(player.getUniqueId());
                String choice = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (choice.equals("mostrar")) save(player, new ViewerPrefs.Prefs(prefs.intensity(), true), Texts.t("gui.outros.mostrar"));
                else if (choice.equals("ocultar")) save(player, new ViewerPrefs.Prefs(prefs.intensity(), false), Texts.t("gui.outros.ocultar"));
                else say(player, NamedTextColor.GRAY, Texts.t("gui.outros.uso", label, prefs.showOthers() ? "mostrar" : "ocultar"));
                return true;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("manequim")) {
                com.hibiscusmc.hmccosmetics.fearland.mannequin.MannequinFeature.click(player, args[1], id -> fromMannequin(player, id));
                return true;
            }
            Tab tab = Tab.VISUAL;
            if (args.length > 0) {
                String word = args[0].toLowerCase(Locale.ROOT);
                Tab found = word.equals("conjuntos") ? Tab.PRESETS : Tab.byId(word);
                if (found == null) {
                    player.sendMessage(net.kyori.adventure.text.Component.text(Texts.t("gui.erro.uso", label), net.kyori.adventure.text.format.NamedTextColor.RED));
                    return true;
                }
                tab = found;
            }
            open(player, tab);
            return true;
        }

        @Override
        public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
            List<String> out = new ArrayList<>();
            if (args.length >= 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("manequim")) {
                return com.hibiscusmc.hmccosmetics.fearland.mannequin.MannequinFeature.complete(sender, java.util.Arrays.copyOfRange(args, 2, args.length));
            }
            if (args.length >= 1 && args[0].equalsIgnoreCase("admin")) {
                List<String> values = new ArrayList<>(AdminCommands.complete(sender, java.util.Arrays.copyOfRange(args, 1, args.length)));
                if (args.length == 2 && "manequim".startsWith(args[1].toLowerCase(Locale.ROOT)) && sender.hasPermission(Permissions.ADMIN)) values.add("manequim");
                return values;
            }
            if (args.length == 1) {
                for (Tab t : Tab.values()) if (t != Tab.PRESETS && t.id().startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(t.id());
                for (String sub : List.of("conjuntos", "efeitos", "outros")) if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(sub);
                if ("admin".startsWith(args[0].toLowerCase(Locale.ROOT)) && sender.hasPermission(Permissions.ADMIN)) out.add("admin");
            }
            if (args.length == 2) {
                List<String> values = args[0].equalsIgnoreCase("efeitos") ? List.of("completa", "reduzida", "desativada")
                    : args[0].equalsIgnoreCase("outros") ? List.of("mostrar", "ocultar") : List.of();
                for (String value : values) if (value.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(value);
            }
            return out;
        }

        private void save(Player player, ViewerPrefs.Prefs prefs, String done) {
            CosmeticsService service = service(player);
            if (service == null) return;
            service.effectPrefs(player, prefs).thenAccept(saved -> Bukkit.getScheduler().runTask(plugin, () -> {
                say(player, NamedTextColor.GREEN, done);
                if (!saved) say(player, NamedTextColor.RED, Texts.t("gui.efeitos.nao-salvou"));
            }));
        }

        private void say(Player player, NamedTextColor color, String text) {
            player.sendMessage(net.kyori.adventure.text.Component.text(text, color));
        }
    }
}
