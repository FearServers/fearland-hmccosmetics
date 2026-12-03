package com.hibiscusmc.hmccosmetics.fearland.dialog;

import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * What the dialog shows for one player at one moment: plain data, so the pages draw from it without touching
 * HMCCosmetics (and tests build it by hand). {@link #of} reads the real state; a page is always drawn from a fresh
 * model, so a redraw after an action shows the new state.
 */
public record DialogModel(@NotNull List<CategoryView> categories, @NotNull List<CosmeticView> cosmetics,
                          boolean mounted) {

    /** How a cosmetic's button acts. */
    public enum Kind {
        /** Equip and remove (most slots; sprays too). */
        EQUIP,
        /** Used on the spot, never equipped (EMOTE, EMOJI). */
        USE,
        /** Equipped, then summoned and dismissed (MOUNT). */
        MOUNT;

        public static @NotNull Kind of(@NotNull CosmeticSlot slot) {
            if (slot == CosmeticSlot.EMOTE || slot == CosmeticSlot.EMOJI) return USE;
            if (slot == CosmeticSlot.MOUNT) return MOUNT;
            return EQUIP;
        }
    }

    public record CategoryView(@NotNull Category category, boolean available, int unlocked, int total, int equipped) {}

    /**
     * One cosmetic. {@code requirement} is the text for a locked one (null when unlocked); {@code available} is
     * false when its category is off on this server.
     */
    public record CosmeticView(@NotNull String id, @NotNull Category category, @NotNull Kind kind, @NotNull String name,
                               @NotNull String description, boolean unlocked, boolean equipped, boolean available,
                               @Nullable String requirement) {}

    public @NotNull CategoryView category(@NotNull Category category) {
        for (CategoryView view : categories) if (view.category() == category) return view;
        throw new IllegalArgumentException("no view of " + category);
    }

    public @NotNull List<CosmeticView> in(@NotNull Category category) {
        return cosmetics.stream().filter(c -> c.category() == category).toList();
    }

    public @NotNull List<CosmeticView> equipped() {
        return cosmetics.stream().filter(CosmeticView::equipped).toList();
    }

    /** The cosmetics used on the spot, whichever their category. */
    public @NotNull List<CosmeticView> usable() {
        return cosmetics.stream().filter(c -> c.kind() == Kind.USE).toList();
    }

    /** The cosmetic equipped in the category, as its name ("" when none; several are joined). */
    public @NotNull String equippedIn(@NotNull Category category) {
        return String.join(", ", in(category).stream().filter(CosmeticView::equipped).map(CosmeticView::name).toList());
    }

    /** Reads the real state: the catalog of HMCCosmetics, the player's equipment and permissions, this server's settings. */
    public static @NotNull DialogModel of(@NotNull CosmeticUser user, @NotNull DialogConfig config, boolean mounted) {
        FearlandSettings settings = FearlandSettings.get();
        List<CosmeticView> views = new ArrayList<>();
        for (Cosmetic cosmetic : Cosmetics.values()) {
            Category category = Category.of(cosmetic.getSlot());
            if (category == null) continue;
            boolean unlocked = user.canEquipCosmetic(cosmetic);
            Cosmetic worn = user.getCosmetic(cosmetic.getSlot());
            boolean equipped = worn != null && worn.getId().equals(cosmetic.getId());
            String requirement = unlocked ? null : config.requirement(cosmetic.getPermission(), cosmetic.getCategoryPermission());
            views.add(new CosmeticView(cosmetic.getId(), category, Kind.of(cosmetic.getSlot()), DialogText.nameOf(cosmetic),
                    DialogText.descriptionOf(cosmetic), unlocked, equipped, settings.enabled(category),
                    requirement));
        }
        Collator collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        views.sort(Comparator.comparing(CosmeticView::name, collator).thenComparing(CosmeticView::id));
        return build(views, mounted, settings::enabled);
    }

    /** Groups the cosmetics into the thirteen categories (all of them, even empty ones), in display order. */
    static @NotNull DialogModel build(@NotNull List<CosmeticView> views, boolean mounted,
                                      @NotNull java.util.function.Predicate<Category> available) {
        List<CategoryView> categories = new ArrayList<>();
        for (Category category : Category.values()) {
            int total = 0, unlocked = 0, equipped = 0;
            for (CosmeticView view : views) {
                if (view.category() != category) continue;
                total++;
                if (view.unlocked()) unlocked++;
                if (view.equipped()) equipped++;
            }
            categories.add(new CategoryView(category, available.test(category), unlocked, total, equipped));
        }
        return new DialogModel(List.copyOf(categories), List.copyOf(views), mounted);
    }
}
