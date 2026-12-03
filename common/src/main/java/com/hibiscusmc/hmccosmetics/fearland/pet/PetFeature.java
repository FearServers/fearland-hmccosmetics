package com.hibiscusmc.hmccosmetics.fearland.pet;

import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticRemoveEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.effect.PlayerGate;
import com.hibiscusmc.hmccosmetics.fearland.entity.Collision;
import com.hibiscusmc.hmccosmetics.fearland.entity.Equipped;
import com.hibiscusmc.hmccosmetics.fearland.entity.ModelActor;
import com.hibiscusmc.hmccosmetics.fearland.mount.AnimationTracker;
import org.jetbrains.annotations.Nullable;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Pets (COS-08). The equipped PET cosmetic is the truth: one shared task every tick reconciles every online
 * player (spawn when equipped, follow, remove when unequipped, hidden, dead, in another world or disabled).
 * Events only make the removal immediate.
 */
public final class PetFeature implements FearlandFeature, Listener {

    private static final int PERIOD = 1;

    private final Map<UUID, Pet> pets = new HashMap<>();
    private Plugin plugin;
    private BukkitTask task;
    private long tick;

    private static final class Pet {
        final PetSpec spec;
        final Entity entity;
        final @Nullable ModelActor actor;
        final AnimationTracker tracker;
        PetMath.Point position;
        float yaw;
        boolean moving;
        double hopPhase;

        Pet(PetSpec spec, Entity entity, @Nullable ModelActor actor, PetMath.Point position, float yaw) {
            this.spec = spec;
            this.entity = entity;
            this.actor = actor;
            this.position = position;
            this.yaw = yaw;
            this.tracker = new AnimationTracker((spec.gait().walkSpeed() + spec.gait().runSpeed()) / 2);
        }

        boolean valid() {
            return actor != null ? actor.isValid() : entity.isValid();
        }

