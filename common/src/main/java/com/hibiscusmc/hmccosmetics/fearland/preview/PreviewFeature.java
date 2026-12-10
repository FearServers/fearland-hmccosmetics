package com.hibiscusmc.hmccosmetics.fearland.preview;

import br.fearland.combatlog.api.CombatStatus;
import br.fearland.core.Services;
import br.fearland.practice.api.DuelStatus;
import com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.cosmetic.types.CosmeticBalloonType;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.combat.CombatEffects;
import com.hibiscusmc.hmccosmetics.fearland.effect.AuraFeature;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.effect.Orbit;
import com.hibiscusmc.hmccosmetics.fearland.effect.OrbitSpec;
import com.hibiscusmc.hmccosmetics.fearland.effect.TrailFeature;
import com.hibiscusmc.hmccosmetics.fearland.entity.CommandBinding;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewSession.Reason;
import me.lojosho.shaded.configurate.ConfigurationNode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * PRÉVIA (COS-16, CDR-24..27): a private demonstration of one cosmetic. Everything is packets sent to the owner only
 * ({@link PreviewPackets}): an NPC with the owner's real skin wearing the real cosmetic, a two-line hologram above it,
 * a large click zone, helpers, particles and sounds. Nothing exists in the world and nothing is persisted. One
 * {@link PreviewSession} per player ends through a single idempotent {@code close(reason)}. Nothing is equipped or bought.
 *
 * <p>Config ({@code fearland.yml > preview}): {@code duration-ticks} (160), {@code distance} (3.0, where the NPC
 * stands), {@code zone-radius} (4.0, how far from the start the owner may walk), {@code hologram.name/action/time},
 * {@code hologram.show-time}, {@code messages.<key>} (MiniMessage).
 */
public final class PreviewFeature implements FearlandFeature, Listener {

    private static final Map<String, String> MESSAGES = Map.of(
        "chat", "<#fcc850>✦ Cosméticos <#848c94>» <#cbd1d7>A demonstrar: <#fcc850><kind><name>",
        "unknown", "<#e22c27>Este cosmético não existe.",
        "space", "<#e22c27>Não há espaço à tua frente para a prévia.",
        "busy", "<#e22c27>Não podes ver uma prévia agora."
    );

    /** Commands that open the cosmetics (or preview again): the current preview ends first, in silence. */
    private static final Set<String> COMMANDS = Set.of("cosmeticos", "cosmetics", "cosmetic", "hmccosmetics", "previa");

    /** Ticks of one kill/death demonstration round. */
    static final int COMBAT_CYCLE = 60;

