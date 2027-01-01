package com.hibiscusmc.hmccosmetics.fearland.catalog;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.model.Origin;
import br.fearland.core.rarity.Rarity;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Reads the FearLand keys of one cosmetic's YAML into a {@link CatalogEntry}:
 * <pre>
 * rarity: rara          # required by the service (no rarity = outside the catalog); comum | rara | epica | lendaria | divina | exclusiva
 * price: 1500           # long, default 0 (not sold)
 * origin: loja          # loja | vitrine | evento | gratis; default loja when price &gt; 0, evento otherwise
 * description: "..."
 * collection: arcade     # optional id of fearland.yml > collections
 * name: "..."           # default: the item's name without formatting, then the id
 * order: 10             # optional sort key inside the category (then by id)
 * </pre>
 * Invalid values fall back to the defaults (the reader reports them through {@code problems}).
 */
public final class CatalogReader {

    /** Receives one line per ignored value, e.g. {@code "rarity 'raro' is not one of ..."}. */
    public interface Problems {
        void report(@NotNull String message);

        Problems NONE = message -> { };
    }

    private CatalogReader() {
    }

    public static @NotNull CatalogEntry read(@NotNull String id, @NotNull Category category, @NotNull ConfigurationNode config,
                                             @Nullable String itemName, @NotNull Problems problems) {
        Rarity rarity = Rarity.COMUM;
        String rarityText = config.node("rarity").getString();
        if (rarityText != null && !rarityText.isBlank()) {
            Rarity parsed = Rarity.parse(rarityText).orElse(null);
            if (parsed == null) problems.report(id + ": rarity '" + rarityText + "' is unknown, using comum");
            else rarity = parsed;
        }

        long price = 0;
        ConfigurationNode priceNode = config.node("price");
        if (!priceNode.virtual()) {
            String text = priceNode.getString("");
            try {
                price = Math.max(0, Long.parseLong(text.trim()));
            } catch (NumberFormatException e) {
                problems.report(id + ": price '" + text + "' is not a whole number, using 0");
            }
        }

        Origin origin = price > 0 ? Origin.LOJA : Origin.EVENTO;
        String originText = config.node("origin").getString();
        if (originText != null && !originText.isBlank()) {
            Origin parsed = origin(normalize(originText));
            if (parsed == null) problems.report(id + ": origin '" + originText + "' is unknown, using " + origin.name().toLowerCase(Locale.ROOT));
            else origin = parsed;
        }

        String name = config.node("name").getString();
        if (name == null || name.isBlank()) name = itemName;
        if (name == null || name.isBlank()) name = id;

        String description = config.node("description").getString("");
        String collection = config.node("collection").getString(""); // an unquoted 404 is read as its text
        collection = collection.isBlank() ? null : normalize(collection);
        String rank = category == Category.TAG_ULTRA ? config.node("rank").getString("ultra") : null;
        return new CatalogEntry(id, category, name, rarity, price, origin, description == null ? "" : description,
                collection, rank == null ? null : normalize(rank));
    }

    /** The {@code order} key (default {@link Integer#MAX_VALUE}: after the ordered ones, by id). */
    public static int order(@NotNull ConfigurationNode config) {
        return config.node("order").getInt(Integer.MAX_VALUE);
    }

    private static @Nullable Origin origin(String id) {
        return switch (id) {
            case "loja" -> Origin.LOJA;
            case "vitrine" -> Origin.VITRINE;
            case "evento" -> Origin.EVENTO;
            case "gratis" -> Origin.GRATIS;
            case "caixa" -> Origin.CAIXA;
            default -> null;
        };
    }

    /** Lower case, no accents: "Épica" and "grátis" are accepted. */
    private static String normalize(String text) {
        return java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
