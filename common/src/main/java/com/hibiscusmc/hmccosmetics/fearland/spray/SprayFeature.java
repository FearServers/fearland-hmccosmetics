package com.hibiscusmc.hmccosmetics.fearland.spray;

import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.fearland.Category;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.entity.CommandBinding;
import com.hibiscusmc.hmccosmetics.fearland.entity.Cooldowns;
import com.hibiscusmc.hmccosmetics.fearland.entity.Equipped;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandMessages;
import com.hibiscusmc.hmccosmetics.fearland.entity.WorldFilter;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Sprays (COS-11). Equipping selects the spray; {@code /spray} or sneak + swap-hand applies it on the solid block
 * face the player looks at. Never touches blocks. Expiry runs on one shared task; entities are not persistent, so
 * they also vanish on restart. Config {@code fearland.yml > sprays}: {@code duration-seconds} (60),
 * {@code cooldown-seconds} (30), {@code max-per-player} (1), {@code max-total} (40), {@code max-distance} (5),
 * {@code min-spacing} (0.5), {@code worlds} (allowlist; empty = all), {@code blocked-worlds}.
 */
public final class SprayFeature implements FearlandFeature, Listener {

    private static final double FACE_OFFSET = 0.02;

    private final Map<UUID, TextDisplay> displays = new HashMap<>();
    private SprayBook book = new SprayBook(new SprayBook.Limits(60_000, 30_000, 1, 40, 0.5), System::currentTimeMillis);
    private double maxDistance = 5;
    private Plugin plugin;
    private BukkitTask task;

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        readSettings();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::expire, 20, 20);
        if (plugin instanceof JavaPlugin java) CommandBinding.bind(java, "spray", new CommandHandler());
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        org.bukkit.event.HandlerList.unregisterAll(this);
        displays.values().forEach(FearlandEntities::remove);
        displays.clear();
        book.clear();
    }

    @Override
    public void reload() {
        readSettings();
    }

    private void readSettings() {
        ConfigurationNode s = FearlandSettings.get().section("sprays");
        maxDistance = Math.max(1, s.node("max-distance").getDouble(5));
        SprayBook.Limits limits = new SprayBook.Limits(s.node("duration-seconds").getLong(60) * 1000,
            s.node("cooldown-seconds").getLong(30) * 1000, Math.max(1, s.node("max-per-player").getInt(1)),
            Math.max(1, s.node("max-total").getInt(40)), s.node("min-spacing").getDouble(0.5));
        book.limits(limits);
    }

    private void expire() {
        for (UUID id : book.expire()) FearlandEntities.remove(displays.remove(id));
        for (UUID id : book.ids()) { // entity gone (world unloaded, killed by a command): forget it
            TextDisplay display = displays.get(id);
            if (display == null || !display.isValid()) {
                displays.remove(id);
                book.remove(id);
            }
        }
    }

    /** Applies the equipped spray. Returns whether one was placed (failures tell the player on the action bar). */
    public boolean apply(@NotNull Player player) {
        FearlandSettings settings = FearlandSettings.get();
        if (!settings.enabled(Category.SPRAYS)) {
            FearlandMessages.notice(player, "spray-disabled");
            return false;
        }
        FearlandCosmetic cosmetic = Equipped.active(player, CosmeticSlot.SPRAY);
        if (cosmetic == null) {
            FearlandMessages.notice(player, "spray-none");
            return false;
        }
        if (!Equipped.canUse(player, cosmetic)) {
            FearlandMessages.notice(player, "spray-none");
            return false;
        }
        if (!WorldFilter.parse(settings.section("sprays"), "worlds", "blocked-worlds").allows(player.getWorld().getName())) {
            FearlandMessages.notice(player, "spray-world");
            return false;
        }
        RayTraceResult ray = player.rayTraceBlocks(maxDistance);
        Block block = ray == null ? null : ray.getHitBlock();
        BlockFace face = ray == null ? null : ray.getHitBlockFace();
        if (block == null || face == null || ray.getHitPosition() == null || !block.getBlockData().isFaceSturdy(face, BlockSupport.FULL)) {
            FearlandMessages.notice(player, "spray-target", (int) maxDistance);
            return false;
        }
        GlyphSpec glyph;
        try {
            glyph = GlyphSpec.parse(cosmetic);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Spray " + cosmetic.getId() + " is invalid", e);
            return false;
        }
        var hit = ray.getHitPosition();
        SprayGeometry.Placement at = SprayGeometry.place(hit.getX(), hit.getY(), hit.getZ(),
            face.getModX(), face.getModY(), face.getModZ(), player.getLocation().getYaw(), FACE_OFFSET);
        String world = player.getWorld().getName();
        SprayBook.Verdict verdict = book.check(player.getUniqueId(), world, at.x(), at.y(), at.z());
        switch (verdict) {
            case COOLDOWN -> {
                FearlandMessages.notice(player, "spray-cooldown", Cooldowns.seconds(book.cooldownRemainingMillis(player.getUniqueId())));
                return false;
            }
            case CROWDED -> {
                FearlandMessages.notice(player, "spray-crowded");
                return false;
            }
            case TOO_CLOSE -> {
                FearlandMessages.notice(player, "spray-close");
                return false;
            }
            default -> { }
        }
        TextDisplay display = FearlandEntities.spawn(new Location(player.getWorld(), at.x(), at.y(), at.z(), at.yaw(), at.pitch()),
            TextDisplay.class, d -> {
                d.text(glyph.component());
                d.setBillboard(Display.Billboard.FIXED);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(false);
                d.setSeeThrough(false);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(0.5f);
                d.setTransformation(new Transformation(new Vector3f(0, -0.5f * glyph.height() * glyph.scale(), 0), new AxisAngle4f(),
                    new Vector3f(glyph.scale(), glyph.scale(), glyph.scale()), new AxisAngle4f()));
            });
        UUID id = display.getUniqueId();
        for (UUID evicted : book.add(player.getUniqueId(), id, world, at.x(), at.y(), at.z())) {
            FearlandEntities.remove(displays.remove(evicted));
        }
        displays.put(id, display);
        return true;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        book.clearCooldown(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking() || Equipped.active(player, CosmeticSlot.SPRAY) == null) return;
        event.setCancelled(true);
        apply(player);
    }

    private final class CommandHandler implements CommandExecutor, TabCompleter {
        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
            if (sender instanceof Player player) apply(player);
            return true;
        }

        @Override
        public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
            return List.of();
        }
    }
}
