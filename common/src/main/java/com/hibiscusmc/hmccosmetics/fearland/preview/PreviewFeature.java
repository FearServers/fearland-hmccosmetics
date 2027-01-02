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
import com.hibiscusmc.hmccosmetics.fearland.effect.AuraRig;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectMaterials;
import com.hibiscusmc.hmccosmetics.fearland.victory.VictoryEffects;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectDisplays;
import com.hibiscusmc.hmccosmetics.fearland.effect.TrailFeature;
import com.hibiscusmc.hmccosmetics.fearland.effect.TrailThrottle;
import com.hibiscusmc.hmccosmetics.fearland.entity.CommandBinding;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import com.hibiscusmc.hmccosmetics.fearland.model.Category;
import com.hibiscusmc.hmccosmetics.fearland.preview.PreviewSession.Reason;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.entity.data.BukkitEntityData;
import me.lojosho.hibiscuscommons.hooks.Hooks;
import me.lojosho.shaded.configurate.ConfigurationNode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.hibiscusmc.hmccosmetics.user.CosmeticUser;
import com.hibiscusmc.hmccosmetics.user.CosmeticUsers;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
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
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * PRÉVIA: a private demonstration of one cosmetic. A character with the owner's real skin stands in front of them,
 * with nothing written above it: packets to the owner only ({@link PreviewPackets}), plus the real aura and effect
 * engines restricted to the owner. It loops until the owner sneaks, clicks the character or runs {@code /cosmeticos}
 * (each reopens the dialog where it was). One {@link PreviewSession} per player ends through a single idempotent
 * {@code close(reason)}. Nothing is equipped, bought or persisted.
 *
 * <p>Config ({@code fearland.yml > preview}): {@code distance} (3.0, where the character stands), {@code view-radius}
 * (8, how far from it the owner may walk), {@code max-seconds} (180, safety end for an idle player; 0 = none),
 * {@code messages.<key>} (MiniMessage).
 */
public final class PreviewFeature implements FearlandFeature, Listener {

    private static final Map<String, String> MESSAGES = Map.ofEntries(
        Map.entry("chat", "<#fcc850>✦ Cosméticos <#848c94>» <#cbd1d7>Prévia: <#fcc850><kind><name>"),
        Map.entry("exit", "<#848c94>Agache (Shift) para voltar aos cosméticos"),
        Map.entry("left", "<#848c94>A prévia terminou porque você se afastou."),
        Map.entry("unknown", "<#e22c27>Este cosmético não existe."),
        Map.entry("space", "<#e22c27>Não há espaço livre à sua volta para a prévia."),
        Map.entry("dead", "<#e22c27>Você não pode ver uma prévia morto ou como espectador."),
        Map.entry("combat", "<#e22c27>Você não pode ver uma prévia em combate."),
        Map.entry("duel", "<#e22c27>Você não pode ver uma prévia na fila ou em um duelo."),
        Map.entry("unavailable", "<#e22c27>A prévia está indisponível neste servidor.")
    );

    /** Commands that open the cosmetics (or preview again): the current preview ends first. */
    private static final Set<String> COMMANDS = Set.of("cosmeticos", "cosmetics", "cosmetic", "hmccosmetics", "previa");

    /** Ticks of one kill/death demonstration round. */
    static final int COMBAT_CYCLE = 70;
    /** How long a refusal stays protected from other action bars. */
    private static final long NOTICE_MILLIS = 3_000;

