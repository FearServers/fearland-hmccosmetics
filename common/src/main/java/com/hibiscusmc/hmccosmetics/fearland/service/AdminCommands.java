package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.HMCCosmeticsPlugin;
import com.hibiscusmc.hmccosmetics.fearland.Permissions;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * {@code /cosmeticos admin ...}: the Vitrine admin subcommands (permission {@code fearland.cosmetics.admin}).
 * {@link #parse} is the pure argument validation; {@link #run} executes it against {@link ShowcaseAdminService}
 * (JDBC off the main thread, the reply back on it). Messages are MiniMessage in Portuguese with the FearLand palette.
 */
public final class AdminCommands {

    static final String HIGHLIGHT = "#fcc850";
    static final String BODY = "#cbd1d7";
    static final String SECONDARY = "#848c94";
    static final String ERROR = "#e22c27";

    static final List<String> SUBCOMMANDS = List.of("reroll", "forcar", "vitrine", "automatico", "status", "recarregar", "capsula");

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private AdminCommands() {
    }

    /** What a command line asks for; {@code INVALID} carries the usage or the reason in {@code error}. */
    enum Kind { REROLL, FORCE, SET, AUTOMATIC, STATUS, RELOAD, CAPSULE, INVALID }

    record Parsed(@NotNull Kind kind, int slot, String id, @NotNull List<String> ids, String error) {
        static Parsed of(Kind kind) {
            return new Parsed(kind, 0, null, List.of(), null);
        }

        static Parsed invalid(String error) {
            return new Parsed(Kind.INVALID, 0, null, List.of(), error);
        }
    }

    /** Validates the syntax of the arguments after {@code admin}: counts and the slot number. Existence is checked atomically in the service. */
    static @NotNull Parsed parse(@NotNull String[] args) {
        if (args.length == 0) return Parsed.invalid("Uso: /cosmeticos admin <" + String.join("|", SUBCOMMANDS) + ">");
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reroll", "automatico", "status", "recarregar" -> {
                if (args.length != 1) return Parsed.invalid("Uso: /cosmeticos admin " + sub);
                return Parsed.of(switch (sub) {
                    case "reroll" -> Kind.REROLL;
                    case "automatico" -> Kind.AUTOMATIC;
                    case "status" -> Kind.STATUS;
                    default -> Kind.RELOAD;
                });
            }
            case "forcar" -> {
                if (args.length != 3) return Parsed.invalid("Uso: /cosmeticos admin forcar <slot 1-4> <cosmetico>");
                int slot;
                try {
                    slot = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    return Parsed.invalid("O slot tem de ser um número de 1 a " + ShowcaseResolver.SLOTS + ".");
                }
                if (slot < 1 || slot > ShowcaseResolver.SLOTS) return Parsed.invalid("O slot tem de ser de 1 a " + ShowcaseResolver.SLOTS + ".");
                return new Parsed(Kind.FORCE, slot, args[2], List.of(), null);
            }
            case "vitrine" -> {
                if (args.length != ShowcaseResolver.SLOTS + 1) {
                    return Parsed.invalid("Uso: /cosmeticos admin vitrine <id1> <id2> <id3> <id4>");
                }
                return new Parsed(Kind.SET, 0, null, List.of(args).subList(1, args.length), null);
            }
            case "capsula" -> {
                int amount = 1;
                if (args.length == 4) {
                    try {
                        amount = Integer.parseInt(args[3]);
                    } catch (NumberFormatException e) {
                        amount = 0;
                    }
                }
                if (args.length < 3 || args.length > 4 || amount < 1 || amount > 100) {
                    return Parsed.invalid("Uso: /cosmeticos admin capsula <jogador> <extra> [quantidade de 1 a 100]");
                }
                return new Parsed(Kind.CAPSULE, amount, args[2], List.of(args[1]), null);
            }
            default -> {
                return Parsed.invalid("Subcomando desconhecido. Uso: /cosmeticos admin <" + String.join("|", SUBCOMMANDS) + ">");
            }
        }
    }

    // ---- execution

    /** Handles {@code /cosmeticos admin <args>} ({@code args} excludes "admin"). Main thread. */
    public static void run(@NotNull Plugin plugin, @NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission(Permissions.ADMIN)) {
            sender.sendMessage(error("Você não tem permissão para isto."));
            return;
        }
        ShowcaseAdminService admin = adminOrNull();
        if (admin == null) {
            sender.sendMessage(error("Os cosméticos não estão ativos neste servidor."));
            return;
        }
        Parsed parsed = parse(args);
        String by = sender.getName();
        switch (parsed.kind()) {
            case INVALID -> sender.sendMessage(error(parsed.error()));
            case STATUS -> sender.sendMessage(status(admin.status(Instant.now()), Instant.now(), catalog()));
            case REROLL -> answer(plugin, sender, admin, admin.reroll(by), "Nova seleção gerada.");
            case AUTOMATIC -> answer(plugin, sender, admin, admin.automatic(by), "Vitrine automática outra vez.");
            case FORCE -> answer(plugin, sender, admin, admin.force(parsed.slot(), parsed.id(), by), "Slot " + parsed.slot() + " atualizado.");
            case SET -> answer(plugin, sender, admin, admin.set(parsed.ids(), by), "Vitrine manual definida.");
            case RELOAD -> reload(plugin, sender, admin);
            case CAPSULE -> capsule(plugin, sender, parsed.ids().getFirst(), parsed.id(), parsed.slot());
        }
    }

    private static void capsule(Plugin plugin, CommandSender sender, String name, String id, int amount) {
        var target = org.bukkit.Bukkit.getOfflinePlayerIfCached(name);
        var grants = br.fearland.core.Services.find(br.fearland.cosmetics.api.CosmeticGrants.class).orElse(null);
        if (target == null || grants == null) {
            sender.sendMessage(error(target == null ? "Não conheço esse jogador." : "As cápsulas não estão ativas neste servidor."));
            return;
        }
        var all = CompletableFuture.completedFuture(br.fearland.cosmetics.api.CosmeticGrants.Grant.GRANTED);
        for (int i = 0; i < amount; i++) {
            all = all.thenCompose(previous -> previous != br.fearland.cosmetics.api.CosmeticGrants.Grant.GRANTED
                ? CompletableFuture.completedFuture(previous) : grants.grantCapsule(target.getUniqueId(), id, java.util.UUID.randomUUID()));
        }
        all.whenComplete((result, failure) -> mainThread(plugin, () -> sender.sendMessage(
            failure != null ? error("Não foi possível dar a cápsula: " + failure.getMessage()) : switch (result) {
                case GRANTED -> MM.deserialize("<" + HIGHLIGHT + ">" + amount + " cápsula(s) de " + MM.escapeTags(id) + " para " + MM.escapeTags(name) + ".</" + HIGHLIGHT + ">");
                case ALREADY_OWNED -> error("Esse jogador já tem esse extra para sempre.");
                case UNKNOWN -> error("Esse extra não está em «capsules» no fearland.yml.");
            })));
    }

    private static void answer(Plugin plugin, CommandSender sender, ShowcaseAdminService admin,
                               CompletableFuture<ShowcaseAdminService.Outcome> future, String success) {
        future.whenComplete((outcome, failure) -> mainThread(plugin, () -> {
            if (failure != null || outcome == null) {
                sender.sendMessage(error("Não foi possível alterar a vitrine: " + (failure == null ? "sem resposta" : failure.getMessage())));
            } else if (!outcome.ok()) {
                sender.sendMessage(error("Nada foi alterado: " + outcome.error()));
            } else {
                Instant now = Instant.now();
                sender.sendMessage(MM.deserialize("<" + HIGHLIGHT + ">" + MM.escapeTags(success) + "</" + HIGHLIGHT + ">"));
                sender.sendMessage(describe(outcome.state(), admin.showcase(now), now, catalog()));
            }
        }));
    }

    private static void reload(Plugin plugin, CommandSender sender, ShowcaseAdminService admin) {
        try {
            HMCCosmeticsPlugin.setup(); // cosmetics, menus, fearland.yml, shop.yml, catalog (what /cosmetics reload does)
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "admin recarregar failed", e);
            sender.sendMessage(error("Falha ao recarregar: " + e.getMessage()));
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            admin.refresh();
            mainThread(plugin, () -> {
                Instant now = Instant.now();
                sender.sendMessage(MM.deserialize("<" + HIGHLIGHT + ">Catálogo, loja e estado da vitrine recarregados.</" + HIGHLIGHT + ">"));
                sender.sendMessage(status(admin.status(now), now, catalog()));
            });
        });
    }

    private static void mainThread(Plugin plugin, Runnable task) {
        try {
            if (Bukkit.isPrimaryThread()) task.run();
            else Bukkit.getScheduler().runTask(plugin, task);
        } catch (RuntimeException e) { // plugin disabling
            plugin.getLogger().log(Level.FINE, "admin reply dropped", e);
        }
    }

    private static ShowcaseAdminService adminOrNull() {
        try {
            return CosmeticsService.get().showcaseAdmin();
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private static List<CatalogEntry> catalog() {
        List<CatalogEntry> all = new ArrayList<>();
        try {
            CosmeticsService service = CosmeticsService.get();
            for (Category category : Category.values()) all.addAll(service.catalog(category));
        } catch (IllegalStateException ignored) {
            // disabled: names fall back to the ids
        }
        return all;
    }

    // ---- tab completion

    public static @NotNull List<String> complete(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission(Permissions.ADMIN)) return List.of();
        List<String> sellable = new ArrayList<>();
        for (CatalogEntry entry : catalog()) if (entry.showcased()) sellable.add(entry.id());
        return complete(args, sellable);
    }

    static @NotNull List<String> complete(@NotNull String[] args, @NotNull List<String> sellable) {
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> options = List.of();
        if (args.length == 1) {
            options = SUBCOMMANDS;
        } else if (args.length >= 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "forcar" -> options = args.length == 2 ? List.of("1", "2", "3", "4") : args.length == 3 ? sellable : List.of();
                case "vitrine" -> {
                    if (args.length <= ShowcaseResolver.SLOTS + 1) {
                        List<String> rest = new ArrayList<>(sellable);
                        for (int i = 1; i < args.length - 1; i++) rest.remove(args[i]);
                        options = rest;
                    }
                }
                default -> options = List.of();
            }
        }
        List<String> out = new ArrayList<>();
        for (String option : options) if (option.toLowerCase(Locale.ROOT).startsWith(last)) out.add(option);
        return out;
    }

    // ---- messages

    static Component error(String text) {
        return MM.deserialize("<" + ERROR + ">" + MM.escapeTags(text) + "</" + ERROR + ">");
    }

    static Component status(ShowcaseAdminService.Status status, Instant now, List<CatalogEntry> catalog) {
        Component body = describe(status.state(), status.showcase(), now, catalog);
        if (!status.fallback()) return body;
        return body.append(Component.newline()).append(MM.deserialize("<" + ERROR + ">Estado partilhado indisponível ("
            + MM.escapeTags(String.valueOf(status.error())) + "): a vitrine está automática até voltar.</" + ERROR + ">"));
    }

    /** Products with ids, time left, mode, who and when changed. */
    static Component describe(ShowcaseAdminState state, Showcase showcase, Instant now, List<CatalogEntry> catalog) {
        StringBuilder text = new StringBuilder();
        text.append("<").append(HIGHLIGHT).append(">Vitrine</").append(HIGHLIGHT).append("> <").append(SECONDARY).append("> </").append(SECONDARY)
            .append("> <").append(BODY).append(">modo </").append(BODY).append("><").append(HIGHLIGHT).append(">")
            .append(state.manual() ? "manual" : "automático").append("</").append(HIGHLIGHT).append("> <").append(SECONDARY).append("> seleção #")
            .append(showcase.number()).append(", faltam ").append(left(Duration.between(now, showcase.end()))).append("</").append(SECONDARY).append(">");
        int slot = 1;
        for (String id : showcase.products()) {
            String name = catalog.stream().filter(e -> e.id().equals(id)).map(CatalogEntry::name).findFirst().orElse(id);
            text.append("\n<").append(SECONDARY).append(">").append(slot++).append(".</").append(SECONDARY).append("> <").append(BODY).append(">")
                .append(MM.escapeTags(name)).append("</").append(BODY).append("> <").append(SECONDARY).append(">(")
                .append(MM.escapeTags(id)).append(")</").append(SECONDARY).append(">");
        }
        if (showcase.products().isEmpty()) text.append("\n<").append(SECONDARY).append(">Sem produtos.</").append(SECONDARY).append(">");
        if (state.version() > 0) {
            text.append("\n<").append(SECONDARY).append(">Alterado por ").append(MM.escapeTags(state.changedBy())).append(" há ")
                .append(left(Duration.between(state.changedAt(), now))).append(" (versão ").append(state.version()).append(")</").append(SECONDARY).append(">");
        } else {
            text.append("\n<").append(SECONDARY).append(">Nunca alterada por um admin.</").append(SECONDARY).append(">");
        }
        return MM.deserialize(text.toString());
    }

    static String left(Duration duration) {
        long seconds = Math.max(0, duration.toSeconds());
        long days = seconds / 86_400;
        long hours = seconds % 86_400 / 3_600;
        long minutes = seconds % 3_600 / 60;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "min";
        if (minutes > 0) return minutes + "min";
        return seconds + "s";
    }
}