    private final Map<UUID, Preview> previews = new java.util.concurrent.ConcurrentHashMap<>(); // read by the packet thread too
    private Object guard; // PacketListener that stops clicks on other plugins' virtual NPCs during a preview
    private Plugin plugin;
    private BukkitTask task;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        owner.getServer().getPluginManager().registerEvents(this, owner);
        task = Bukkit.getScheduler().runTaskTimer(owner, this::tick, 1, 1);
        PreviewService.feature = this;
        if (PreviewPackets.available()) guard = PreviewGuard.register(previews);
        if (owner instanceof org.bukkit.plugin.java.JavaPlugin java) CommandBinding.bind(java, "previa", new CommandHandler());
    }

    @Override
    public void stop() {
        PreviewService.feature = null;
        if (task != null) task.cancel();
        task = null;
        HandlerList.unregisterAll(this);
        if (guard != null) PreviewGuard.unregister(guard);
        guard = null;
        closeAll(Reason.DISABLE);
    }

    @Override
    public void reload() {
        closeAll(Reason.RELOAD);
    }

    private void closeAll(Reason reason) {
        for (UUID id : List.copyOf(previews.keySet())) end(id, reason);
    }

    // ---- start / end

    boolean start(Player player, String cosmeticId, @Nullable Runnable onFinish) {
        Cosmetic cosmetic = Cosmetics.getCosmetic(cosmeticId);
        if (cosmetic == null) return notice(player, "unknown");
        end(player.getUniqueId(), Reason.REPLACED);
        if (!ChatPreview.physical(cosmetic.getSlot())) {
            player.sendMessage(message("chat", Placeholder.unparsed("kind", kindPrefix(cosmetic)), Placeholder.unparsed("name", name(cosmetic))));
            ChatPreview.send(player, cosmetic); // chat categories: the formatted sample, only to the player; no NPC, no session
            return true;
        }
        if (busy(player)) return notice(player, "busy");
        if (!PreviewPackets.available()) {
            plugin.getLogger().warning("Preview refused: the packetevents plugin is not enabled (no real entities are used as a fallback)");
            return notice(player, "busy");
        }
        ConfigurationNode section = FearlandSettings.get().section("preview");
        Location spot = spot(player, section.node("distance").getDouble(3.0));
        if (spot == null) return notice(player, "space");
        player.sendMessage(message("chat", Placeholder.unparsed("kind", kindPrefix(cosmetic)), Placeholder.unparsed("name", name(cosmetic))));
        Location here = player.getLocation();
        double radius = Math.max(2, section.node("zone-radius").getDouble(4.0));
        PreviewSession session = new PreviewSession(player.getUniqueId(), here.getWorld().getUID(), here.getX(), here.getY(), here.getZ(),
            radius, radius + 2, onFinish == null ? null : () -> reopen(player, onFinish), plugin.getLogger());
        Preview preview = new Preview(player, cosmetic, spot, session, Math.max(40, section.node("duration-ticks").getInt(160)));
        previews.put(player.getUniqueId(), preview);
        try {
            preview.begin();
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Preview of " + cosmeticId + " failed", e);
            end(player.getUniqueId(), Reason.FAILURE);
            return notice(player, "busy");
        }
        return true;
    }

    /** The one way a session ends. */
    void end(UUID owner, Reason reason) {
        Preview preview = previews.remove(owner);
        if (preview != null) preview.session.close(reason);
    }

    private static void reopen(Player player, Runnable onFinish) {
        if (player.isOnline()) onFinish.run();
    }

    /** In combat, in a duel queue or match, dead or spectating: no preview (the contracts come from FearLandAPI). */
    private static boolean busy(Player player) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) return true;
        try {
            UUID id = player.getUniqueId();
            return Services.find(CombatStatus.class).map(c -> c.isEnabled() && c.isInCombat(id)).orElse(false)
                || Services.find(DuelStatus.class).map(d -> d.isQueued(id) || d.isInMatch(id)).orElse(false);
        } catch (LinkageError e) {
            return false; // the contracts are not on this server: nothing to check
        }
    }

    private boolean notice(Player player, String key) {
        player.sendActionBar(message(key));
        return false;
    }

    private static Component message(String key, TagResolver... resolvers) {
        String raw = FearlandSettings.get().section("preview").node("messages", key).getString(MESSAGES.get(key));
        return MiniMessage.miniMessage().deserialize(raw, resolvers);
    }

    /** The category word and a space, or nothing when the name already starts with it («Balão Azul»). */
    private static String kindPrefix(Cosmetic cosmetic) {
        String kind = kind(cosmetic.getSlot());
        return name(cosmetic).toLowerCase(java.util.Locale.ROOT).startsWith(kind.toLowerCase(java.util.Locale.ROOT)) ? "" : kind + " ";
    }

    static @NotNull String kind(@NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        return category == null ? "Cosmético" : switch (category) {
            case ACESSORIOS -> "Acessório";
            case BALOES -> "Balão";
            case AURAS -> "Aura";
            case RASTROS -> "Rastro";
            case SALTOS -> "Efeito de salto";
            case CORES_CHAT -> "Cor do chat";
            case ENTRADA -> "Mensagem de entrada";
            case SAIDA -> "Mensagem de saída";
            case TAG_ULTRA -> "Cor da tag Ultra";
            case KILL -> "Efeito de kill";
            case MORTE -> "Efeito de morte";
        };
    }

    private static String name(Cosmetic cosmetic) {
        ItemStack item = cosmetic.getItem();
        ItemMeta meta = item == null ? null : item.getItemMeta();
        Component name = meta == null ? null : meta.hasDisplayName() ? meta.displayName() : meta.hasItemName() ? meta.itemName() : null;
        return name == null ? cosmetic.getId() : PlainTextComponentSerializer.plainText().serialize(name);
    }

    /** Ground in front of the player, {@code distance} blocks along the look direction: feet and head free. */
    private static @Nullable Location spot(Player player, double distance) {
        Location eye = player.getLocation();
        Vector forward = eye.getDirection().setY(0);
        if (forward.lengthSquared() < 1e-6) forward = new Vector(0, 0, 1);
        forward.normalize();
        World world = player.getWorld();
        double x = eye.getX() + forward.getX() * distance;
        double z = eye.getZ() + forward.getZ() * distance;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        int top = (int) Math.floor(eye.getY()) + 1;
        for (int y = top; y >= top - 4; y--) {
            Block feet = world.getBlockAt(bx, y, bz);
            if (!feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable()) continue;
            Block below = feet.getRelative(0, -1, 0);
            if (below.isPassable()) continue;
            double ground = below.getY();
            for (BoundingBox box : below.getCollisionShape().getBoundingBoxes()) ground = Math.max(ground, below.getY() + box.getMaxY());
            return new Location(world, x, ground, z, eye.getYaw() + 180f, 0);
        }
        return null;
    }

    // ---- ticking

    private void tick() {
        if (previews.isEmpty()) return;
        for (UUID id : List.copyOf(previews.keySet())) {
            Preview preview = previews.get(id);
            if (preview == null) continue;
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                end(id, Reason.QUIT);
                continue;
            }
            Location at = player.getLocation();
            if (!preview.session.inZone(at.getWorld().getUID(), at.getX(), at.getY(), at.getZ())) {
                end(id, at.getWorld() != preview.origin.getWorld() ? Reason.WORLD : Reason.LEFT_ZONE);
                continue;
            }
            if (preview.tick >= preview.duration) {
                end(id, Reason.TIMEOUT);
                continue;
            }
            if (preview.tick % 20 == 19 && busy(player)) { // a fight or a queue started meanwhile
                end(id, Reason.BUSY);
                continue;
            }
            try {
                preview.step();
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(Level.WARNING, "Preview of " + preview.cosmetic.getId() + " failed; ended", e);
                end(id, Reason.FAILURE);
            }
        }
    }

    // ---- events: the session ends

    @EventHandler
    public void onUnknownEntity(PlayerUseUnknownEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return; // INTERACT and INTERACT_AT: count one click, not two
        Player player = event.getPlayer();
        Preview preview = previews.get(player.getUniqueId());
        if (preview == null) return;
        Location at = player.getLocation();
        if (preview.session.accepts(player.getUniqueId(), event.getEntityId(), at.getWorld().getUID(), at.getX(), at.getY(), at.getZ())) {
            end(player.getUniqueId(), Reason.CLICK);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        end(event.getPlayer().getUniqueId(), Reason.QUIT);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        end(event.getPlayer().getUniqueId(), Reason.TELEPORT);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        end(event.getPlayer().getUniqueId(), Reason.WORLD);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        end(event.getEntity().getUniqueId(), Reason.DEATH);
    }

    /** {@code /cosmeticos} (and the rest) ends the current preview first; the command then runs as usual. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String label = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (COMMANDS.contains(colon < 0 ? label : label.substring(colon + 1))) end(event.getPlayer().getUniqueId(), Reason.COMMAND);
    }

    // ---- events: what a preview blocks (CDR-27); never the game mode, inventory contents, permissions or speed

    private boolean previewing(Object who) {
        return who instanceof Player player && previews.containsKey(player.getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (previewing(event.getDamager())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (previewing(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (previewing(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (previewing(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractBlock(PlayerInteractEvent event) {
        if (event.getClickedBlock() != null && previewing(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (previewing(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (previewing(event.getWhoClicked())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (previewing(event.getPlayer())) event.setCancelled(true);
    }

    // ---- one preview

    final class Preview {
        final Player viewer;
        final Cosmetic cosmetic;
        final Location origin;
        final PreviewSession session;
        final PreviewPackets packets;
        final int duration;
        final boolean showTime;
        final Component title, action;
        final String timeFormat;
        int npc, text, zone, victim = -1, carried = -1, anchor = -1;
        int tick;
        @Nullable PreviewOrbit orbit;
        boolean airborne;
        double walked;
        Location npcAt;

        Preview(Player viewer, Cosmetic cosmetic, Location origin, PreviewSession session, int duration) {
            this.viewer = viewer;
            this.cosmetic = cosmetic;
            this.origin = origin;
            this.npcAt = origin.clone();
            this.session = session;
            this.packets = new PreviewPackets(viewer);
            this.duration = duration;
            ConfigurationNode holo = FearlandSettings.get().section("preview").node("hologram");
            MiniMessage mm = MiniMessage.miniMessage();
            this.title = mm.deserialize(holo.node("name").getString("<#fcc850><bold><name>"), Placeholder.unparsed("name", name(cosmetic)));
            this.action = mm.deserialize(holo.node("action").getString("<#cbd1d7>Clique para finalizar"));
            this.showTime = holo.node("show-time").getBoolean(false);
            this.timeFormat = holo.node("time").getString("<#848c94><seconds>s");
        }

        private Component hologramText() {
            Component lines = title.append(Component.newline()).append(action);
            if (!showTime) return lines;
            int seconds = Math.max(0, (duration - tick + 19) / 20);
            return lines.append(Component.newline()).append(MiniMessage.miniMessage().deserialize(timeFormat, Placeholder.unparsed("seconds", String.valueOf(seconds))));
        }

        void begin() {
            session.onClose(packets::destroyAll); // runs last: every other cleanup may still address its entities
            npc = packets.mannequin(origin, PreviewPackets.skinOf(viewer));
            session.clickable(npc);
            text = packets.hologram(origin, hologramText(), 0.45f);
            zone = packets.interaction(origin, 1.4f, 2.9f);
            session.clickable(zone);
            CosmeticSlot slot = cosmetic.getSlot();
            FearlandCosmetic fc = cosmetic instanceof FearlandCosmetic f ? f : null;
            switch (slot.getName()) {
                case "HELMET" -> packets.equip(npc, EquipmentSlot.HEAD, cosmetic.getItem());
                case "OFFHAND" -> packets.equip(npc, EquipmentSlot.OFF_HAND, cosmetic.getItem());
                case "BACKPACK" -> carried = packets.stand(origin, false, cosmetic.getItem()); // like HMCC's: an invisible stand riding the wearer
                case "BALLOON" -> balloon();
                case "AURA" -> {
                    OrbitSpec spec = fc == null ? null : AuraFeature.orbitOf(fc);
                    if (spec != null) orbit = PreviewOrbit.spawn(packets, spec, npcAt);
                }
                case "KILL_EFFECT" -> {
                    packets.equip(npc, EquipmentSlot.HAND, new ItemStack(org.bukkit.Material.IRON_SWORD));
                    face(npc, victimSpot(), npcAt);
                }
                default -> {
                }
            }
            riders();
        }

        /** The hologram (and a backpack) ride the NPC, so they follow every jump and walk. */
        private void riders() {
            if (carried >= 0 && cosmetic.getSlot().getName().equals("BACKPACK")) packets.passengers(npc, text, carried);
            else packets.passengers(npc, text);
        }

        void step() {
            tick++;
            if (showTime && tick % 20 == 0) packets.setText(text, hologramText());
            CosmeticSlot slot = cosmetic.getSlot();
            FearlandCosmetic fc = cosmetic instanceof FearlandCosmetic f ? f : null;
            if (fc != null && (slot == CosmeticSlot.KILL_EFFECT || slot == CosmeticSlot.DEATH_EFFECT)) {
                combat(fc, slot == CosmeticSlot.KILL_EFFECT);
                return;
            }
            switch (slot.getName()) {
                case "HELMET", "BACKPACK", "OFFHAND" -> turn(3f); // show it from every side
                case "BALLOON" -> {
                    turn(1.5f);
                    bob();
                }
                case "AURA" -> {
                    if (fc != null && tick % AuraFeature.PERIOD_TICKS == 0) AuraFeature.playRound(fc, npcAt, tick / AuraFeature.PERIOD_TICKS, viewer);
                    if (orbit != null && tick % Orbit.UPDATE_TICKS == 0) orbit.update(npcAt);
                }
                case "TRAIL" -> trail(fc);
                case "JUMP" -> jump(fc);
                default -> {
                }
            }
        }

        /** A computed arc of teleports every 30 ticks (a packet entity has no physics): 20 ticks in the air, 1.1 blocks high. */
        private void jump(@Nullable FearlandCosmetic fc) {
            if (fc == null) return;
            boolean land = TrailFeature.landTrigger(fc);
            int phase = tick % 30;
            if (phase == 10) {
                airborne = true;
                if (!land) EffectCatalog.sequence(fc).playAt(plugin, npcAt, List.of(viewer));
            }
            if (airborne) {
                double t = (phase + 30 - 10) % 30 / 20.0;
                Location at = origin.clone().add(0, t >= 1 ? 0 : 4 * 1.1 * t * (1 - t), 0);
                npcAt = at;
                packets.teleport(npc, at);
                if (t >= 1) {
                    airborne = false;
                    if (land) EffectCatalog.sequence(fc).playAt(plugin, origin, List.of(viewer));
                }
            }
        }

        /**
         * A true demonstration of a kill/death effect, repeated every {@value #COMBAT_CYCLE} ticks. Kill: the NPC
         * swings and a second mannequin (default skin) is hurt and falls. Death: the NPC itself is hurt and falls, then
         * a new one stands up (the hologram rides it again). Particles and sounds only to the owner; nobody is damaged.
         */
        private void combat(FearlandCosmetic fc, boolean kill) {
            int phase = tick % COMBAT_CYCLE;
            int target = kill ? victim : npc;
            switch (phase) {
                case 1 -> {
                    if (kill && victim < 0) {
                        victim = packets.mannequin(victimSpot(), null);
                        face(victim, origin, victimSpot());
                    }
                }
                case 12 -> {
                    if (kill) packets.swing(npc);
                }
                case 14 -> {
                    if (target >= 0) packets.hurt(target);
                }
                case 18 -> {
                    if (target < 0) return;
                    packets.die(target);
                    CombatEffects.play(plugin, kill ? CombatEffects.Kind.KILL : CombatEffects.Kind.DEATH, fc,
                        kill ? victimSpot() : npcAt, List.of(viewer));
                }
                case 40 -> {
                    if (kill) {
                        if (victim >= 0) {
                            viewer.spawnParticle(Particle.POOF, victimSpot().add(0, 0.6, 0), 8, 0.25, 0.3, 0.25, 0.02);
                            packets.destroy(victim);
                            victim = -1;
                        }
                    } else {
                        viewer.spawnParticle(Particle.POOF, npcAt.clone().add(0, 0.6, 0), 8, 0.25, 0.3, 0.25, 0.02);
                        int old = npc;
                        npc = packets.mannequin(origin, PreviewPackets.skinOf(viewer));
                        session.clickable(npc);
                        riders();
                        packets.destroy(old);
                    }
                }
                default -> {
                }
            }
        }

        /** Where the kill demonstration's victim stands: beside the NPC, both seen from the side by the viewer. */
        private Location victimSpot() {
            return side(1.6);
        }

        private Location side(double blocks) {
            double yaw = Math.toRadians(origin.getYaw());
            // right-hand side of the mannequin (which faces the player)
            return origin.clone().add(-Math.cos(yaw) * blocks, 0, -Math.sin(yaw) * blocks);
        }

        private void face(int entity, Location target, Location from) {
            float yaw = (float) Math.toDegrees(Math.atan2(-(target.getX() - from.getX()), target.getZ() - from.getZ()));
            packets.rotate(entity, yaw);
        }

        private void turn(float degrees) {
            if (tick % 2 != 0) return; // half the packets: 6 degrees every second tick
            float yaw = origin.getYaw() + degrees * tick;
            packets.rotate(npc, yaw);
            if (carried >= 0 && cosmetic.getSlot().getName().equals("BACKPACK")) packets.rotate(carried, yaw);
        }

        private void trail(@Nullable FearlandCosmetic fc) {
            // a short walk sideways and back (2 blocks each way in 40 ticks)
            int phase = tick % 80;
            double offset = phase < 40 ? phase / 20.0 : (80 - phase) / 20.0;
            Location to = side(offset - 1.0);
            to.setYaw(origin.getYaw() + (phase < 40 ? -90f : 90f));
            Location from = npcAt;
            packets.teleport(npc, to);
            packets.rotate(npc, to.getYaw());
            walked += from.distance(to);
            npcAt = to;
            if (fc != null && walked >= Math.max(0.1, fc.node("min-distance").getDouble(0.5))) {
                walked = 0;
                EffectCatalog.sequence(fc).playAt(plugin, to, List.of(viewer));
            }
        }

        private Vector balloonOffset() {
            CosmeticBalloonType type = cosmetic instanceof CosmeticBalloonType b ? b : null;
            return type != null && type.getBalloonOffset() != null ? type.getBalloonOffset() : new Vector(0.5, 2.2, 0.5);
        }

        private void balloon() {
            CosmeticBalloonType type = cosmetic instanceof CosmeticBalloonType b ? b : null;
            Location at = origin.clone().add(balloonOffset());
            carried = packets.stand(at, true, cosmetic.getItem());
            if (type == null || type.isShowLead()) {
                // the lead needs a leashable mob: an invisible chicken at the balloon
                anchor = packets.anchor(at.clone().add(0, 0.6, 0));
                packets.leash(anchor, npc);
            }
        }

        private void bob() {
            if (carried < 0) return;
            Location at = origin.clone().add(balloonOffset()).add(0, Math.sin(tick * 0.12) * 0.12, 0);
            packets.teleport(carried, at);
            if (anchor >= 0) packets.teleport(anchor, at.clone().add(0, 0.6, 0));
        }
    }

    /** {@code /previa <id>}: the same preview as the dialog's PRÉVIA button (without reopening the dialog). */
    private final class CommandHandler implements org.bukkit.command.CommandExecutor, org.bukkit.command.TabCompleter {
        @Override
        public boolean onCommand(@NotNull org.bukkit.command.CommandSender sender, @NotNull org.bukkit.command.Command command,
                                 @NotNull String label, @NotNull String[] args) {
            if (!(sender instanceof Player player)) return true;
            if (args.length == 0) {
                end(player.getUniqueId(), Reason.COMMAND);
                return true;
            }
            start(player, args[0], null);
            return true;
        }

        @Override
        public List<String> onTabComplete(@NotNull org.bukkit.command.CommandSender sender, @NotNull org.bukkit.command.Command command,
                                          @NotNull String alias, @NotNull String[] args) {
            if (args.length != 1) return List.of();
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return Cosmetics.values().stream().map(Cosmetic::getId).filter(id -> id.startsWith(prefix)).sorted().limit(50).toList();
        }
    }
}
