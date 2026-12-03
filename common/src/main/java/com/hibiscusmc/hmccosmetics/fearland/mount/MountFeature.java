package com.hibiscusmc.hmccosmetics.fearland.mount;

import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticHideEvent;
import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticRemoveEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.emote.EmoteService;
import com.hibiscusmc.hmccosmetics.fearland.entity.CommandBinding;
import com.hibiscusmc.hmccosmetics.fearland.entity.Equipped;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandMessages;
import com.hibiscusmc.hmccosmetics.fearland.entity.WorldFilter;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import io.papermc.paper.entity.TeleportFlag;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Mounts (COS-13), design decision 7. The player rides an invisible marker ArmorStand (MODEL, DISPLAY) or a
 * visible mob without AI (ENTITY); one shared task reads {@code Player#getCurrentInput}, runs
 * {@link MountPhysics} and moves the vehicle with {@code teleport(..., RETAIN_PASSENGERS)}.
 *
 * <p>MODEL: the ModelEngine model lives on a second invisible stand on the ground ({@code body}), while the rider's
 * seat stand is raised by {@code seat-height}; both are teleported together. DISPLAY: the BlockDisplays are
 * passengers of the seat stand (their translation is compensated for the seat height).
 *
 * <p>Config ({@code fearland.yml > mounts}): {@code worlds} (allowlist), {@code blocked-worlds},
 * {@code ride-offset} (0.6: how far below the seat stand a riding player's feet are, a vanilla constant that is
 * tunable here if the seat looks wrong), {@code step-height} (1.0), {@code width} (0.8 for stands).
 */
public final class MountFeature implements FearlandFeature, Listener {

    private final Map<UUID, Mount> mounts = new ConcurrentHashMap<>();
    private Plugin plugin;
    private BukkitTask task;
    private boolean ownTeleport;
    private boolean dismissing;

    private static final class Mount {
        final UUID owner;
        final MountSpec spec;
        final World world;
        final Entity vehicle;
        final @Nullable Entity body;
        final List<BlockDisplay> parts;
        final @Nullable MountModel model;
        final MountPhysics.Params params;
        final double seatLift;
        final AnimationTracker animation = new AnimationTracker();
        MountPhysics.State state;
        float yaw;
        long ticks;

        Mount(UUID owner, MountSpec spec, World world, Entity vehicle, @Nullable Entity body, List<BlockDisplay> parts,
              @Nullable MountModel model, MountPhysics.Params params, double seatLift, MountPhysics.State state, float yaw) {
            this.owner = owner;
            this.spec = spec;
            this.world = world;
            this.vehicle = vehicle;
            this.body = body;
            this.parts = parts;
            this.model = model;
            this.params = params;
            this.seatLift = seatLift;
            this.state = state;
            this.yaw = yaw;
        }
    }

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        MountService.feature = this;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 1, 1);
        if (plugin instanceof JavaPlugin java) CommandBinding.bind(java, "montaria", new CommandHandler());
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        org.bukkit.event.HandlerList.unregisterAll(this);
        for (UUID id : List.copyOf(mounts.keySet())) dismiss(id);
        MountService.feature = null;
    }

    @Override
    public void reload() {
        for (UUID id : List.copyOf(mounts.keySet())) dismiss(id); // the new catalog applies to the next summon
    }

    boolean isMounted(UUID owner) {
        return mounts.containsKey(owner);
    }

    // ---- summon / dismiss

    boolean summon(Player player) {
        if (mounts.containsKey(player.getUniqueId())) return true;
        FearlandSettings settings = FearlandSettings.get();
        if (!settings.enabled(Category.MONTARIAS)) return fail(player, "mount-disabled");
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null) return fail(player, "mount-busy");
        if (user.isHidden()) return fail(player, "mount-hidden");
        FearlandCosmetic cosmetic = Equipped.active(player, CosmeticSlot.MOUNT);
        if (cosmetic == null) return fail(player, "mount-none");
        if (!Equipped.canUse(player, cosmetic)) return fail(player, "mount-denied");
        ConfigurationNode section = settings.section("mounts");
        if (!WorldFilter.parse(section, "worlds", "blocked-worlds").allows(player.getWorld().getName())) return fail(player, "mount-world");
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR || player.isFlying() || player.isGliding()
            || player.isInWater() || player.isInLava() || player.isInsideVehicle()) {
            return fail(player, "mount-busy");
        }
        MountSpec spec;
        try {
            spec = MountSpec.parse(cosmetic);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Mount " + cosmetic.getId() + " is invalid", e);
            return fail(player, "mount-unavailable");
        }
        if (spec.type() == MountSpec.Type.MODEL && !modelAvailable(spec.model())) {
            plugin.getLogger().warning("Mount " + cosmetic.getId() + ": ModelEngine model '" + spec.model() + "' is not available");
            return fail(player, "mount-unavailable");
        }
        EmoteService.stop(player);
        Mount mount = null;
        try {
            mount = create(player, spec, section);
            if (!mount.vehicle.addPassenger(player) || player.getVehicle() != mount.vehicle) {
                destroy(mount); // refused, e.g. another plugin cancelled the EntityMountEvent (entities are tagged by FearlandEntities.spawn)
                return fail(player, "mount-refused");
            }
            mounts.put(player.getUniqueId(), mount);
            if (mount.model != null) mount.model.play(spec.idle());
            return true;
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Mount " + cosmetic.getId() + " could not be summoned", e);
            if (mount != null) destroy(mount);
            mounts.remove(player.getUniqueId());
            return fail(player, "mount-unavailable");
        }
    }

    private static boolean fail(Player player, String message) {
        FearlandMessages.notice(player, message);
        return false;
    }

    private static boolean modelAvailable(@Nullable String model) {
        if (model == null || !Bukkit.getPluginManager().isPluginEnabled("ModelEngine")) return false;
        try {
            return MountModel.exists(model);
        } catch (LinkageError e) {
            return false;
        }
    }

    private Mount create(Player player, MountSpec spec, ConfigurationNode section) {
        Location at = player.getLocation();
        World world = at.getWorld();
        double rideOffset = section.node("ride-offset").getDouble(0.6);
        double seatLift = spec.type() == MountSpec.Type.ENTITY ? 0 : spec.seatHeight() + rideOffset;
        float yaw = at.getYaw();
        MountPhysics.State state = new MountPhysics.State(at.getX(), at.getY(), at.getZ(), 0, true);
        Location ground = new Location(world, at.getX(), at.getY() + spec.hover(), at.getZ(), yaw, 0);
        Location seat = ground.clone().add(0, seatLift, 0);
        double step = section.node("step-height").getDouble(1.0);
        double width = section.node("width").getDouble(0.8);

        switch (spec.type()) {
            case ENTITY -> {
                @SuppressWarnings("unchecked")
                Class<Entity> cls = (Class<Entity>) spec.entity().getEntityClass();
                Entity mob = FearlandEntities.spawn(seat, cls, e -> {
                    if (e instanceof Ageable ageable) ageable.setAdult();
                    if (e instanceof org.bukkit.entity.AbstractHorse horse) horse.setTamed(true);
                    if (e instanceof LivingEntity living) FearlandEntities.setScale(living, spec.modelScale());
                });
                MountPhysics.Params params = new MountPhysics.Params(spec.speed(), spec.jump(), Math.max(width, mob.getWidth()),
                    mob.getHeight() + 0.8, step);
                return new Mount(player.getUniqueId(), spec, world, mob, null, new ArrayList<>(), null, params, seatLift, state, yaw);
            }
            case MODEL -> {
                ArmorStand body = standAt(ground);
                ArmorStand seatStand = standAt(seat);
                MountModel model;
                try {
                    model = new MountModel(body, spec.model(), spec.modelScale());
                } catch (RuntimeException | LinkageError e) {
                    FearlandEntities.remove(body);
                    FearlandEntities.remove(seatStand);
                    throw e;
                }
                MountPhysics.Params params = new MountPhysics.Params(spec.speed(), spec.jump(), width, spec.seatHeight() + 1.9, step);
                return new Mount(player.getUniqueId(), spec, world, seatStand, body, new ArrayList<>(), model, params, seatLift, state, yaw);
            }
            default -> {
                ArmorStand seatStand = standAt(seat);
                List<BlockDisplay> parts = new ArrayList<>();
                for (MountSpec.Part part : spec.blocks()) {
                    BlockDisplay display = FearlandEntities.spawn(seat, BlockDisplay.class, d -> {
                        d.setBlock(part.block());
                        d.setTeleportDuration(2);
                        d.setInterpolationDuration(0);
                        // translation is relative to the ground point under the rider; the display sits at the seat
                        d.setTransformation(new Transformation(new Vector3f(part.tx(), part.ty() - (float) seatLift, part.tz()),
                            new AxisAngle4f(), new Vector3f(part.sx(), part.sy(), part.sz()), new AxisAngle4f()));
                        d.setRotation(yaw, 0);
                    });
                    seatStand.addPassenger(display);
                    parts.add(display);
                }
                MountPhysics.Params params = new MountPhysics.Params(spec.speed(), spec.jump(), width, spec.seatHeight() + 1.9, step);
                return new Mount(player.getUniqueId(), spec, world, seatStand, null, parts, null, params, seatLift, state, yaw);
            }
        }
    }

    private static ArmorStand standAt(Location at) {
        return FearlandEntities.spawn(at, ArmorStand.class, stand -> {
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setBasePlate(false);
            stand.setArms(false);
        });
    }

    boolean dismiss(UUID owner) {
        Mount mount = mounts.remove(owner);
        if (mount == null) return false;
        dismissing = true;
        try {
            Player player = Bukkit.getPlayer(owner);
            if (player != null && player.getVehicle() == mount.vehicle) player.leaveVehicle();
            destroy(mount);
        } finally {
            dismissing = false;
        }
        return true;
    }

    private void destroy(Mount mount) {
        if (mount.model != null) {
            try {
                mount.model.destroy();
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(Level.WARNING, "ModelEngine cleanup failed for " + mount.spec.cosmeticId(), e);
            }
        }
        mount.parts.forEach(FearlandEntities::remove);
        FearlandEntities.remove(mount.body);
        FearlandEntities.remove(mount.vehicle);
    }

    // ---- ticking

    private void tickAll() {
        if (mounts.isEmpty()) return;
        for (Mount mount : List.copyOf(mounts.values())) {
            try {
                tick(mount);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Mount of " + mount.owner + " failed; removed", e);
                dismiss(mount.owner);
            }
        }
    }

    private void tick(Mount mount) {
        Player player = Bukkit.getPlayer(mount.owner);
        if (player == null || !player.isOnline() || player.isDead() || player.getWorld() != mount.world
            || !mount.vehicle.isValid() || player.getVehicle() != mount.vehicle
            || player.isFlying() || player.isGliding() || player.isInWater() || player.isInLava()) {
            dismiss(mount.owner);
            return;
        }
        FearlandCosmetic equipped = Equipped.active(player, CosmeticSlot.MOUNT);
        if (equipped == null || !equipped.getId().equals(mount.spec.cosmeticId())) {
            dismiss(mount.owner);
            return;
        }
        Input input = player.getCurrentInput();
        if (input.isSneak()) {
            dismiss(mount.owner);
            return;
        }
        float yaw = player.getLocation().getYaw();
        MountPhysics.State before = mount.state;
        MountPhysics.State after = MountPhysics.step(before,
            new MountPhysics.Input(input.isForward(), input.isBackward(), input.isLeft(), input.isRight(), input.isJump()),
            yaw, mount.params, (x, y, z) -> height(mount.world, x, y, z));
        if (after.y() < mount.world.getMinHeight() - 8) {
            dismiss(mount.owner);
            return;
        }
        mount.state = after;
        double dx = after.x() - before.x();
        double dz = after.z() - before.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        boolean turned = Math.abs(wrap(yaw - mount.yaw)) > 0.5f;
        if (horizontal > 1e-6 || after.y() != before.y() || turned) {
            mount.yaw = yaw;
            place(mount, after, yaw);
        }
        mount.ticks++;
        if (mount.model != null) {
            AnimationTracker.State changed = mount.animation.update(after.grounded(), horizontal);
            if (changed != null) {
                mount.model.play(switch (changed) {
                    case IDLE -> mount.spec.idle();
                    case WALK -> mount.spec.walk();
                    case JUMP -> mount.spec.jumpAnimation();
                });
            }
        }
        if (!mount.spec.effect().isEmpty() && mount.ticks % mount.spec.effectEvery() == 0) {
            mount.spec.effect().play(new Location(mount.world, after.x(), after.y() + mount.spec.hover(), after.z()));
        }
    }

    @SuppressWarnings("removal") // RETAIN_PASSENGERS: deprecated in the API (passengers follow by default); harmless if kept
    private void place(Mount mount, MountPhysics.State state, float yaw) {
        double ground = state.y() + mount.spec.hover();
        ownTeleport = true;
        try {
            if (mount.body != null) mount.body.teleport(new Location(mount.world, state.x(), ground, state.z(), yaw, 0));
            mount.vehicle.teleport(new Location(mount.world, state.x(), ground + mount.seatLift, state.z(), yaw, 0),
                TeleportFlag.EntityState.RETAIN_PASSENGERS);
        } finally {
            ownTeleport = false;
        }
        if (mount.vehicle instanceof LivingEntity living) living.setBodyYaw(yaw);
        for (BlockDisplay part : mount.parts) part.setRotation(yaw, 0);
    }

    private static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d > 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    /** Collision top of one block cell (0 = passable); unloaded chunks and the sky count as walls. */
    private static double height(World world, int x, int y, int z) {
        if (y < world.getMinHeight()) return 0;
        if (y >= world.getMaxHeight()) return 0;
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return 2.0;
        Block block = world.getBlockAt(x, y, z);
        if (block.isPassable()) return 0;
        double top = 0;
        for (BoundingBox box : block.getCollisionShape().getBoundingBoxes()) top = Math.max(top, box.getMaxY());
        return top;
    }

    // ---- events

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (dismissing || !(event.getEntity() instanceof Player player)) return;
        Mount mount = mounts.get(player.getUniqueId());
        if (mount != null && event.getDismounted() == mount.vehicle) {
            Bukkit.getScheduler().runTask(plugin, () -> dismiss(player.getUniqueId())); // not inside the event
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (ownTeleport || !mounts.containsKey(event.getPlayer().getUniqueId())) return;
        UUID id = event.getPlayer().getUniqueId();
        Bukkit.getScheduler().runTask(plugin, () -> dismiss(id)); // not inside the teleport
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        dismiss(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        dismiss(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        dismiss(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onUnequip(PlayerCosmeticRemoveEvent event) {
        if (event.getCosmetic().getSlot() == CosmeticSlot.MOUNT) dismiss(event.getUser().getUniqueId());
    }

    @EventHandler
    public void onHide(PlayerCosmeticHideEvent event) {
        dismiss(event.getUser().getUniqueId());
    }

    private final class CommandHandler implements CommandExecutor, TabCompleter {
        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
            if (!(sender instanceof Player player)) return true;
            if (!dismiss(player.getUniqueId())) summon(player);
            return true;
        }

        @Override
        public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
            return List.of();
        }
    }
}
