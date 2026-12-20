package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.EquipResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import com.hibiscusmc.hmccosmetics.fearland.model.PurchaseResult;
import com.hibiscusmc.hmccosmetics.fearland.model.Rarity;
import com.hibiscusmc.hmccosmetics.fearland.model.RankEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** A backend in memory for the layout tests. The player argument is ignored (tests pass null). */
final class FakeCosmetics implements CosmeticsService {

    static final String LONG = "Coroa do Dragão Ancestral das Chamas Eternas e Sombrias do Fim do Mundo";

    final Map<Category, List<CatalogEntry>> catalog = new LinkedHashMap<>();
    final Map<String, OwnState> states = new LinkedHashMap<>();
    long balance = 12_345;
    /** Empty unless a test sets it: then the Coleção shows its selector. */
    final Map<String, String> collections = new LinkedHashMap<>();

    @Override
    public @NotNull Map<String, String> collections() {
        return collections;
    }
    boolean ultra = false;
    List<PresetView> presets = new ArrayList<>();
    Showcase showcase;

    FakeCosmetics(int perCategory) {
        Rarity[] rarities = Rarity.values();
        for (Category c : Category.values()) {
            List<CatalogEntry> list = new ArrayList<>();
            for (int i = 0; i < perCategory; i++) {
                Origin origin = switch (i % 4) {
                    case 0 -> Origin.LOJA;
                    case 1 -> Origin.VITRINE;
                    case 2 -> Origin.EVENTO;
                    default -> Origin.GRATIS;
                };
                String id = c.id().replace('-', '_') + "_" + i;
                String name = i == 1 ? LONG : c.title() + " " + i;
                long price = origin == Origin.LOJA || origin == Origin.VITRINE ? 500L * (i + 1) : 0;
                list.add(new CatalogEntry(id, c, name, rarities[i % rarities.length], price, origin,
                        i == 2 ? LONG + " " + LONG + " " + LONG : "Descrição do " + name + "."));
                states.put(id, switch (i % 3) {
                    case 0 -> OwnState.LOCKED;
                    case 1 -> OwnState.OWNED;
                    default -> OwnState.EQUIPPED;
                });
            }
            catalog.put(c, list);
        }
        // one with a real sample in the samples charmap
        CatalogEntry crown = new CatalogEntry("coroa_rei", Category.ACESSORIOS, "Coroa do Rei", Rarity.LENDARIA, 3000, Origin.LOJA, "Uma coroa.");
        catalog.get(Category.ACESSORIOS).add(0, crown);
        states.put("coroa_rei", OwnState.OWNED);
        Instant now = Instant.parse("2026-12-05T12:00:00Z");
        List<String> products = new ArrayList<>();
        for (CatalogEntry e : catalog.get(Category.ACESSORIOS)) if (products.size() < 4) products.add(e.id());
        showcase = new Showcase(4, now.minus(Duration.ofHours(6)), now.plus(Duration.ofHours(18)), products);
        presets.add(new PresetView(1, "Preset 1", true, true, 0, List.of("coroa_rei", "auras_1", "kill_0")));
        presets.add(new PresetView(2, "Preset 2", true, true, 0, List.of()));
        presets.add(new PresetView(3, "Preset 3", false, false, 5000, List.of()));
        presets.add(new PresetView(4, "Preset 4", false, false, 10000, List.of()));
    }

    @Override
    public @NotNull List<CatalogEntry> catalog(@NotNull Category category) {
        return catalog.get(category);
    }

    @Override
    public @NotNull Optional<CatalogEntry> entry(@NotNull String cosmeticId) {
        return catalog.values().stream().flatMap(List::stream).filter(e -> e.id().equals(cosmeticId)).findFirst();
    }

    @Override
    public boolean enabledHere(@NotNull Category category) {
        return category != Category.KILL;
    }

    @Override
    public @NotNull OwnState state(@NotNull Player player, @NotNull String cosmeticId) {
        return states.getOrDefault(cosmeticId, OwnState.LOCKED);
    }

