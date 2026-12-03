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
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import me.lojosho.shaded.configurate.ConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Floating emojis (COS-12): a CENTER-billboard {@code TextDisplay} above the head that pops in (scale
 * interpolation) and floats up, following the player on one shared task. Config
 * {@code fearland.yml > emojis}: {@code duration-ticks} (50), {@code cooldown-seconds} (4), {@code view-range}
 * (0.5 of the display view distance), {@code head-offset} (blocks above the eyes, 0.55), {@code rise} (blocks
 * floated over the duration, 0.35).
 */
public final class EmojiFeature implements FearlandFeature, Listener {

    private static final int PERIOD = 2;
    private static final int POP_TICKS = 6;

    private final Map<UUID, Active> active = new HashMap<>();
    private final Cooldowns cooldowns = new Cooldowns();
    private Plugin plugin;
    private BukkitTask task;

    private static final class Active {
        final TextDisplay display;
        final int duration;
        final double headOffset;
        final double rise;
        int age;

        Active(TextDisplay display, int duration, double headOffset, double rise) {
            this.display = display;
            this.duration = duration;
            this.headOffset = headOffset;
            this.rise = rise;
        }
    }

    @Override
    public void start(@NotNull Plugin plugin) {
        this.plugin = plugin;
        EmojiService.feature = this;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, PERIOD, PERIOD);
        if (plugin instanceof JavaPlugin java) CommandBinding.bind(java, "emoji", new CommandHandler());
    }

    @Override
    public void stop() {
        if (task != null) task.cancel();
        task = null;
        org.bukkit.event.HandlerList.unregisterAll(this);
        active.values().forEach(a -> FearlandEntities.remove(a.display));
        active.clear();
        cooldowns.clear();
        EmojiService.feature = null;
    }

    boolean show(Player player, FearlandCosmetic cosmetic) {
        FearlandSettings settings = FearlandSettings.get();
        if (cosmetic.getSlot() != CosmeticSlot.EMOJI) return false;
        if (!settings.enabled(Category.EMOJIS)) {
            FearlandMessages.notice(player, "emoji-disabled");
            return false;
        }
        if (!Equipped.canUse(player, cosmetic)) {
            FearlandMessages.notice(player, "emoji-denied");
            return false;
        }
        CosmeticUser user = CosmeticUsers.getUser(player);
        if (user == null || user.isHidden() || player.isDead()) return false; // vanished players must not reveal themselves
        ConfigurationNode section = settings.section("emojis");
        long cooldown = section.node("cooldown-seconds").getLong(4) * 1000;
        if (!cooldowns.tryUse(player.getUniqueId(), cooldown)) {
            FearlandMessages.notice(player, "emoji-cooldown", Cooldowns.seconds(cooldowns.remainingMillis(player.getUniqueId())));
            return false;
        }
        GlyphSpec glyph;
        try {
            glyph = GlyphSpec.parse(cosmetic);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Emoji " + cosmetic.getId() + " is invalid", e);
            cooldowns.clear(player.getUniqueId());
            return false;
        }
        remove(player.getUniqueId());
        int duration = Math.max(POP_TICKS + 2, section.node("duration-ticks").getInt(50));
        double headOffset = section.node("head-offset").getDouble(0.55);
        double rise = section.node("rise").getDouble(0.35);
        Location at = player.getEyeLocation().add(0, headOffset, 0);
        float s = glyph.scale();
        Vector3f shift = new Vector3f(0, -0.5f * glyph.height() * s, 0); // the text anchor is its bottom: centre it
        TextDisplay display = FearlandEntities.spawn(at, TextDisplay.class, d -> {
            d.text(glyph.component());
            d.setBillboard(Display.Billboard.CENTER);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange((float) section.node("view-range").getDouble(0.5));
            d.setTeleportDuration(PERIOD);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(POP_TICKS);
            d.setTransformation(scaled(shift, 0.01f));
        });
        Active entry = new Active(display, duration, headOffset, rise);
        active.put(player.getUniqueId(), entry);
        // pop: next tick the client interpolates from the tiny scale to the full one
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (display.isValid()) display.setTransformation(scaled(shift, s));
        });
        return true;
    }

    private static Transformation scaled(Vector3f translation, float scale) {
        return new Transformation(translation, new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f());
    }

    private void tick() {
        for (UUID id : List.copyOf(active.keySet())) {
            Active entry = active.get(id);
            Player player = Bukkit.getPlayer(id);
            entry.age += PERIOD;
            if (player == null || player.isDead() || !entry.display.isValid() || entry.age >= entry.duration
                || entry.display.getWorld() != player.getWorld()) {
                remove(id);
                continue;
            }
            double progress = Math.min(1.0, entry.age / (double) entry.duration);
            Location to = player.getEyeLocation().add(0, entry.headOffset + entry.rise * progress, 0);
            entry.display.teleport(to);
        }
    }

    private void remove(UUID id) {
        Active entry = active.remove(id);
        if (entry != null) FearlandEntities.remove(entry.display);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        remove(event.getPlayer().getUniqueId());
        cooldowns.clear(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        remove(event.getEntity().getUniqueId());
    }

    private final class CommandHandler implements CommandExecutor, TabCompleter {
        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
            if (!(sender instanceof Player player)) return true;
            FearlandCosmetic cosmetic = args.length == 0 ? null : Equipped.resolve(args[0].toLowerCase(Locale.ROOT), CosmeticSlot.EMOJI, "emoji_");
            if (cosmetic == null) FearlandMessages.notice(player, "emoji-unknown");
            else show(player, cosmetic);
            return true;
        }

        @Override
        public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
            if (!(sender instanceof Player player) || args.length != 1) return List.of();
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return Equipped.ownedShort(player, CosmeticSlot.EMOJI, "emoji_").stream().filter(o -> o.startsWith(prefix)).toList();
        }
    }
}
