package com.hibiscusmc.hmccosmetics.fearland.effect;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewConceal;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * One running aura around an anchor: the engine of the players' auras and of previews. The owner calls
 * {@link #tick(Location)} every {@value #UPDATE_TICKS} ticks with the current feet position and {@link #close()} when
 * the aura ends. Displays move with a teleport duration equal to the update interval, so the client interpolates them;
 * they are non-persistent, tagged entities ({@link FearlandEntities}). Main thread only.
 * <p>
 * The wearer's client is ahead of what the server knows by its ping, so while they move the displays (and particles)
 * would hang behind them in their own view, looking like a trail: the wearer does not see their aura until they stop.
 * Everyone else sees wearer and aura with the same delay and keeps seeing it, except the particles on the ground,
 * which linger and belong to the trail while walking.
 * <p>
 * Preview: {@code AuraRig rig = AuraRig.preview(plugin, cosmetic, anchor, viewer)}; only {@code viewer} sees it.
 */
public final class AuraRig implements AutoCloseable {

    public static final int UPDATE_TICKS = 2;
    private static final int PARTICLE_REACH = 32;
    /**
     * A bigger jump of the anchor than this between updates (teleport) respawns instead of sliding across. Twelve
     * blocks, so elytra, riptide and launch pads keep the same displays.
     */
    private static final double MAX_STEP_SQUARED = 144;
    /** Horizontal distance per update from which the wearer is walking (sneaking stays under it). */
    private static final double WALK_STEP = 0.15;
    /** Updates without walking before the aura comes back to its wearer, so that a short stop does not flicker. */
    static final int SETTLE_UPDATES = 5;

    private static final class Element {
        final AuraLayer layer;
        final int index;
        final Display display;
        final Component[] texts;
        final ItemStack[] items;
        int frame = -1;
        boolean shown = true;
        boolean large;

        Element(AuraLayer layer, int index, Display display, Component[] texts, ItemStack[] items) {
            this.layer = layer;
            this.index = index;
            this.display = display;
            this.texts = texts;
            this.items = items;
        }
    }

    private final Plugin plugin;
    private final String cosmeticId;
    private final AuraSpec spec;
    private final @Nullable Player only;
    private final @Nullable Player wearer;
    private final boolean hideFromWearer;
    private final List<Element> elements = new ArrayList<>();
    private final Set<UUID> hiddenFrom = new HashSet<>();
    private final List<Player> viewers = new ArrayList<>();
    private final double[] offset = new double[3];
    private final Location point = new Location(null, 0, 0, 0);
    private final Location last = new Location(null, 0, 0, 0);
    private final Location center = new Location(null, 0, 0, 0);
    private long ticks;
    private boolean viewersReady;
    private int walking;
    /** The wearer does not see the aura now: they walk, or watch a preview. */
    private boolean concealed;

    private AuraRig(Plugin plugin, String cosmeticId, AuraSpec spec, @Nullable Player only, @Nullable Player wearer,
                    boolean hideFromWearer) {
        this.plugin = plugin;
        this.cosmeticId = cosmeticId;
        this.spec = spec;
        this.only = only;
        this.wearer = wearer;
        this.hideFromWearer = hideFromWearer;
    }

    /** The aura of {@code cosmetic} around {@code anchor}, visible to {@code viewer} only. */
    public static @NotNull AuraRig preview(@NotNull Plugin plugin, @NotNull FearlandCosmetic cosmetic,
                                           @NotNull Location anchor, @NotNull Player viewer) {
        return open(plugin, cosmetic.getId(), AuraFeature.specOf(cosmetic), anchor, viewer, null, false,
            AuraSpec.MAX_ENTITIES);
    }

    /**
     * Spawns the displays around {@code anchor}. {@code only}: the single viewer (preview). Otherwise everyone who can
     * see {@code wearer}, without the wearer when {@code hideFromWearer}. At most {@code maxEntities} displays.
     */
    static @NotNull AuraRig open(@NotNull Plugin plugin, @NotNull String cosmeticId, @NotNull AuraSpec spec,
                                 @NotNull Location anchor, @Nullable Player only, @Nullable Player wearer,
                                 boolean hideFromWearer, int maxEntities) {
        AuraRig rig = new AuraRig(plugin, cosmeticId, spec, only, wearer, hideFromWearer);
        rig.remember(anchor);
        int left = Math.min(maxEntities, AuraSpec.MAX_ENTITIES);
        for (AuraLayer layer : spec.layers()) {
            if (!layer.isDisplay()) continue;
            int count = Math.min(layer.count(), left);
            if (count > 0) left -= rig.spawn(layer, count, anchor);
        }
        rig.syncVisibility(anchor);
        return rig;
    }

    private int spawn(AuraLayer layer, int count, Location anchor) {
        Component[] texts = null;
        ItemStack[] items = null;
        BlockData block = null;
        switch (layer.type()) {
            case TEXT -> texts = layer.frames().stream().map(MiniMessage.miniMessage()::deserialize).toArray(Component[]::new);
            case ITEM -> {
                items = layer.frames().stream().map(EffectMaterials::item).filter(Objects::nonNull).toArray(ItemStack[]::new);
                if (items.length == 0) return 0;
            }
            case BLOCK -> {
                block = EffectMaterials.block(layer.frames().getFirst());
                if (block == null) return 0;
            }
        }
        for (int i = 0; i < count; i++) {
            place(layer, i, anchor);
            Component[] layerTexts = texts;
            ItemStack[] layerItems = items;
            BlockData data = block;
            int index = i;
            Display display = switch (layer.type()) {
                case ITEM -> FearlandEntities.spawn(point, ItemDisplay.class, d -> {
                    init(d, layer);
                    d.setItemStack(layerItems[index % layerItems.length]);
                });
                case BLOCK -> FearlandEntities.spawn(point, BlockDisplay.class, d -> {
                    init(d, layer);
                    d.setBlock(data);
                });
                case TEXT -> FearlandEntities.spawn(point, TextDisplay.class, d -> {
                    init(d, layer);
                    d.text(layerTexts[index % layerTexts.length]);
                    d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                    d.setShadowed(true);
                });
            };
            if (only != null) only.showEntity(plugin, display);
            else if (hideFromWearer && wearer != null) wearer.hideEntity(plugin, display);
            elements.add(new Element(layer, i, display, texts, items));
        }
        return count;
    }

    private void init(Display display, AuraLayer layer) {
        if (only != null) display.setVisibleByDefault(false);
        display.setBillboard(layer.billboard());
        display.setTeleportDuration(layer.path() == AuraLayer.Path.SCATTER ? 1 : UPDATE_TICKS);
        display.setViewRange(0.5f);
        display.setShadowRadius(0);
        display.setTransformation(transformation(layer, layer.scale()));
        if (layer.glow() != null) {
            display.setGlowing(true);
            display.setGlowColorOverride(layer.glow());
        }
        if (layer.brightness() >= 0) display.setBrightness(new Display.Brightness(layer.brightness(), layer.brightness()));
    }

    private static Transformation transformation(AuraLayer layer, float scale) {
        // item/text models are centred on the point; a block model has its corner there
        Vector3f translation = layer.type() == DisplaySpec.Type.BLOCK ? new Vector3f(-scale / 2, -scale / 2, -scale / 2) : new Vector3f();
        return new Transformation(translation, new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf());
    }

    /** Sets {@link #point} to element {@code index} of {@code layer} around {@code anchor}. */
    private void place(AuraLayer layer, int index, Location anchor) {
        layer.offset(index, ticks, offset);
        point.setWorld(anchor.getWorld());
        point.setX(anchor.getX() + offset[0]);
        point.setY(anchor.getY() + offset[1]);
        point.setZ(anchor.getZ() + offset[2]);
        // spinning models turn on themselves; the others face away from the wearer
        double yaw = layer.spin() != 0 ? (layer.spin() * ticks / 20.0) % 360
            : -Math.toDegrees(Math.atan2(offset[0], offset[2]));
        point.setYaw((float) yaw);
        point.setPitch(0);
    }

    /**
     * False when a display was removed by something else (chunk unload, purge), the world changed or the anchor
     * jumped: close the rig and open a new one.
     */
    public boolean healthy(@NotNull Location anchor) {
        if (anchor.getWorld() != last.getWorld() || anchor.distanceSquared(last) > MAX_STEP_SQUARED) return false;
        for (int i = 0; i < elements.size(); i++) {
            if (!elements.get(i).display.isValid()) return false;
        }
        return true;
    }

    /** Advances {@value #UPDATE_TICKS} ticks around {@code anchor} (the feet): moves displays and emits every particle. */
    public void tick(@NotNull Location anchor) {
        ticks += UPDATE_TICKS;
        viewersReady = false;
        walking = walking(walking, anchor.getX() - last.getX(), anchor.getZ() - last.getZ());
        remember(anchor);
        boolean conceal = walking > 0 || wearer != null && PreviewConceal.active(wearer.getUniqueId());
        if (conceal != concealed) {
            concealed = conceal;
            showToWearer(!conceal);
        }
        for (int i = 0; i < elements.size(); i++) {
            Element element = elements.get(i);
            AuraLayer layer = element.layer;
            if (!element.display.isValid()) continue;
            boolean shown = layer.active(ticks);
            if (shown != element.shown) {
                element.shown = shown;
                element.display.setViewRange(shown ? 0.5f : 0f);
            }
            if (!shown) continue;
            animate(element);
            place(layer, element.index, anchor);
            element.display.teleport(point);
        }
        for (int i = 0; i < spec.layers().size(); i++) {
            AuraLayer layer = spec.layers().get(i);
            if (!layer.isDisplay() && ticks % layer.every() == 0 && layer.active(ticks)
                && !(walking > 0 && ground(layer))) particles(layer, anchor);
        }
        if (AuraFeature.newRound(ticks, UPDATE_TICKS)) effectRound(anchor, ticks / AuraFeature.PERIOD);
        if (ticks % 20 == 0) syncVisibility(anchor);
    }

    /** Updates of walking left after a step of ({@code dx}, {@code dz}). */
    static int walking(int left, double dx, double dz) {
        if (dx * dx + dz * dz >= WALK_STEP * WALK_STEP) return SETTLE_UPDATES;
        return Math.max(0, left - 1);
    }

    private static boolean ground(AuraLayer layer) {
        return layer.y() + layer.height() < 0.5;
    }

    private void showToWearer(boolean show) {
        if (wearer == null || only != null || hideFromWearer) return;
        for (int i = 0; i < elements.size(); i++) {
            Display display = elements.get(i).display;
            if (show && ViewerPrefs.sees(wearer, wearer.getUniqueId(), i)) wearer.showEntity(plugin, display);
            else wearer.hideEntity(plugin, display);
        }
    }

    private void animate(Element element) {
        AuraLayer layer = element.layer;
        if (layer.frames().size() > 1) {
            int frame = layer.frame(element.index, ticks);
            if (frame != element.frame) {
                element.frame = frame;
                if (element.texts != null) ((TextDisplay) element.display).text(element.texts[frame]);
                else if (element.items != null) ((ItemDisplay) element.display).setItemStack(element.items[frame % element.items.length]);
            }
        }
        if (layer.pulse() > 0 && ticks % layer.frameTicks() == 0) {
            element.large = !element.large;
            element.display.setInterpolationDelay(0);
            element.display.setInterpolationDuration(layer.frameTicks());
            element.display.setTransformation(transformation(layer,
                (float) (layer.scale() * (element.large ? 1 + layer.pulse() : 1 - layer.pulse()))));
        }
    }

    private void particles(AuraLayer layer, Location anchor) {
        List<Player> to = viewers(anchor);
        if (to.isEmpty()) return;
        EffectSpec particle = layer.particle();
        // reduced intensity: every other element of the layer, or every other emission of a single one
        boolean oddRound = ticks / Math.max(1, layer.every()) % 2 != 0;
        for (int i = 0; i < layer.count(); i++) {
            layer.offset(i, ticks, offset);
            boolean skip = layer.count() > 1 ? i % 2 != 0 : oddRound;
            particle.emit(to, anchor.getX() + offset[0], anchor.getY() + offset[1] + particle.y(), anchor.getZ() + offset[2], skip);
        }
    }

    /**
     * The classic {@code effect} of the aura for one particle round (see {@link AuraFeature#newRound}): at the anchor,
     * or on the rotating ring of {@code pattern: ring}.
     */
    private void effectRound(@NotNull Location anchor, long round) {
        if (spec.effect().isEmpty() || round % spec.everyRounds() != 0) return;
        Player hidden = hideFromWearer || concealed ? wearer : null;
        List<Player> restricted = only == null ? null : List.of(only);
        if (!spec.ring()) {
            spec.effect().play(null, anchor, hidden, restricted, null, wearer);
            return;
        }
        double start = Math.toRadians(spec.spin() * round * AuraFeature.PERIOD / 20.0);
        double step = 2 * Math.PI / spec.points();
        center.setWorld(anchor.getWorld());
        for (int i = 0; i < spec.points(); i++) {
            double angle = start + step * i;
            center.setX(anchor.getX() + Math.cos(angle) * spec.ringRadius());
            center.setY(anchor.getY());
            center.setZ(anchor.getZ() + Math.sin(angle) * spec.ringRadius());
            spec.effect().play(null, center, hidden, restricted, null, wearer, i);
        }
    }

    /** Stateless particles of round {@code round} (classic effect and particle layers), without displays. */
    static void particlesRound(@NotNull AuraSpec spec, @NotNull Location anchor, long round, @Nullable Player viewer) {
        AuraRig rig = new AuraRig(null, "", spec, viewer, null, false);
        rig.effectRound(anchor, round);
        rig.ticks = round * AuraFeature.PERIOD;
        for (AuraLayer layer : spec.layers()) {
            if (layer.isDisplay() || round % Math.max(1, layer.every() / AuraFeature.PERIOD) != 0) continue;
            if (layer.active(rig.ticks)) rig.particles(layer, anchor);
        }
    }

    private List<Player> viewers(Location anchor) {
        if (viewersReady) return viewers;
        viewersReady = true;
        viewers.clear();
        World world = anchor.getWorld();
        if (world == null) return viewers;
        if (only != null) {
            if (only.isOnline() && only.getWorld() == world) viewers.add(only);
            return viewers;
        }
        for (Player player : world.getPlayers()) {
            if ((hideFromWearer || concealed) && player == wearer) continue;
            player.getLocation(center);
            if (center.distanceSquared(anchor) > PARTICLE_REACH * PARTICLE_REACH) continue;
            if (wearer != null && player != wearer && !player.canSee(wearer)) continue;
            if (wearer != null && !ViewerPrefs.sees(player, wearer.getUniqueId(), 0)) continue;
            viewers.add(player);
        }
        return viewers;
    }

    /**
     * Applies who sees which display: nobody who cannot see the wearer (hidden by another plugin), the wearer not while
     * concealed, and each viewer's {@link ViewerPrefs}.
     */
    private void syncVisibility(Location anchor) {
        World world = anchor.getWorld();
        if (only != null || wearer == null || elements.isEmpty() || world == null) return;
        for (Player player : world.getPlayers()) {
            boolean never = player == wearer ? hideFromWearer || concealed : !player.canSee(wearer);
            boolean shownBefore = !hiddenFrom.contains(player.getUniqueId());
            boolean any = false;
            for (int i = 0; i < elements.size(); i++) {
                Display display = elements.get(i).display;
                // hidden again on every pass: a relogged viewer starts without the hidden state
                if (never || !ViewerPrefs.sees(player, wearer.getUniqueId(), i)) {
                    player.hideEntity(plugin, display);
                    any = true;
                } else if (!shownBefore) {
                    player.showEntity(plugin, display);
                }
            }
            if (any) hiddenFrom.add(player.getUniqueId());
            else hiddenFrom.remove(player.getUniqueId());
        }
    }

    private void remember(Location anchor) {
        last.setWorld(anchor.getWorld());
        last.setX(anchor.getX());
        last.setY(anchor.getY());
        last.setZ(anchor.getZ());
    }

    /** Continues the animation of the rig this one replaces, so effect rounds and slow layers are not restarted. */
    void resume(@NotNull AuraRig previous) {
        ticks = previous.ticks;
    }

    public @NotNull String cosmeticId() {
        return cosmeticId;
    }

    /** Live display entities of this rig. */
    public int entities() {
        return elements.size();
    }

    @Override
    public void close() {
        for (Element element : elements) FearlandEntities.remove(element.display);
        elements.clear();
        hiddenFrom.clear();
    }
}