    @Override
    public int ownedCount(@NotNull Player player, @NotNull Category category) {
        return (int) catalog.get(category).stream().filter(e -> states.get(e.id()) != OwnState.LOCKED).count();
    }

    @Override
    public @NotNull EquipResult toggle(@NotNull Player player, @NotNull String cosmeticId) {
        return EquipResult.EQUIPPED;
    }

    @Override
    public @NotNull List<CatalogEntry> equippedEntries(@NotNull Player player) {
        List<CatalogEntry> worn = new ArrayList<>();
        for (List<CatalogEntry> entries : catalog.values()) for (CatalogEntry e : entries) if (states.get(e.id()) == OwnState.EQUIPPED) worn.add(e);
        return worn;
    }

    @Override
    public boolean unequip(@NotNull Player player, @NotNull String cosmeticId) {
        if (states.get(cosmeticId) != OwnState.EQUIPPED) return false;
        states.put(cosmeticId, OwnState.OWNED);
        return true;
    }

    @Override
    public int unequipAll(@NotNull Player player) {
        int n = 0;
        for (CatalogEntry e : equippedEntries(player)) if (unequip(player, e.id())) n++;
        return n;
    }

    @Override
    public boolean ultra(@NotNull Player player) {
        return ultra;
    }

    @Override
    public long balance(@NotNull Player player) {
        return balance;
    }

    @Override
    public @NotNull String currencySymbol() {
        return "$";
    }

    @Override
    public @NotNull CompletableFuture<PurchaseResult> buy(@NotNull Player player, @NotNull String cosmeticId) {
        return CompletableFuture.completedFuture(PurchaseResult.SUCCESS);
    }

    @Override
    public @NotNull Showcase showcase(@NotNull Instant now) {
        return showcase;
    }

    @Override
    public @NotNull List<PresetView> presets(@NotNull Player player) {
        return presets;
    }

    @Override
    public @NotNull CompletableFuture<PurchaseResult> unlockPreset(@NotNull Player player, int slot) {
        return CompletableFuture.completedFuture(PurchaseResult.SUCCESS);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> savePreset(@NotNull Player player, int slot) {
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public @NotNull CompletableFuture<Integer> applyPreset(@NotNull Player player, int slot) {
        return CompletableFuture.completedFuture(1);
    }

    @Override
    public @NotNull CompletableFuture<Ranking> ranking(@NotNull UUID viewer) {
        return CompletableFuture.completedFuture(ranking(150, 8));
    }

    @Override
    public boolean preview(@NotNull Player player, @NotNull String cosmeticId) {
        return true;
    }

    @Override
    public @NotNull Optional<Component> chatSample(@NotNull Player player, @NotNull String cosmeticId) {
        return Optional.of(Component.text("[VIP] ", NamedTextColor.GOLD).append(Component.text("Jogador: ", NamedTextColor.WHITE))
                .append(Component.text("olá a todos, este é um exemplo bastante comprido de chat", NamedTextColor.AQUA)));
    }

    /** A ranking of {@code size} entries (at most 150 kept) and a viewer at {@code viewerRank}, past the list if above 150. */
    static Ranking ranking(int size, int viewerRank) {
        List<RankEntry> top = new ArrayList<>();
        UUID viewerId = UUID.nameUUIDFromBytes(("viewer").getBytes());
        RankEntry viewer = null;
        for (int rank = 1; rank <= Math.min(size, Ranking.SIZE); rank++) {
            UUID id = rank == viewerRank ? viewerId : UUID.nameUUIDFromBytes(("p" + rank).getBytes());
            RankEntry e = new RankEntry(rank, id, rank % 7 == 0 ? FakeCosmetics.LONG : "Jogador" + rank, 200 - rank);
            top.add(e);
            if (rank == viewerRank) viewer = e;
        }
        if (viewerRank > Ranking.SIZE) viewer = new RankEntry(viewerRank, viewerId, "Eu", 3);
        return new Ranking(top, viewer, Math.max(size, viewerRank), Instant.parse("2026-12-05T12:00:00Z"));
    }
}