    private final Map<UUID, Preview> previews = new java.util.concurrent.ConcurrentHashMap<>(); // read by the packet thread too
    private final Map<UUID, Long> notices = new HashMap<>();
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
        notices.clear();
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
        if (cosmetic == null) return refuse(player, cosmeticId, "unknown");
        end(player.getUniqueId(), Reason.REPLACED);
        if (!ChatPreview.physical(cosmetic.getSlot())) {
            player.sendMessage(message("chat", Placeholder.unparsed("kind", kindPrefix(cosmetic)), Placeholder.unparsed("name", name(cosmetic))));
            ChatPreview.send(player, cosmetic); // chat categories: the formatted sample, only to the player; no NPC, no session
            return true;
        }
        String busy = busy(player);
        if (busy != null) return refuse(player, cosmeticId, busy);
        if (!PreviewPackets.available()) return refuse(player, cosmeticId, "unavailable");
        ConfigurationNode section = FearlandSettings.get().section("preview");
        Location spot = spot(player, Math.max(2, section.node("distance").getDouble(3.0)));
        if (spot == null) return refuse(player, cosmeticId, "space");
        player.sendMessage(message("chat", Placeholder.unparsed("kind", kindPrefix(cosmetic)), Placeholder.unparsed("name", name(cosmetic))));
        double radius = Math.max(5, section.node("view-radius").getDouble(8.0));
        PreviewSession session = new PreviewSession(player.getUniqueId(), spot.getWorld().getUID(), spot.getX(), spot.getY(), spot.getZ(),
            radius, radius, onFinish == null ? null : () -> reopen(player, onFinish), plugin.getLogger());
        Preview preview = new Preview(player, cosmetic, spot, session, Math.max(0, section.node("max-seconds").getInt(180)) * 20);
        previews.put(player.getUniqueId(), preview);
        notices.remove(player.getUniqueId());
        try {
            preview.begin();
            UUID id = player.getUniqueId();
            PreviewConceal.add(id);
            session.onClose(() -> PreviewConceal.remove(id));
            hideLeash(player);
            if (cosmetic.getSlot() == CosmeticSlot.TRAIL) { // never the worn trail and the previewed one together
                TrailFeature.suppress(id);
                session.onClose(() -> TrailFeature.release(id));
            }
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Preview of " + cosmeticId + " failed", e);
            end(player.getUniqueId(), Reason.FAILURE);
            return refuse(player, cosmeticId, "unavailable");
        }
        return true;
    }

    /** The rope of the worn balloon crosses the view in first person; the balloon's next update brings it back. */
    private static void hideLeash(Player player) {
        CosmeticUser user = CosmeticUsers.getUser(player.getUniqueId());
        if (user != null && user.getBalloonManager() != null) {
            user.getBalloonManager().sendRemoveLeashPacket(List.of(player));
        }
    }

    /** The one way a session ends. */
    void end(UUID owner, Reason reason) {
        Preview preview = previews.remove(owner);
        if (preview == null) return;
        Player viewer = preview.viewer;
        if (viewer.isOnline()) viewer.sendActionBar(Component.empty()); // drop the instruction
        preview.session.close(reason);
        if (viewer.isOnline() && reason == Reason.LEFT_ZONE) hold(viewer, message("left"));
    }

    private static void reopen(Player player, Runnable onFinish) {
        if (player.isOnline()) onFinish.run();
    }

    /** Why this player may not preview now, or null (the combat and duel contracts come from FearLandAPI). */
    private static @Nullable String busy(Player player) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) return "dead";
        try {
            UUID id = player.getUniqueId();
            if (Services.find(CombatStatus.class).map(c -> c.isEnabled() && c.isInCombat(id)).orElse(false)) return "combat";
            if (Services.find(DuelStatus.class).map(d -> d.isQueued(id) || d.isInMatch(id)).orElse(false)) return "duel";
        } catch (LinkageError e) {
            return null; // the contracts are not on this server: nothing to check
        }
        return null;
    }

    /** Tells why, in the chat (it survives the dialog) and in the action bar; logged so a report can be traced. */
    private boolean refuse(Player player, String cosmeticId, String key) {
        plugin.getLogger().info("Preview of " + cosmeticId + " refused for " + player.getName() + ": " + key);
        player.sendMessage(message(key));
        hold(player, message(key));
        return false;
    }

    private void hold(Player player, Component text) {
        notices.put(player.getUniqueId(), System.currentTimeMillis() + NOTICE_MILLIS);
        player.sendActionBar(text);
    }

    boolean holdsActionBar(UUID player) {
        return previews.containsKey(player) || notices.getOrDefault(player, 0L) > System.currentTimeMillis();
    }

    private static Component message(String key, TagResolver... resolvers) {
        String raw = FearlandSettings.get().section("preview").node("messages", key).getString(MESSAGES.get(key));
        return MiniMessage.miniMessage().deserialize(raw, resolvers);
    }

    /** The category word and a space, or nothing when the name already starts with it («Balão Azul»). */
    private static String kindPrefix(Cosmetic cosmetic) {
        String kind = kind(cosmetic.getSlot());
        return name(cosmetic).toLowerCase(Locale.ROOT).startsWith(kind.toLowerCase(Locale.ROOT)) ? "" : kind + " ";
    }

    static @NotNull String kind(@NotNull CosmeticSlot slot) {
        Category category = Category.of(slot);
        return category == null ? "Cosmético" : switch (category) {
            case CHAPEU -> "Chapéu";
            case MOCHILA -> "Mochila";
            case MAO -> "Acessório de mão";
            case BALOES -> "Balão";
            case PLANADORES -> "Planador";
            case AURAS -> "Aura";
            case RASTROS -> "Rastro";
            case SALTOS -> "Efeito de salto";
            case ENTRADA -> "Mensagem de entrada";
            case SAIDA -> "Mensagem de saída";
            case KILL -> "Efeito de kill";
            case MORTE -> "Efeito de morte";
            case VITORIA -> "Efeito de vitória";
        };
    }

    private static String name(Cosmetic cosmetic) {
        ItemStack item = cosmetic.getItem();
        ItemMeta meta = item == null ? null : item.getItemMeta();
        Component name = meta == null ? null : meta.hasDisplayName() ? meta.displayName() : meta.hasItemName() ? meta.itemName() : null;
        return name == null ? cosmetic.getId() : PlainTextComponentSerializer.plainText().serialize(name);
    }

    /**
     * Where the character stands: on the ground in a free place the player can see, preferably straight ahead; else in
     * the air at the player's height (flying, ledges). Null only when the player is walled in.
     */
    private static @Nullable Location spot(Player player, double distance) {
        Location feet = player.getLocation();
        List<double[]> offsets = PreviewMotion.spots(feet.getYaw(), distance);
        if (!player.isFlying()) {
            for (double[] offset : offsets) {
                Location at = ground(feet, offset);
                if (at != null && visible(player, at)) return facing(at, offset);
            }
        }
        for (double[] offset : offsets) {
            Location at = feet.clone().add(offset[0], 0, offset[1]);
            if (free(at.getBlock()) && visible(player, at)) return facing(at, offset);
        }
        return null;
    }

    /** Turns {@code at} back towards the player it is offset from. */
    private static Location facing(Location at, double[] offset) {
        at.setYaw((float) Math.toDegrees(Math.atan2(offset[0], -offset[1])));
        at.setPitch(0);
        return at;
    }

    private static boolean free(Block feet) {
        return feet.isPassable() && feet.getRelative(0, 1, 0).isPassable();
    }

    private static @Nullable Location ground(Location feet, double[] offset) {
        World world = feet.getWorld();
        double x = feet.getX() + offset[0], z = feet.getZ() + offset[1];
        int top = (int) Math.floor(feet.getY()) + 1;
        for (int y = top; y >= top - 4; y--) {
            Block block = world.getBlockAt((int) Math.floor(x), y, (int) Math.floor(z));
            Block below = block.getRelative(0, -1, 0);
            if (!free(block) || below.isPassable()) continue;
            double ground = below.getY();
            for (BoundingBox box : below.getCollisionShape().getBoundingBoxes()) ground = Math.max(ground, below.getY() + box.getMaxY());
            return new Location(world, x, ground, z);
        }
        return null;
    }

    /** No wall between the player's eyes and the character's chest. */
    private static boolean visible(Player player, Location at) {
        Location eye = player.getEyeLocation();
        Vector to = at.toVector().add(new Vector(0, 1.2, 0)).subtract(eye.toVector());
        double length = to.length();
        return length < 0.01 || eye.getWorld().rayTraceBlocks(eye, to.multiply(1 / length), length, FluidCollisionMode.NEVER, true) == null;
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
            if (preview.duration > 0 && preview.tick >= preview.duration) {
                end(id, Reason.TIMEOUT);
                continue;
            }
            if (preview.tick % 20 == 19 && busy(player) != null) { // a fight or a queue started meanwhile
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

    /** Shift goes back to the cosmetics, where the dialog was. */
    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) end(event.getPlayer().getUniqueId(), Reason.EXIT);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        end(event.getPlayer().getUniqueId(), Reason.QUIT);
        notices.remove(event.getPlayer().getUniqueId());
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

    /**
     * {@code /cosmeticos} leaves the preview: the dialog comes back where it was (the command is then not run). The
     * other commands of the cosmetics end it in silence and run as usual.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String[] parts = event.getMessage().substring(1).trim().split(" ", 2);
        String label = parts[0].toLowerCase(Locale.ROOT);
        label = label.substring(label.indexOf(':') + 1);
        Preview preview = previews.get(event.getPlayer().getUniqueId());
        if (preview == null || !COMMANDS.contains(label)) return;
        if (label.equals("cosmeticos") && parts.length == 1 && preview.session.reopens()) {
            event.setCancelled(true);
            end(event.getPlayer().getUniqueId(), Reason.EXIT);
        } else {
            end(event.getPlayer().getUniqueId(), Reason.COMMAND);
        }
    }

    // ---- events: what a preview blocks (CDR-27); never the game mode, inventory contents, permissions or speed

    private boolean previewing(Object who) {
        return who instanceof Player player && previews.containsKey(player.getUniqueId());
    }

    /** Damage from anything (also mobs, which may not tag combat) ends the preview so the owner can react. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) end(player.getUniqueId(), PreviewSession.Reason.BUSY);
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
        final int duration;
        int tick;
        private final PreviewPackets packets;
        private final @Nullable FearlandCosmetic fearland;
        private final Deque<EffectDisplays.Budget> playbacks = new ArrayDeque<>();
        private final TrailThrottle throttle = new TrailThrottle();
        private final Component exit = message("exit");
        private @Nullable AuraRig aura;
        private int npc, zone, dummy = -1, carried = -1, anchor = -1;
        private Location npcAt;
        private Vector balloonAt;
        /** A ModelEngine balloon's base: ME needs a real entity, shown to the owner only. */
        private @Nullable ArmorStand modelStand;

        Preview(Player viewer, Cosmetic cosmetic, Location origin, PreviewSession session, int duration) {
            this.viewer = viewer;
            this.cosmetic = cosmetic;
            this.fearland = cosmetic instanceof FearlandCosmetic f ? f : null;
            this.origin = origin;
            this.npcAt = origin.clone();
            this.session = session;
            this.packets = new PreviewPackets(viewer);
            this.duration = duration;
        }

        void begin() {
            session.onClose(packets::destroyAll); // runs last: every other cleanup may still address its entities
            session.onClose(() -> playbacks.forEach(EffectDisplays.Budget::discard));
            session.onClose(() -> {
                if (aura != null) aura.close();
            });
            zone = packets.interaction(origin, 1.4f, 2.4f);
            session.clickable(zone);
            character();
            switch (cosmetic.getSlot().getName()) {
                case "BALLOON" -> balloon();
                case "AURA" -> aura();
                default -> {
                }
            }
            viewer.sendActionBar(exit);
        }

        /** The character at {@link #origin}, wearing the cosmetic when it is something to wear. */
        private void character() {
            npcAt = origin.clone();
            npc = packets.mannequin(origin, PreviewPackets.skinOf(viewer));
            session.clickable(npc);
            switch (cosmetic.getSlot().getName()) {
                case "HELMET" -> packets.equip(npc, EquipmentSlot.HEAD, cosmetic.getItem());
                case "OFFHAND" -> packets.equip(npc, EquipmentSlot.OFF_HAND, cosmetic.getItem());
                case "BACKPACK", "GLIDER" -> { // like HMCC's: an invisible stand riding the wearer (the glider over the head)
                    carried = packets.stand(origin, false, cosmetic.getItem());
                    packets.passengers(npc, carried);
                }
                case "KILL_EFFECT" -> packets.equip(npc, EquipmentSlot.HAND, new ItemStack(Material.IRON_SWORD));
                case "VICTORY_EFFECT" -> {
                    String hand = fearland == null ? null : fearland.node("winner", "hand").getString();
                    ItemStack held = hand == null ? null : EffectMaterials.item(hand);
                    if (held != null) packets.equip(npc, EquipmentSlot.HAND, held);
                }
                default -> {
                }
            }
            packets.rotate(npc, origin.getYaw());
        }

        void step() {
            tick++;
            if (tick % 30 == 0) viewer.sendActionBar(exit);
            CosmeticSlot slot = cosmetic.getSlot();
            if (slot == CosmeticSlot.KILL_EFFECT || slot == CosmeticSlot.DEATH_EFFECT) {
                combat(slot == CosmeticSlot.KILL_EFFECT);
                return;
            }
            switch (slot.getName()) {
                case "HELMET", "OFFHAND" -> turn(origin.getYaw() + PreviewMotion.TURN_SPEED * tick);
                case "BACKPACK", "GLIDER" -> turn(origin.getYaw() + PreviewMotion.frontBackYaw(tick));
                case "BALLOON" -> stroll();
                case "AURA" -> aura();
                case "TRAIL" -> trail();
                case "JUMP" -> jump();
                case "VICTORY_EFFECT" -> {
                    if (tick % (VictoryEffects.TICKS + 20) == 1) effect(npcAt);
                }
                default -> {
                }
            }
        }

        /** The same rig the wearer's aura uses, around the character, seen by the owner only. */
        private void aura() {
            if (fearland == null || tick % AuraRig.UPDATE_TICKS != 0) return;
            if (aura != null && !aura.healthy(npcAt)) {
                aura.close();
                aura = null;
            }
            if (aura == null) aura = AuraRig.preview(plugin, fearland, npcAt, viewer);
            aura.tick(npcAt);
        }

        /** A budget this session discards when it ends. */
        private EffectDisplays.Budget playback() {
            EffectDisplays.Budget budget = EffectDisplays.Budget.sequence();
            playbacks.add(budget);
            if (playbacks.size() > 64) playbacks.remove(); // long expired
            return budget;
        }

        /** A trail emission exactly like a worn one, for the owner only. */
        private void trailStep(Location at) {
            if (fearland == null) return;
            EffectCatalog.sequence(fearland).previewBehind(plugin, at, viewer, playback(), session::active);
        }

        /** The cosmetic's own effect sequence at {@code at}, for the owner only; nothing of it outlives the session. */
        private void effect(Location at) {
            if (fearland == null) return;
            Location fixed = at.clone();
            EffectDisplays.Budget budget = playback();
            EffectCatalog.sequence(fearland).run(plugin, spec -> {
                if (session.active()) spec.play(plugin, fixed, null, List.of(viewer), budget);
            });
        }

        /** Moves the character and what answers its click. */
        private void move(Location to) {
            npcAt = to;
            packets.teleport(npc, to);
            packets.teleport(zone, to);
            packets.rotate(npc, to.getYaw());
        }

        private void turn(float yaw) {
            if (tick % 2 != 0) return; // half the packets
            packets.rotate(npc, yaw);
            if (carried >= 0) packets.rotate(carried, yaw);
        }

        private Location onCircle(double distance, double radius) {
            PreviewMotion.Step step = PreviewMotion.circle(distance, radius, origin.getYaw());
            // the circle lies behind the character's place, so the walk never comes closer to the viewer than it
            Vector toViewer = origin.getDirection().setY(0).normalize().multiply(radius);
            Location to = origin.clone().add(step.dx(), 0, step.dz()).subtract(toViewer);
            to.setYaw(step.yaw());
            return to;
        }

        /** Walks in a circle at a player's pace, leaving the trail behind exactly as {@code min-distance} asks. */
        private void trail() {
            Location from = npcAt;
            move(onCircle(tick * 0.18, 1.6));
            if (fearland != null && throttle.step(npcAt.getWorld(), npcAt.getX(), npcAt.getY(), npcAt.getZ(),
                Math.max(0.1, fearland.node("min-distance").getDouble(0.5)))) {
                trailStep(TrailFeature.behind(from, npcAt));
            }
        }

        private void jump() {
            if (fearland == null) return;
            boolean land = TrailFeature.landTrigger(fearland);
            int phase = tick % PreviewMotion.JUMP_CYCLE;
            if (phase > PreviewMotion.JUMP_TAKEOFF && phase <= PreviewMotion.JUMP_LANDING) {
                move(origin.clone().add(0, PreviewMotion.jumpHeight(tick), 0));
            }
            if (phase == (land ? PreviewMotion.JUMP_LANDING : PreviewMotion.JUMP_TAKEOFF)) effect(origin);
        }

        /**
         * A simulated fight, repeated every {@value #COMBAT_CYCLE} ticks: the attacker closes in, hits twice and the
         * third blow eliminates. Kill: the character attacks a stranger (default skin). Death: the stranger attacks the
         * character, who falls and stands up again. Sounds and effects only for the owner; nobody is damaged.
         */
        private void combat(boolean kill) {
            int phase = tick % COMBAT_CYCLE;
            if (phase == 1 && dummy < 0) {
                Location beside = victimSpot();
                dummy = packets.mannequin(beside, null);
                if (!kill) packets.equip(dummy, EquipmentSlot.HAND, new ItemStack(Material.IRON_SWORD));
                packets.rotate(dummy, yaw(beside, origin));
                if (kill) packets.rotate(npc, yaw(origin, beside));
            }
            if (dummy < 0) return;
            int attacker = kill ? npc : dummy, target = kill ? dummy : npc;
            Location home = kill ? origin : victimSpot(), struck = kill ? victimSpot() : origin;
            // closes in over ticks 6..14 and steps back over 52..60
            if ((phase >= 6 && phase <= 14) || (phase >= 52 && phase <= 60)) {
                double reach = phase <= 14 ? (phase - 6) / 8.0 : (60 - phase) / 8.0;
                Location to = home.clone().add(struck.toVector().subtract(home.toVector()).multiply(0.4 * reach));
                to.setYaw(yaw(home, struck));
                if (kill) {
                    move(to);
                } else {
                    packets.teleport(attacker, to);
                    packets.rotate(attacker, to.getYaw());
                }
            }
            switch (phase) {
                case 18, 28 -> {
                    packets.swing(attacker);
                    packets.hurt(target);
                    sound(struck, Sound.ENTITY_PLAYER_HURT);
                }
                case 38 -> {
                    packets.swing(attacker);
                    packets.hurt(target);
                    packets.die(target);
                    sound(struck, Sound.ENTITY_PLAYER_DEATH);
                    effect(struck);
                }
                case 60 -> {
                    viewer.spawnParticle(Particle.POOF, struck.clone().add(0, 0.6, 0), 8, 0.25, 0.3, 0.25, 0.02);
                    if (kill) {
                        packets.destroy(dummy);
                        dummy = -1;
                    } else {
                        int old = npc;
                        character();
                        packets.destroy(old);
                    }
                }
                default -> {
                }
            }
        }

        private void sound(Location at, Sound sound) {
            viewer.playSound(at, sound, 0.6f, 1f);
        }

        /** The other fighter's place, beside the character so the owner sees both from the side. */
        private Location victimSpot() {
            double yaw = Math.toRadians(origin.getYaw());
            Location at = origin.clone().add(-Math.cos(yaw) * 1.8, 0, -Math.sin(yaw) * 1.8);
            at.setYaw(yaw(at, origin));
            return at;
        }

        private static float yaw(Location from, Location to) {
            return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
        }

        private Vector balloonOffset() {
            CosmeticBalloonType type = cosmetic instanceof CosmeticBalloonType b ? b : null;
            return type != null && type.getBalloonOffset() != null ? type.getBalloonOffset() : new Vector(0.5, 2.2, 0.5);
        }

        private void balloon() {
            CosmeticBalloonType type = cosmetic instanceof CosmeticBalloonType b ? b : null;
            balloonAt = origin.toVector().add(balloonOffset());
            Location at = balloonAt.toLocation(origin.getWorld());
            if (!modelBalloon(type, at)) carried = packets.stand(at, true, cosmetic.getItem());
            if (type == null || type.isShowLead()) {
                // the lead needs a leashable mob: an invisible chicken at the balloon
                anchor = packets.anchor(at.clone().add(0, 0.6, 0));
                packets.leash(anchor, npc);
            }
        }

        /** The animated model the real balloon wears (same blueprint), when it has one and ModelEngine is here. */
        private boolean modelBalloon(@Nullable CosmeticBalloonType type, Location at) {
            if (type == null || type.getModelName() == null || !Hooks.isActiveHook("ModelEngine")) return false;
            var blueprint = ModelEngineAPI.getBlueprint(type.getModelName());
            if (blueprint == null) return false;
            ArmorStand stand = FearlandEntities.spawn(at, ArmorStand.class, entity -> {
                entity.setInvisible(true);
                entity.setSmall(true);
                entity.setMarker(true);
                entity.setVisibleByDefault(false);
            });
            modelStand = stand;
            session.onClose(() -> {
                var modeled = ModelEngineAPI.getModeledEntity(stand);
                if (modeled != null) modeled.destroy();
                stand.remove();
            });
            viewer.showEntity(plugin, stand);
            var modeled = ModelEngineAPI.getOrCreateModeledEntity(stand);
            var model = ModelEngineAPI.createActiveModel(blueprint);
            model.setCanHurt(false);
            modeled.addModel(model, false);
            ((BukkitEntityData) modeled.getBase().getData()).getTracked().setPlayerPredicate(viewer::equals);
            return true;
        }

        /** The balloon's owner strolls and stops; the balloon trails behind on its rope and bobs. */
        private void stroll() {
            if (PreviewMotion.walking(tick)) {
                move(onCircle(PreviewMotion.walkedTicks(tick) * 0.07, 1.2));
            } else if (tick % PreviewMotion.STROLL_CYCLE == PreviewMotion.STROLL_WALK) {
                Location rest = npcAt.clone();
                rest.setYaw(origin.getYaw());
                move(rest);
            }
            if (carried < 0 && modelStand == null) return;
            Vector target = npcAt.toVector().add(balloonOffset());
            target.setY(target.getY() + Math.sin(tick * 0.12) * 0.12);
            balloonAt.setX(PreviewMotion.follow(balloonAt.getX(), target.getX(), 0.12));
            balloonAt.setY(PreviewMotion.follow(balloonAt.getY(), target.getY(), 0.2));
            balloonAt.setZ(PreviewMotion.follow(balloonAt.getZ(), target.getZ(), 0.12));
            Location at = balloonAt.toLocation(origin.getWorld());
            if (modelStand != null) modelStand.teleport(at);
            else packets.teleport(carried, at);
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
                end(player.getUniqueId(), Reason.EXIT);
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
