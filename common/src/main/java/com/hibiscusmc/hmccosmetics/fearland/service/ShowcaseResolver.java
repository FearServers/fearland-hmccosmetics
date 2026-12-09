package com.hibiscusmc.hmccosmetics.fearland.service;

import com.hibiscusmc.hmccosmetics.fearland.model.Showcase;
import com.hibiscusmc.hmccosmetics.fearland.model.ShowcaseAdminState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;

/**
 * The effective Vitrine selection: the deterministic {@link ShowcaseSchedule} combined with the admin state. Pure
 * functions, so every server that reads the same admin row computes the same selection.
 *
 * <ul>
 *   <li>automatic: the schedule with the admin {@code salt} (a reroll reseeds it);</li>
 *   <li>manual: the admin list, in its order, keeping only ids that are still sellable ({@code sellable}); the
 *       selection number and the time window still come from the schedule, but the products do not rotate until an
 *       admin sends {@code automatico}.</li>
 * </ul>
 */
public final class ShowcaseResolver {

    /** Cosmetics a manual Vitrine holds (the slots of the GUI). */
    public static final int SLOTS = 4;

    private static final int REROLL_TRIES = 32;

    private ShowcaseResolver() {
    }

    public static @NotNull Showcase effective(@NotNull ShowcaseSchedule schedule, @NotNull ShowcaseAdminState admin,
                                              @NotNull Instant now, @NotNull Predicate<String> sellable) {
        Showcase automatic = schedule.at(now, admin.salt());
        if (!admin.manual()) return automatic;
        List<String> products = new ArrayList<>();
        for (String id : admin.products()) if (sellable.test(id) && !products.contains(id)) products.add(id);
        return new Showcase(automatic.number(), automatic.start(), automatic.end(), List.copyOf(products));
    }

    /**
     * How much to add to the salt so the automatic selection of {@code now} differs from {@code current}: the smallest
     * delta (1..) that changes the products. When the pool cannot offer a different selection (not larger than the
     * size) it is 1 anyway, and the selection stays the same.
     */
    public static int rerollDelta(@NotNull ShowcaseSchedule schedule, @NotNull Instant now, int currentSalt, @NotNull List<String> current) {
        if (schedule.pool().size() <= schedule.size()) return 1;
        for (int delta = 1; delta <= REROLL_TRIES; delta++) {
            if (!schedule.at(now, currentSalt + delta).products().equals(current)) return delta;
        }
        return 1;
    }

    /** The outcome of a validation: the ids, or the reason (a Portuguese message without markup). */
    public record Checked(@Nullable List<String> ids, @Nullable String error) {
        public boolean ok() {
            return error == null;
        }

        static Checked ok(List<String> ids) {
            return new Checked(List.copyOf(ids), null);
        }

        static Checked fail(String error) {
            return new Checked(null, error);
        }
    }

    /** Four distinct ids, each an existing sellable catalog cosmetic; nothing is accepted partially. */
    public static @NotNull Checked validateList(@NotNull List<String> ids, @NotNull Predicate<String> sellable) {
        if (ids.size() != SLOTS) return Checked.fail("São precisos exatamente " + SLOTS + " cosméticos.");
        if (new LinkedHashSet<>(ids).size() != ids.size()) return Checked.fail("Os cosméticos não podem repetir-se.");
        for (String id : ids) {
            if (!sellable.test(id)) return Checked.fail("'" + id + "' não existe no catálogo ou não é vendável.");
        }
        return Checked.ok(ids);
    }

    /** Replaces slot {@code slot} (1-based) of the {@code current} products by {@code id}; the rest is validated as a whole. */
    public static @NotNull Checked force(@NotNull List<String> current, int slot, @NotNull String id, @NotNull Predicate<String> sellable) {
        if (slot < 1 || slot > SLOTS) return Checked.fail("O slot tem de ser de 1 a " + SLOTS + ".");
        if (current.size() != SLOTS) return Checked.fail("A vitrine atual não tem " + SLOTS + " produtos; usa 'admin vitrine'.");
        if (!sellable.test(id)) return Checked.fail("'" + id + "' não existe no catálogo ou não é vendável.");
        int at = current.indexOf(id);
        if (at >= 0 && at != slot - 1) return Checked.fail("'" + id + "' já está no slot " + (at + 1) + ".");
        List<String> next = new ArrayList<>(current);
        next.set(slot - 1, id);
        return Checked.ok(next);
    }
}