        void remove() {
            if (actor != null) actor.remove();
            else FearlandEntities.remove(entity);
        }
    }

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, PERIOD, PERIOD);
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        org.bukkit.event.HandlerList.unregisterAll(this);
        removeAll();
    }

    @Override
    public void reload() {
        removeAll(); // respawned by the next tick with the new catalog
    }

    private void removeAll() {
        pets.values().forEach(Pet::remove);
        pets.clear();
    }

    private void remove(UUID owner) {
        Pet pet = pets.remove(owner);
        if (pet != null) pet.remove();
    }

    private void tick() {
        tick += PERIOD;
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                reconcile(player);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Pet of " + player.getName() + " failed; removed", e);
                remove(player.getUniqueId());
            }
        }
        for (Iterator<UUID> it = pets.keySet().iterator(); it.hasNext(); ) {
            UUID owner = it.next();
            Player player = Bukkit.getPlayer(owner);
            if (player == null) {
                pets.get(owner).remove();
                it.remove();
            }
        }
    }

    private void reconcile(Player player) {
        UUID id = player.getUniqueId();
        Pet current = pets.get(id);
        FearlandCosmetic wanted = player.isDead() ? null : PlayerGate.worn(player, CosmeticSlot.PET); // hidden, spectator, invisible: no pet
        if (wanted == null) {
            if (current != null) remove(id);
            return;
        }
        if (current != null && (!current.valid() || !current.spec.cosmeticId().equals(wanted.getId())
            || current.entity.getWorld() != player.getWorld() || current.entity.isDead())) {
            remove(id);
            current = null;
        }
        if (current == null) {
            current = spawn(player, wanted);
            if (current == null) return;
            pets.put(id, current);
        }
        follow(player, current);
    }

    private Pet spawn(Player owner, FearlandCosmetic cosmetic) {
        PetSpec spec;
        try {
            spec = PetSpec.parse(cosmetic);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Pet " + cosmetic.getId() + " is invalid: " + e.getMessage());
            return null;
        }
        Location o = owner.getLocation();
        float yaw = o.getYaw();
        double rad = Math.toRadians(yaw);
        // appears beside the owner, at the stop distance, on the ground
        PetMath.Point at = new PetMath.Point(o.getX() + Math.cos(rad) * spec.gait().stop(), o.getY(), o.getZ() + Math.sin(rad) * spec.gait().stop());
        double y = ground(owner.getWorld(), at.x(), at.z(), o.getY()) + spec.hover();
        Location location = new Location(owner.getWorld(), at.x(), y, at.z(), yaw, 0);
        if (spec.isModel()) {
            ModelActor actor = ModelActor.of(cosmetic, location);
            if (actor == null) {
                plugin.getLogger().warning("Pet " + cosmetic.getId() + ": ModelEngine model '" + spec.model() + "' is not available");
                return null;
            }
            return new Pet(spec, actor.base(), actor, new PetMath.Point(at.x(), y, at.z()), yaw);
        }
        Entity entity;
        if (spec.isDisplay()) {
            entity = FearlandEntities.spawn(location, ItemDisplay.class, display -> {
                display.setItemStack(spec.display());
                display.setItemDisplayTransform(spec.transform());
                display.setTeleportDuration(2);
                float s = (float) spec.scale();
                display.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
            });
        } else {
            @SuppressWarnings("unchecked")
            Class<Entity> type = (Class<Entity>) spec.type().getEntityClass();
            entity = FearlandEntities.spawn(location, type, mob -> {
                if (mob instanceof Slime slime) slime.setSize(1);
                if (mob instanceof Bat bat) bat.setAwake(true);
                mob.setVisibleByDefault(true);
                if (mob instanceof LivingEntity living) {
                    living.setInvisible(false);
                    FearlandEntities.setScale(living, spec.scale());
                }
            });
        }
        return new Pet(spec, entity, null, new PetMath.Point(at.x(), y, at.z()), yaw);
    }

    private static double ground(org.bukkit.World world, double x, double z, double fromY) {
        return PetMath.groundY((bx, by, bz) -> Collision.height(world, bx, by, bz), x, z, fromY + 1.0, 8);
    }

    private void follow(Player owner, Pet pet) {
        PetSpec spec = pet.spec;
        Location o = owner.getLocation();
        PetMath.Step step = PetMath.follow(pet.position, new PetMath.Point(o.getX(), o.getY(), o.getZ()), spec.gait(), pet.moving);
        pet.moving = step.speed() > 0;
        double x = step.to().x();
        double z = step.to().z();
        double dx = x - pet.position.x();
        double dz = z - pet.position.z();
        // face where it walks, or the owner while resting (turning at most 30 degrees a tick)
        double faceX = pet.moving ? dx : o.getX() - x;
        double faceZ = pet.moving ? dz : o.getZ() - z;
        if (faceX * faceX + faceZ * faceZ > 1e-8) {
            float wanted = (float) Math.toDegrees(Math.atan2(-faceX, faceZ));
            float diff = wrap(wanted - pet.yaw);
            pet.yaw = step.teleport() ? wanted : pet.yaw + Math.max(-30f, Math.min(30f, diff));
        }
        double groundY = ground(owner.getWorld(), x, z, Math.max(o.getY(), pet.position.y() - spec.hover()));
        double wantedY = groundY + spec.hover();
        if (spec.bob() > 0) wantedY += Math.sin(tick * 0.15) * spec.bob();
        if (pet.moving && spec.hop() > 0) {
            pet.hopPhase += 0.45;
            wantedY += Math.abs(Math.sin(pet.hopPhase)) * spec.hop();
        } else {
            pet.hopPhase = 0;
        }
        // lands on the ground at once; floating pets glide
        double y = spec.hover() > 0 || spec.bob() > 0 ? pet.position.y() + (wantedY - pet.position.y()) * 0.3 : wantedY;
        pet.position = new PetMath.Point(x, y, z);
        Location to = new Location(owner.getWorld(), x, y, z, pet.yaw, 0);
        if (pet.actor != null) pet.actor.teleport(to);
        else pet.entity.teleport(to);
        if (pet.entity instanceof LivingEntity living) living.setBodyYaw(pet.yaw);
        if (pet.actor != null) {
            pet.tracker.update(true, step.speed());
            pet.actor.state(pet.tracker.current(), step.speed());
        }
        if (!spec.effect().isEmpty() && tick % spec.effectEvery() < PERIOD) spec.effect().play(to);
    }

    private static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d > 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    @EventHandler
    public void onRemove(PlayerCosmeticRemoveEvent event) {
        if (event.getCosmetic().getSlot() == CosmeticSlot.PET) remove(event.getUser().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        // a long teleport would leave the pet behind for a tick; it respawns beside the owner
        if (!event.getFrom().getWorld().equals(event.getTo().getWorld()) || event.getFrom().distanceSquared(event.getTo()) > 64 * 64) {
            remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onDeath(org.bukkit.event.entity.PlayerDeathEvent event) {
        remove(event.getEntity().getUniqueId());
    }
}
