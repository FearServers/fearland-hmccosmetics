package com.hibiscusmc.hmccosmetics.fearland.gui;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.model.PresetView;
import com.hibiscusmc.hmccosmetics.fearland.model.Ranking;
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
                       @NotNull Map<Category, Count> counts, @NotNull List<Card> cards, @Nullable Component chatSample,
                       @Nullable Showcase showcase, @NotNull List<Card> products,
                       @NotNull List<PresetView> presets, @NotNull Map<String, CatalogEntry> known,
                       @Nullable Ranking ranking) {

    public record Count(int owned, int total, boolean enabled) {}

    public record Card(@NotNull CatalogEntry entry, @NotNull OwnState state) {}

    /** Reads what {@code state.tab()} shows. {@code selectedChat} is filled later by {@link #withChat}. */
    public static @NotNull Snapshot collect(@NotNull CosmeticsService svc, @NotNull Player player, @NotNull GuiState state,
                                            @NotNull Instant now) {
        Map<Category, Count> counts = new EnumMap<>(Category.class);
        List<Card> cards = new ArrayList<>();
        List<Card> products = new ArrayList<>();
        Showcase showcase = null;
        List<PresetView> presets = List.of();
        Map<String, CatalogEntry> known = new LinkedHashMap<>();

        switch (state.tab()) {
            case COLECAO -> {
                showcase = svc.showcase(now); // to tell a vitrine item that is not in the selection from one that can be bought
                for (Category c : Category.values()) {
                    counts.put(c, new Count(svc.ownedCount(player, c), svc.catalog(c).size(), svc.enabledHere(c)));
                }
                for (CatalogEntry e : svc.catalog(state.category())) {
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
            }
            case PRESETS -> {
                presets = svc.presets(player);
                for (PresetView p : presets) for (String id : p.cosmetics()) svc.entry(id).ifPresent(e -> known.put(id, e));
            }
            case TOP -> {
            }
        }
        Snapshot base = new Snapshot(svc.balance(player), svc.currencySymbol(), svc.ultra(player), now, counts, cards,
                null, showcase, products, presets, known, state.ranking());
        return base.withChat(chatFor(svc, player, state, base));
    }

    private static @Nullable Component chatFor(CosmeticsService svc, Player player, GuiState state, Snapshot base) {
        Card sel = switch (state.tab()) {
            case COLECAO -> Pages.selectedCard(base, state);
            case LOJA -> Pages.selectedProduct(base, state);
            default -> null;
        };
        if (sel == null || sel.entry().physical()) return null;
        Optional<Component> sample = svc.chatSample(player, sel.entry().id());
        return sample.orElse(null);
    }

    @NotNull Snapshot withChat(@Nullable Component sample) {
        return new Snapshot(balance, symbol, ultra, now, counts, cards, sample, showcase, products, presets, known, ranking);
    }
}
