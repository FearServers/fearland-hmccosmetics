package com.hibiscusmc.hmccosmetics.fearland.mannequin;

import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import java.time.Instant;
import java.util.Set;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** What a mannequin shows and how: pure, so it is tested without a server. */
public final class MannequinRules {

    /** How a category appears on a mannequin. */
    public enum Look { HEAD, BACK, BALLOON, HAND, EFFECT, PICTURE }

    /** {@code entry} to show, or {@code problem}: why the slot stays empty (for the console and the command). */
    public record Resolved(@Nullable CatalogEntry entry, @Nullable String problem) {}

    private static final String SHOWCASE = "vitrine:";

    private static volatile Set<String> onDisplay = Set.of();

    private MannequinRules() {}

    static void onDisplay(@NotNull Set<String> ids) {
        onDisplay = ids;
    }

    /** The shop's rule for a rotating piece: on sale while in the showcase or on a mannequin of this server. */
    public static boolean onSale(@NotNull CosmeticsService service, @NotNull String cosmeticId, @NotNull Instant now) {
        return service.showcase(now).products().contains(cosmeticId) || onDisplay.contains(cosmeticId);
    }

    /** Null: the category has no picture and cannot go on a mannequin. */
    public static @Nullable Look look(@NotNull Category category) {
        return switch (category) {
            case CHAPEU -> Look.HEAD;
            case MOCHILA -> Look.BACK;
            case BALOES -> Look.BALLOON;
            case MAO -> Look.HAND;
            case KILL, MORTE, VITORIA, AURAS -> Look.EFFECT;
            case RASTROS, SALTOS -> Look.PICTURE;
            case PLANADORES, CORES_CHAT, ENTRADA, SAIDA, TAG_ULTRA -> null;
        };
    }

    /** The showcase slot (1-4) of {@code vitrine:n}; 0 for a catalogue id; -1 for a badly written {@code vitrine:}. */
    public static int showcaseSlot(@NotNull String source) {
        if (!source.startsWith(SHOWCASE)) return 0;
        String number = source.substring(SHOWCASE.length());
        return number.matches("[1-4]") ? Integer.parseInt(number) : -1;
    }

    public static @NotNull Resolved resolve(@NotNull String source, @NotNull List<String> showcase,
                                            @NotNull Function<String, Optional<CatalogEntry>> catalogue) {
        int slot = showcaseSlot(source);
        if (slot < 0) return new Resolved(null, "\"" + source + "\" não é um lugar da vitrine (vitrine:1 a vitrine:4)");
        if (slot > showcase.size()) return new Resolved(null, "a vitrine de hoje não tem o lugar " + slot);
        String id = slot > 0 ? showcase.get(slot - 1) : source;
        CatalogEntry entry = catalogue.apply(id).orElse(null);
        if (entry == null) return new Resolved(null, "o cosmético \"" + id + "\" não existe no catálogo");
        if (look(entry.category()) == null) return new Resolved(null, "a categoria " + entry.category().title() + " não cabe num manequim");
        if (!entry.sold()) return new Resolved(null, entry.name() + " não se vende por Cash");
        return new Resolved(entry, null);
    }
}
