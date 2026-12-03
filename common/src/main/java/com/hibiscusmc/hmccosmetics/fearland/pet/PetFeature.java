package com.hibiscusmc.hmccosmetics.fearland.pet;

import com.hibiscusmc.hmccosmetics.api.events.PlayerCosmeticRemoveEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.effect.PlayerGate;
import com.hibiscusmc.hmccosmetics.fearland.entity.Equipped;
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
 * Pets (COS-08). The equipped PET cosmetic is the truth: one shared task every 2 ticks reconciles every online
 * player (spawn when equipped, follow, remove when unequipped, hidden, dead, in another world or disabled).
 * Events only make the removal immediate.
 */
public final class PetFeature implements FearlandFeature, Listener {

    private static final int PERIOD = 2;

    private final Map<UUID, Pet> pets = new HashMap<>();
    private Plugin plugin;
    private BukkitTask task;
    private long tick;

    private static final class Pet {
        final PetSpec spec;
        final Entity entity;
        PetMath.Point position;

        Pet(PetSpec spec, Entity entity, PetMath.Point position) {
            this.spec = spec;
            this.entity = entity;
            this.position = position;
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
        pets.values().forEach(pet -> FearlandEntities.remove(pet.entity));
        pets.clear();
    }

    private void remove(UUID owner) {
        Pet pet = pets.remove(owner);
        if (pet != null) FearlandEntities.remove(pet.entity);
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
                FearlandEntities.remove(pets.get(owner).entity);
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
        if (current != null && (!current.entity.isValid() || !current.spec.cosmeticId().equals(wanted.getId())
            || current.entity.getWorld() != player.getWorld())) {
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
        PetMath.Point at = target(owner, spec, 0);
        Location location = new Location(owner.getWorld(), at.x(), at.y(), at.z(), owner.getLocation().getYaw(), 0);
        Entity entity;
        if (spec.isDisplay()) {
            entity = FearlandEntities.spawn(location, ItemDisplay.class, display -> {
                display.setItemStack(spec.display());
                display.setItemDisplayTransform(spec.transform());
                display.setTeleportDuration(3);
                float s = (float) spec.scale();
                display.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
            });
        } else {
            @SuppressWarnings("unchecked")
            Class<Entity> type = (Class<Entity>) spec.type().getEntityClass();
            entity = FearlandEntities.spawn(location, type, mob -> {
                if (mob instanceof Slime slime) slime.setSize(1);
                if (mob instanceof Bat bat) bat.setAwake(true);
                if (mob instanceof LivingEntity living) FearlandEntities.setScale(living, spec.scale());
            });
        }
        return new Pet(spec, entity, at);
    }

    private PetMath.Point target(Player owner, PetSpec spec, double phase) {
        Location l = owner.getLocation();
        return PetMath.target(l.getX(), l.getY(), l.getZ(), l.getYaw(), spec.side(), spec.up(), spec.back(), spec.bob(), phase);
    }

    private void follow(Player owner, Pet pet) {
        PetSpec spec = pet.spec;
        PetMath.Point goal = target(owner, spec, tick * 0.15);
        // displays interpolate on the client (teleport duration); mobs get a little smoothing server-side
        pet.position = spec.isDisplay() ? goal : PetMath.approach(pet.position, goal, 0.6, 8);
        float yaw = owner.getLocation().getYaw();
        Location to = new Location(owner.getWorld(), pet.position.x(), pet.position.y(), pet.position.z(), yaw, 0);
        pet.entity.teleport(to);
        if (pet.entity instanceof LivingEntity living) living.setBodyYaw(yaw);
        if (!spec.effect().isEmpty() && tick % spec.effectEvery() < PERIOD) spec.effect().play(to);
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
