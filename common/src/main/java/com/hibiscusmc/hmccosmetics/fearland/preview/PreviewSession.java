package com.hibiscusmc.hmccosmetics.fearland.preview;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The state of one player's private preview (CDR-26): who owns it, which virtual entity ids answer a click, where the
 * character stands and how far from it the owner may walk, and the one idempotent {@link #close}. No Bukkit and no packets here, so the
 * lifecycle is unit-tested without a server; {@link PreviewPackets} and {@link PreviewFeature} hang their cleanups on it.
 */
final class PreviewSession {

    /** Why a session ended. {@code normal} reasons reopen the dialog; the others end in silence. */
    enum Reason {
        CLICK(true), TIMEOUT(true), EXIT(true),
        LEFT_ZONE(false), REPLACED(false), COMMAND(false), QUIT(false), DEATH(false), TELEPORT(false), WORLD(false),
        TRANSFER(false), RELOAD(false), DISABLE(false), BUSY(false), FAILURE(false);

        final boolean normal;

        Reason(boolean normal) {
            this.normal = normal;
        }
    }

    final UUID owner;
    final UUID world;
    final double startX, startY, startZ;
    private final double radiusSquared;
    private final double clickRangeSquared;
    private final Set<Integer> clickable = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Deque<Runnable> cleanups = new ArrayDeque<>();
    private final @Nullable Runnable onNormalEnd;
    private final Logger log;
    private @Nullable Reason closed;

    PreviewSession(@NotNull UUID owner, @NotNull UUID world, double x, double y, double z, double radius,
                   double clickRange, @Nullable Runnable onNormalEnd, @NotNull Logger log) {
        this.owner = owner;
        this.world = world;
        this.startX = x;
        this.startY = y;
        this.startZ = z;
        this.radiusSquared = radius * radius;
        this.clickRangeSquared = clickRange * clickRange;
        this.onNormalEnd = onNormalEnd;
        this.log = log;
    }

    boolean active() {
        return closed == null;
    }

    @Nullable Reason closedBy() {
        return closed;
    }

    /** Whether a normal end brings something back (the dialog). */
    boolean reopens() {
        return onNormalEnd != null;
    }

    /** Entity ids (character, click zone) whose click ends the session. */
    void clickable(int entityId) {
        clickable.add(entityId);
    }

    boolean isClickable(int entityId) {
        return clickable.contains(entityId);
    }

    /** Runs when the session closes, newest first (the packets that were sent last are undone first). Runs now if already closed. */
    void onClose(@NotNull Runnable cleanup) {
        if (closed != null) {
            run(cleanup);
            return;
        }
        cleanups.push(cleanup);
    }

    /** True while the player is within the zone around where the preview started (same world). */
    boolean inZone(@NotNull UUID world, double x, double y, double z) {
        if (!this.world.equals(world)) return false;
        double dx = x - startX, dy = y - startY, dz = z - startZ;
        return dx * dx + dy * dy + dz * dz <= radiusSquared;
    }

    /** The click rules: this owner, an id of this session, still active, same world, close enough. */
    boolean accepts(@NotNull UUID clicker, int entityId, @NotNull UUID world, double x, double y, double z) {
        if (closed != null || !owner.equals(clicker) || !clickable.contains(entityId) || !this.world.equals(world)) return false;
        double dx = x - startX, dy = y - startY, dz = z - startZ;
        return dx * dx + dy * dy + dz * dz <= clickRangeSquared;
    }

    /**
     * Ends the session once: cleanups newest first (each in its own try, so one failure leaves nothing behind), then,
     * for a normal end only, the reopen callback. Later calls do nothing and return false.
     */
    boolean close(@NotNull Reason reason) {
        if (closed != null) return false;
        closed = reason;
        while (!cleanups.isEmpty()) run(cleanups.pop());
        clickable.clear();
        if (reason.normal && onNormalEnd != null) run(onNormalEnd);
        return true;
    }

    private void run(Runnable task) {
        try {
            task.run();
        } catch (RuntimeException | LinkageError e) {
            log.log(Level.WARNING, "Preview cleanup failed", e);
        }
    }
}
