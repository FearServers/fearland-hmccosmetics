package com.hibiscusmc.hmccosmetics.fearland.emote;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSpec;
import com.hibiscusmc.hmccosmetics.fearland.entity.CommandBinding;
import com.hibiscusmc.hmccosmetics.fearland.entity.Equipped;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandMessages;
import com.hibiscusmc.hmccosmetics.fearland.entity.WorldFilter;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Emotes (COS-04). One shared ticker runs every active emote; everything the emote changed on the player is
 * undone by {@link #end}, which every cancel path goes through.
 *
 * <p>Pose choice: SLEEPING. Without a bed position the vanilla renderer lies the model down using the body yaw
 * (LivingEntityRenderer falls back to the body rotation when there is no bed orientation), face up and on the
 * ground, for every other player. SWIMMING renders the prone swimming model (face down, arms in the stroke
 * animation tied to movement), which looks like floating in the air when not in water; it stays available for
 * scripts that want it.
 *
 * <p>Config ({@code fearland.yml > emotes}): {@code max-duration-ticks} (400), {@code worlds} (allowlist,
 * empty = all), {@code blocked-worlds}, {@code seat-offset} (Y of the invisible seat relative to the feet,
 * -0.05: the rider's feet end up ~0.6 below the seat, which puts the hips on the ground).
 */
public final class EmoteFeature implements FearlandFeature, Listener {

    private static final double MOVE_LIMIT_SQUARED = 0.15 * 0.15;

    private final Map<UUID, Running> running = new HashMap<>();
    private Plugin plugin;
    private BukkitTask task;
    private boolean settingUpSeat;
    private boolean restoring;

    private static final class Running {
        final FearlandCosmetic cosmetic;
        final EmoteScript script;
        final Location start;
        final int maxTicks;
        ArmorStand seat;
        boolean sneakChanged;
        boolean poseSet;
        int tick;

        Running(FearlandCosmetic cosmetic, EmoteScript script, Location start, int maxTicks) {
            this.cosmetic = cosmetic;
            this.script = script;
            this.start = start;
            this.maxTicks = maxTicks;
        }
    }

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        EmoteService.feature = this;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        if (plugin instanceof JavaPlugin java) CommandBinding.bind(java, "emote", new CommandHandler());
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        org.bukkit.event.HandlerList.unregisterAll(this);
        for (UUID id : List.copyOf(running.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) end(player);
        }
        running.clear();
        EmoteService.feature = null;
    }

    @Override
    public void reload() {
        // running emotes keep their already-parsed script; new ones read the new catalog
    }

    // ---- API

    boolean play(Player player, FearlandCosmetic cosmetic) {
        if (cosmetic.getSlot() != CosmeticSlot.EMOTE) return false;
        FearlandSettings settings = FearlandSettings.get();
        if (!settings.enabled(Category.EMOTES)) {
            FearlandMessages.notice(player, "emote-disabled");
            return false;
        }
        if (!Equipped.canUse(player, cosmetic)) {
            FearlandMessages.notice(player, "emote-denied");
            return false;
        }
        ConfigurationNode section = settings.section("emotes");
        WorldFilter worlds = WorldFilter.parse(section, "worlds", "blocked-worlds");
        if (!worlds.allows(player.getWorld().getName()) || busy(player)) {
            FearlandMessages.notice(player, "emote-busy");
            return false;
        }
        EmoteScript script;
        try {
            script = EmoteScript.parse(cosmetic.node("emote"), EffectSpec::parse);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Emote " + cosmetic.getId() + " is invalid", e);
            FearlandMessages.notice(player, "emote-unknown");
            return false;
        }
        end(player); // another emote in progress is replaced
        Running state = new Running(cosmetic, script, player.getLocation().clone(), Math.max(1, section.node("max-duration-ticks").getInt(400)));
        running.put(player.getUniqueId(), state);
        if (script.seat() && !openSeat(player, state, section.node("seat-offset").getDouble(-0.05))) {
            running.remove(player.getUniqueId());
            FearlandMessages.notice(player, "emote-busy");
            return false;
        }
        if (script.pose() != null) {
            player.setPose(script.pose(), true);
            state.poseSet = true;
        }
        runFrames(player, state); // tick 0 now
        return true;
    }

    boolean stop(Player player) {
        return end(player);
    }

    boolean isPlaying(Player player) {
        return running.containsKey(player.getUniqueId());
    }

    private static boolean busy(Player player) {
        return player.isDead() || player.getGameMode() == GameMode.SPECTATOR || player.isFlying() || player.isGliding()
            || player.isSwimming() || player.isInWater() || player.isSleeping() || player.isInsideVehicle();
    }

    private boolean openSeat(Player player, Running state, double offset) {
        try {
            settingUpSeat = true;
            ArmorStand seat = FearlandEntities.spawn(state.start.clone().add(0, offset, 0), ArmorStand.class, stand -> {
                stand.setInvisible(true);
                stand.setMarker(true);
                stand.setSmall(true);
                stand.setBasePlate(false);
            });
            state.seat = seat;
            if (!seat.addPassenger(player)) {
                FearlandEntities.remove(seat);
                state.seat = null;
                return false;
            }
            return true;
        } finally {
            settingUpSeat = false;
        }
    }

    // ---- ticking

    private void tick() {
        if (running.isEmpty()) return;
        for (UUID id : List.copyOf(running.keySet())) {
            Running state = running.get(id);
            Player player = Bukkit.getPlayer(id);
            if (state == null) continue;
            if (player == null || !player.isOnline() || player.isDead()) {
                running.remove(id);
                if (player != null) cleanup(player, state, false);
                continue;
            }
            try {
                if (state.script.seat()) {
                    if (state.seat == null || !state.seat.isValid() || player.getVehicle() != state.seat) {
                        end(player, false); // seat lost to an external dismount/teleport: leave the player where they are
                        continue;
                    }
                } else if (moved(player, state)) {
                    end(player);
                    continue;
                }
                state.tick++;
                if (state.script.finished(state.tick, state.maxTicks)) {
                    end(player);
                    continue;
                }
                runFrames(player, state);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Emote " + state.cosmetic.getId() + " failed; stopped", e);
                end(player);
            }
        }
    }

    private static boolean moved(Player player, Running state) {
        Location now = player.getLocation();
        if (now.getWorld() != state.start.getWorld()) return true;
        double dx = now.getX() - state.start.getX();
        double dz = now.getZ() - state.start.getZ();
        return dx * dx + dz * dz > MOVE_LIMIT_SQUARED;
    }

    private void runFrames(Player player, Running state) {
        for (EmoteScript.Frame frame : state.script.framesAt(state.tick)) {
            if (frame.swing() != null) {
                if (frame.swing() != EmoteScript.Swing.OFF) player.swingMainHand();
                if (frame.swing() != EmoteScript.Swing.MAIN) player.swingOffHand();
            }
            if (frame.sneak() != null && !state.script.seat()) {
                player.setSneaking(frame.sneak());
                state.sneakChanged = true;
            }
            if (frame.jump() > 0 && player.isOnGround() && !state.script.seat()) {
                Vector velocity = player.getVelocity();
                player.setVelocity(new Vector(velocity.getX(), frame.jump(), velocity.getZ()));
            }
            if (!frame.effect().isEmpty()) frame.effect().play(player.getLocation());
        }
    }

    /** Ends the emote of {@code player} and undoes everything it changed. Returns whether one was running. */
    private boolean end(Player player) {
        return end(player, true);
    }

    /** {@code restore} false when something external moved the player: the feet are not put back at the start. */
    private boolean end(Player player, boolean restore) {
        Running state = running.remove(player.getUniqueId());
        if (state == null) return false;
        cleanup(player, state, restore);
        return true;
    }

    private void cleanup(Player player, Running state, boolean restore) {
        if (state.sneakChanged) player.setSneaking(false);
        if (state.poseSet) player.setPose(Pose.STANDING, false);
        if (state.seat != null) {
            boolean wasSeated = player.getVehicle() == state.seat;
            if (wasSeated) player.leaveVehicle();
            FearlandEntities.remove(state.seat);
            state.seat = null;
            if (restore && player.isOnline() && !player.isDead() && player.getWorld() == state.start.getWorld()) {
                try {
                    restoring = true;
                    player.teleport(state.start); // the seat sits below the ground; put the feet back where they were
                } finally {
                    restoring = false;
                }
            }
        }
    }

    // ---- cancellation events

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) end(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        if (restoring || !running.containsKey(event.getPlayer().getUniqueId())) return;
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> end(player, false)); // external teleport (/spawn, warps): keep its destination
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        end(event.getPlayer(), false);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        end(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        end(event.getPlayer(), false);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onMount(EntityMountEvent event) {
        if (settingUpSeat || !(event.getEntity() instanceof Player player)) return;
        Running state = running.get(player.getUniqueId());
        if (state != null && event.getMount() != state.seat) end(player, false);
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Running state = running.get(player.getUniqueId());
        if (state != null && state.seat != null && event.getDismounted() == state.seat && !restoring) {
            boolean own = player.isSneaking(); // sneak is the player leaving on their own; anything else is external
            Bukkit.getScheduler().runTask(plugin, () -> end(player, own)); // not inside the event
        }
    }

    // ---- /emote

    private final class CommandHandler implements CommandExecutor, TabCompleter {
        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
            if (!(sender instanceof Player player)) return true;
            if (args.length == 0) {
                FearlandMessages.notice(player, "emote-unknown");
                return true;
            }
            String id = args[0].toLowerCase(Locale.ROOT);
            if (id.equals("parar") || id.equals("stop")) {
                if (stop(player)) FearlandMessages.notice(player, "emote-stopped");
                return true;
            }
            FearlandCosmetic cosmetic = Equipped.resolve(id, CosmeticSlot.EMOTE, "emote_");
            if (cosmetic == null) FearlandMessages.notice(player, "emote-unknown");
            else play(player, cosmetic);
            return true;
        }

        @Override
        public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
            if (!(sender instanceof Player player) || args.length != 1) return List.of();
            List<String> options = new ArrayList<>(Equipped.ownedShort(player, CosmeticSlot.EMOTE, "emote_"));
            options.add("parar");
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return options.stream().filter(o -> o.startsWith(prefix)).toList();
        }
    }
}
