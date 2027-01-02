package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.Capsule;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything one drawing of the dialog needs, read from the backend in one go (on the main thread, the service being
 * synchronous for reads). The pages are pure functions of a snapshot and a {@link GuiState}, so they run in tests
 * with a fake service.
 */
public record Snapshot(long balance, @NotNull String symbol, boolean ultra, @NotNull Instant now,
                       @NotNull Map<Category, Count> counts, @NotNull List<Card> cards, @NotNull Map<String, Component> chats,
                       @Nullable Showcase showcase, @NotNull List<Card> products,
                       @NotNull List<PresetView> presets, @NotNull Map<String, CatalogEntry> known,
                       @Nullable String nick, @Nullable Card detail,
                       @NotNull List<Card> equipped, @NotNull Map<String, String> collections,
                       @NotNull Count collection, @NotNull List<String> tagRanks,
                       @NotNull Map<String, Capsule> capsules) {

    public record Count(int owned, int total, boolean enabled) {}

    public record Card(@NotNull CatalogEntry entry, @NotNull OwnState state) {}

    /** "Meu visual": the Extras slot exists only for who has an extra that is not free (CMN-04). */
    public boolean hasExtras() {
        return products.stream().anyMatch(c -> !c.entry().free());
    }

    /** The example line of a chat cosmetic of the page (its card and the right panel), or null. */
    public @Nullable Component chat(@NotNull String id) {
        return chats.get(id);
    }

    /** The entries the player may see (see {@link CosmeticsService#visible}); everything when there is no player (tests). */
    private static List<CatalogEntry> visible(CosmeticsService svc, @Nullable Player player, List<CatalogEntry> entries) {
        return player == null ? entries : entries.stream().filter(e -> svc.visible(player, e)).toList();
    }

    /** Reads what {@code state.tab()} shows, with the example line of every chat cosmetic in it. */
    public static @NotNull Snapshot collect(@NotNull CosmeticsService svc, @NotNull Player player, @NotNull GuiState state,
                                            @NotNull Instant now) {
        Map<Category, Count> counts = new EnumMap<>(Category.class);
        List<Card> cards = new ArrayList<>();
        List<Card> products = new ArrayList<>();
        Showcase showcase = null;
        List<PresetView> presets = List.of();
        Map<String, CatalogEntry> known = new LinkedHashMap<>();
        Card detail = null;
        List<Card> equipped = new ArrayList<>();
        Map<String, String> collections = new LinkedHashMap<>();
        int collectionOwned = 0, collectionTotal = 0;
        List<String> tagRanks = List.of();
        Map<String, Capsule> capsules = svc.capsules(player);

        switch (state.tab()) {
            case VISUAL -> {
                for (Category c : VisualPage.PLACES) {
                    counts.put(c, new Count(svc.ownedCount(player, c), svc.catalog(c).size(), svc.enabledHere(c)));
                }
                for (CatalogEntry e : svc.equippedEntries(player)) equipped.add(new Card(e, OwnState.EQUIPPED));
                for (Category c : VisualPage.EXTRAS) { // the extras the player has: never the free ones
                    for (CatalogEntry e : visible(svc, player, svc.catalog(c))) {
                        OwnState own = svc.state(player, e.id());
                        if (own == OwnState.EQUIPPED || own == OwnState.OWNED && !e.free()
                                || capsules.getOrDefault(e.id(), Capsule.NONE).count() > 0) products.add(new Card(e, own));
                    }
                }
                if (state.place() != null) {
                    for (CatalogEntry e : visible(svc, player, svc.catalog(state.place()))) cards.add(new Card(e, svc.state(player, e.id())));
                }
            }
            case COLECAO -> { // every piece of the visible collections
                Map<String, String> visible = svc.collections();
                for (Category c : Category.values()) {
                    for (CatalogEntry e : visible(svc, player, svc.catalog(c))) {
                        if (e.collection() != null && visible.containsKey(e.collection())) {
                            collections.putIfAbsent(e.collection(), visible.get(e.collection()));
                            cards.add(new Card(e, svc.state(player, e.id())));
                        }
                    }
                }
                cards.sort(VisualPage.ORDER);
            }
            case CHAT -> {
                showcase = svc.showcase(now); // to tell a vitrine item that is not in the selection from one that can be bought
                for (Category c : CollectionPage.CATEGORIES) {
                    // only the tags this player may wear exist for them (rank and the ranks below it)
                    List<CatalogEntry> list = visible(svc, player, svc.catalog(c));
                    int owned = (int) list.stream().filter(e -> svc.state(player, e.id()) != OwnState.LOCKED).count();
                    counts.put(c, new Count(owned, list.size(), svc.enabledHere(c)));
                }
                List<CatalogEntry> shown = visible(svc, player, svc.catalog(state.category()));
                if (state.category() == Category.TAG_ULTRA) {
                    tagRanks = shown.stream().map(CatalogEntry::tagRank).filter(java.util.Objects::nonNull).distinct().toList();
                    if (state.tagRank() != null && tagRanks.contains(state.tagRank())) {
                        shown = shown.stream().filter(e -> state.tagRank().equals(e.tagRank())).toList();
                    }
                }
                for (CatalogEntry e : shown) {
                    OwnState own = svc.state(player, e.id());
                    if (state.onlyOwned() && own == OwnState.LOCKED) continue;
                    cards.add(new Card(e, own));
                }
            }
            case LOJA -> {
                showcase = svc.showcase(now);
                for (String id : showcase.products()) {
                    svc.entry(id).ifPresent(e -> products.add(new Card(e, svc.state(player, e.id()))));
                }
                products.sort(VisualPage.ORDER);
            }
            case PRESETS -> {
                presets = svc.presets(player);
                for (PresetView p : presets) for (String id : p.cosmetics()) svc.entry(id).ifPresent(e -> known.put(id, e));
            }
        }
        if (state.detail() != null && state.tab() == GuiState.Tab.CHAT) {
            Optional<CatalogEntry> found = svc.entry(state.detail());
            if (found.isPresent()) detail = new Card(found.get(), svc.state(player, found.get().id()));
        }
        Map<String, Component> chats = new LinkedHashMap<>();
        List<Card> extra = detail == null ? List.of() : List.of(detail);
        for (List<Card> list : List.of(cards, products, extra, equipped)) {
            for (Card c : list) {
                if (c.entry().physical()) continue;
                svc.chatSample(player, c.entry().id()).ifPresent(sample -> chats.put(c.entry().id(), sample));
            }
        }
        return new Snapshot(svc.balance(player), svc.currencySymbol(), svc.ultra(player), now, counts, cards,
                Map.copyOf(chats), showcase, products, presets, known, player == null ? null : player.getName(), detail, List.copyOf(equipped),
                collections, new Count(collectionOwned, collectionTotal, true), tagRanks, capsules);
    }
}
