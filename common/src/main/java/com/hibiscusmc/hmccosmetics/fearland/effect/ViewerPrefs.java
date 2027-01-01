package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.fearland.conceal.OwnConceal;
import com.destroystokyo.paper.ClientOption;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What each viewer wants to see of the effects (auras, trails, jump, kill, death): {@code /cosmeticos efeitos} and
 * {@code /cosmeticos outros}. In memory for the online players; persisted by the cosmetics store.
 */
public final class ViewerPrefs {

    public enum Intensity {
        COMPLETA, REDUZIDA, DESATIVADA;

        public @NotNull String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Intensity byId(@Nullable String id) {
            for (Intensity value : values()) if (value.id().equalsIgnoreCase(id)) return value;
            return null;
        }
    }

    public record Prefs(@NotNull Intensity intensity, boolean showOthers) {
        public static final Prefs DEFAULT = new Prefs(Intensity.COMPLETA, true);

        /**
         * Whether element {@code ordinal} of an effect is seen; {@code own}: the viewer's own cosmetic. Reduced keeps
         * the even ones, so a single element is still seen.
         */
        public boolean allows(boolean own, int ordinal) {
            if (intensity == Intensity.DESATIVADA || !own && !showOthers) return false;
            return intensity == Intensity.COMPLETA || ordinal % 2 == 0;
        }
    }

    private static final Map<UUID, Prefs> PREFS = new ConcurrentHashMap<>();

    private ViewerPrefs() {
    }

    public static @NotNull Prefs get(@NotNull UUID viewer) {
        return PREFS.getOrDefault(viewer, Prefs.DEFAULT);
    }

    public static void set(@NotNull UUID viewer, @NotNull Prefs prefs) {
        if (prefs.equals(Prefs.DEFAULT)) PREFS.remove(viewer);
        else PREFS.put(viewer, prefs);
    }

    public static void forget(@NotNull UUID viewer) {
        PREFS.remove(viewer);
    }

    /** {@code owner} null: nobody's effect, treated as the viewer's own. */
    public static boolean sees(@NotNull Player viewer, @Nullable UUID owner, int ordinal) {
        UUID id = viewer.getUniqueId();
        if (id.equals(owner) && OwnConceal.active(id)) return false;
        return get(id).allows(owner == null || owner.equals(id), ordinal);
    }

    /**
     * Particles are forced past the client's "minimal" setting only for a viewer who asked for the complete effects:
     * with it they are otherwise not drawn at all.
     */
    static boolean force(@NotNull Player viewer) {
        return get(viewer.getUniqueId()).intensity() == Intensity.COMPLETA
            && viewer.getClientOption(ClientOption.PARTICLE_VISIBILITY) == ClientOption.ParticleVisibility.MINIMAL;
    }
}
