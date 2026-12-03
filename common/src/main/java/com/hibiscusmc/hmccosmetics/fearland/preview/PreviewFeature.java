package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.CosmeticSlot;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.cosmetic.types.CosmeticBalloonType;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.FearlandSettings;
import com.hibiscusmc.hmccosmetics.fearland.effect.AuraFeature;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSpec;
import com.hibiscusmc.hmccosmetics.fearland.emote.EmoteScript;
import com.hibiscusmc.hmccosmetics.fearland.entity.CommandBinding;
import com.hibiscusmc.hmccosmetics.fearland.entity.FearlandEntities;
import com.hibiscusmc.hmccosmetics.fearland.message.JoinMessageFeature;
import com.hibiscusmc.hmccosmetics.fearland.spray.GlyphSpec;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import me.lojosho.shaded.configurate.ConfigurationNode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * PRÉVIA (COS-16): a temporary demonstration of one cosmetic in front of the player, on a vanilla {@link Mannequin}
 * with the player's own skin. Every entity is shown only to that player, is never persisted (FearlandEntities) and
 * is removed when the preview ends: duration, another preview, quit, teleport, world change, death or walking away.
 * Nothing is equipped and the player is not touched.
 *
 * <p>Config ({@code fearland.yml > preview}): {@code duration-ticks} (160), {@code distance} (3.0),
 * {@code max-distance} (12, the owner walking further ends it), {@code messages.<key>} (MiniMessage).
 */
public final class PreviewFeature implements FearlandFeature, Listener {

    private static final Map<String, String> MESSAGES = Map.of(
        "chat", "<#fcc850>✦ Cosméticos <#848c94>» <#cbd1d7>A demonstrar: <#fcc850><kind> <name>",
        "join", "<#848c94>Assim fica a tua mensagem de entrada (só tu a vês):",
        "unknown", "<#e22c27>Este cosmético não existe.",
        "space", "<#e22c27>Não há espaço à tua frente para a prévia.",
        "busy", "<#e22c27>Não podes ver uma prévia agora."
    );

    private final Map<UUID, Preview> previews = new HashMap<>();
    private Plugin plugin;
    private BukkitTask task;

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        owner.getServer().getPluginManager().registerEvents(this, owner);
        task = Bukkit.getScheduler().runTaskTimer(owner, this::tick, 1, 1);
        PreviewService.feature = this;
        if (owner instanceof org.bukkit.plugin.java.JavaPlugin java) CommandBinding.bind(java, "previa", new CommandHandler());
    }

    @Override
    public void stop() {
        PreviewService.feature = null;
        if (task != null) task.cancel();
        task = null;
        HandlerList.unregisterAll(this);
        for (UUID id : List.copyOf(previews.keySet())) end(id);
    }

    @Override
    public void reload() {
        for (UUID id : List.copyOf(previews.keySet())) end(id);
    }

    // ---- start / end

    boolean start(Player player, String cosmeticId) {
        Cosmetic cosmetic = Cosmetics.getCosmetic(cosmeticId);
        if (cosmetic == null) return notice(player, "unknown");
        end(player.getUniqueId());
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) return notice(player, "busy");
        ConfigurationNode section = FearlandSettings.get().section("preview");
        player.sendMessage(message("chat", Placeholder.unparsed("kind", kind(cosmetic.getSlot())),
            Placeholder.unparsed("name", name(cosmetic))));
        if (cosmetic.getSlot() == CosmeticSlot.JOIN_MESSAGE) {
            String raw = cosmetic instanceof FearlandCosmetic fc ? fc.node("message").getString() : null;
            if (raw != null && !raw.isBlank()) {
                player.sendMessage(message("join"));
                player.sendMessage(JoinMessageFeature.render(player, raw)); // only to the player: no announcement
            }
            return true;
        }
        Location spot = spot(player, section.node("distance").getDouble(3.0));
        if (spot == null) return notice(player, "space");
        Preview preview = new Preview(player, cosmetic, spot, Math.max(40, section.node("duration-ticks").getInt(160)),
            section.node("max-distance").getDouble(12));
        previews.put(player.getUniqueId(), preview);
        try {
            preview.begin();
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Preview of " + cosmeticId + " failed", e);
            end(player.getUniqueId());
            return notice(player, "busy");
        }
        return true;
    }

    void end(UUID owner) {
        Preview preview = previews.remove(owner);
        if (preview != null) preview.cleanup();
    }

    private boolean notice(Player player, String key) {
        player.sendActionBar(message(key));
        return false;
    }

    private static Component message(String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... resolvers) {
        String raw = FearlandSettings.get().section("preview").node("messages", key).getString(MESSAGES.get(key));
        return MiniMessage.miniMessage().deserialize(raw, resolvers);
    }

    static @NotNull String kind(@NotNull CosmeticSlot slot) {
        return switch (slot.getName()) {
            case "HELMET", "BACKPACK", "OFFHAND" -> "Acessório";
            case "AURA" -> "Aura";
            case "TRAIL" -> "Rastro";
            case "JUMP" -> "Efeito de salto";
            case "TELEPORT_EFFECT" -> "Efeito de teleporte";
            case "RESPAWN_EFFECT" -> "Efeito de respawn";
            case "VICTORY_EFFECT" -> "Efeito de vitória";
            case "KILL_EFFECT" -> "Efeito de kill";
            case "DEATH_EFFECT" -> "Efeito de morte";
            case "KILL_SOUND" -> "Kill Sound";
            case "EMOTE" -> "Emote";
            case "PET" -> "Pet";
            case "BALLOON" -> "Balão";
            case "MOUNT" -> "Montaria";
            case "SPRAY" -> "Spray";
            case "EMOJI" -> "Emoji";
            case "JOIN_MESSAGE" -> "Mensagem de entrada";
            default -> "Cosmético";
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

    // ---- ticking and events

    private void tick() {
        if (previews.isEmpty()) return;
        for (UUID id : List.copyOf(previews.keySet())) {
            Preview preview = previews.get(id);
            Player player = Bukkit.getPlayer(id);
            if (preview == null) continue;
            if (player == null || !player.isOnline() || player.getWorld() != preview.origin.getWorld()
                || player.getLocation().distanceSquared(preview.origin) > preview.maxDistance * preview.maxDistance
                || preview.tick >= preview.duration) {
                end(id);
                continue;
            }
            try {
                preview.step();
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Preview of " + preview.cosmetic.getId() + " failed; ended", e);
                end(id);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        end(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (previews.containsKey(event.getPlayer().getUniqueId())) end(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        end(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        end(event.getEntity().getUniqueId());
    }

    // ---- one preview

    private final class Preview {
        final UUID owner;
        final Player viewer;
        final Cosmetic cosmetic;
        final Location origin;
        final int duration;
        final double maxDistance;
        final List<Entity> entities = new ArrayList<>();
        final List<Runnable> cleanups = new ArrayList<>();
        Mannequin npc;
        int tick;
        // per kind
        @Nullable EmoteScript emote;
        @Nullable ArmorStand carried;
        @Nullable TextDisplay glyph;
        @Nullable GlyphSpec glyphSpec;
        @Nullable PreviewHooks.Handle companion;
        double walked;

        Preview(Player viewer, Cosmetic cosmetic, Location origin, int duration, double maxDistance) {
            this.owner = viewer.getUniqueId();
            this.viewer = viewer;
            this.cosmetic = cosmetic;
            this.origin = origin;
            this.duration = duration;
            this.maxDistance = maxDistance;
        }

        <T extends Entity> T spawn(Location at, Class<T> type, Consumer<T> init) {
            T entity = FearlandEntities.spawn(at, type, e -> {
                e.setVisibleByDefault(false); // only the viewer sees the demonstration
                init.accept(e);
            });
            entities.add(entity);
            viewer.showEntity(plugin, entity);
            return entity;
        }

        void begin() {
            PlayerProfile profile = viewer.getPlayerProfile();
            npc = spawn(origin, Mannequin.class, m -> {
                m.setProfile(ResolvableProfile.resolvableProfile(profile));
                m.setImmovable(true);
                m.setDescription(Component.text("Prévia", TextColor.color(0x848c94)));
                m.setRotation(origin.getYaw(), 0);
            });
            CosmeticSlot slot = cosmetic.getSlot();
            FearlandCosmetic fc = cosmetic instanceof FearlandCosmetic f ? f : null;
            switch (slot.getName()) {
                case "HELMET" -> npc.getEquipment().setHelmet(cosmetic.getItem());
                case "OFFHAND" -> npc.getEquipment().setItemInOffHand(cosmetic.getItem());
                case "BACKPACK" -> {
                    // like HMCC's backpack: an invisible stand riding the wearer with the item on its head
                    carried = spawn(origin, ArmorStand.class, stand -> {
                        stand.setInvisible(true);
                        stand.setMarker(true);
                        stand.setBasePlate(false);
                        stand.getEquipment().setHelmet(cosmetic.getItem());
                        stand.setRotation(origin.getYaw(), 0);
                    });
                    npc.addPassenger(carried);
                }
                case "BALLOON" -> balloon();
                case "EMOTE" -> {
                    if (fc != null) emote = EmoteScript.parse(fc.node("emote"), EffectSpec::parse);
                    if (emote != null && emote.seat()) {
                        ArmorStand seat = spawn(origin.clone().add(0, -0.05, 0), ArmorStand.class, stand -> {
                            stand.setInvisible(true);
                            stand.setMarker(true);
                            stand.setSmall(true);
                            stand.setBasePlate(false);
                        });
                        seat.addPassenger(npc);
                    }
                    if (emote != null && emote.pose() != null) pose(emote.pose());
                }
                case "JUMP" -> npc.setGravity(true);
                case "SPRAY", "EMOJI" -> glyphs(fc);
                case "PET", "MOUNT" -> {
                    if (fc == null) break;
                    companion = slot == CosmeticSlot.PET ? PreviewHooks.pet(npc, viewer, fc) : PreviewHooks.mount(npc, viewer, fc);
                    if (companion != null) companion.entities().forEach(this::track);
                }
                default -> {
                }
            }
        }

        void track(Entity entity) {
            if (!entities.contains(entity)) entities.add(entity);
            viewer.showEntity(plugin, entity);
        }

        void step() {
            tick++;
            if (npc == null || !npc.isValid()) return;
            CosmeticSlot slot = cosmetic.getSlot();
            FearlandCosmetic fc = cosmetic instanceof FearlandCosmetic f ? f : null;
            switch (slot.getName()) {
                case "HELMET", "BACKPACK", "OFFHAND" -> turn(3f); // show it from every side
                case "BALLOON" -> {
                    turn(1.5f);
                    if (carried != null) bob(carried);
                }
                case "AURA" -> {
                    if (fc != null && tick % 5 == 0) AuraFeature.playRound(fc, npc.getLocation(), tick / 5);
                }
                case "TRAIL" -> trail(fc);
                case "JUMP" -> {
                    if (fc != null && tick % 30 == 10 && npc.isOnGround()) {
                        npc.setVelocity(new Vector(0, 0.42, 0));
                        EffectCatalog.sequence(fc).playAt(plugin, npc.getLocation());
                    }
                }
                case "TELEPORT_EFFECT" -> {
                    if (fc != null && tick % 40 == 20) {
                        Location from = npc.getLocation();
                        Location to = tick % 80 == 20 ? side(1.5) : origin.clone();
                        EffectCatalog.sequence(fc).playAt(plugin, from);
                        npc.teleport(to);
                        EffectCatalog.sequence(fc).playAt(plugin, to);
                    }
                }
                case "RESPAWN_EFFECT", "VICTORY_EFFECT", "KILL_EFFECT", "DEATH_EFFECT", "KILL_SOUND" -> {
                    if (fc != null && tick % 50 == 15) {
                        if (slot == CosmeticSlot.DEATH_EFFECT || slot == CosmeticSlot.KILL_EFFECT) npc.playHurtAnimation(0);
                        if (slot == CosmeticSlot.VICTORY_EFFECT) npc.swingMainHand();
                        EffectCatalog.sequence(fc).playAt(plugin, npc.getLocation());
                    }
                }
                case "EMOTE" -> emoteFrames();
                case "SPRAY", "EMOJI" -> glyphStep(fc);
                case "PET", "MOUNT" -> {
                    if (companion != null) companion.tick(tick, duration);
                }
                default -> {
                }
            }
        }

        private void turn(float degrees) {
            float yaw = origin.getYaw() + degrees * tick;
            npc.setRotation(yaw, 0);
            npc.setBodyYaw(yaw);
            if (carried != null && carried.getVehicle() == npc) carried.setRotation(yaw, 0);
        }

        private Location side(double blocks) {
            double yaw = Math.toRadians(origin.getYaw());
            // right-hand side of the mannequin (which faces the player)
            return origin.clone().add(-Math.cos(yaw) * blocks, 0, -Math.sin(yaw) * blocks);
        }

        private void trail(@Nullable FearlandCosmetic fc) {
            // a short walk sideways and back (2 blocks each way in 40 ticks)
            int phase = tick % 80;
            double offset = phase < 40 ? phase / 20.0 : (80 - phase) / 20.0;
            Location to = side(offset - 1.0);
            to.setYaw(origin.getYaw() + (phase < 40 ? -90f : 90f));
            Location from = npc.getLocation();
            npc.teleport(to);
            npc.setBodyYaw(to.getYaw());
            walked += from.distance(to);
            if (fc != null && walked >= Math.max(0.1, fc.node("min-distance").getDouble(0.5))) {
                walked = 0;
                EffectCatalog.sequence(fc).playAt(plugin, to);
            }
        }

        private void balloon() {
            CosmeticBalloonType type = cosmetic instanceof CosmeticBalloonType b ? b : null;
            Vector offset = type != null && type.getBalloonOffset() != null ? type.getBalloonOffset() : new Vector(0.5, 2.2, 0.5);
            Location at = origin.clone().add(offset);
            carried = spawn(at, ArmorStand.class, stand -> {
                stand.setInvisible(true);
                stand.setMarker(true);
                stand.setSmall(true);
                stand.setBasePlate(false);
                stand.getEquipment().setHelmet(cosmetic.getItem());
            });
            if (type == null || type.isShowLead()) {
                // the lead needs a leashable mob: an invisible, silent chicken at the balloon
                Chicken anchor = spawn(at.clone().add(0, 0.6, 0), Chicken.class, chicken -> {
                    chicken.setInvisible(true);
                    chicken.setBaby();
                    chicken.setAgeLock(true);
                });
                anchor.setLeashHolder(npc);
            }
        }

        private void bob(ArmorStand stand) {
            CosmeticBalloonType type = cosmetic instanceof CosmeticBalloonType b ? b : null;
            Vector offset = type != null && type.getBalloonOffset() != null ? type.getBalloonOffset() : new Vector(0.5, 2.2, 0.5);
            double y = Math.sin(tick * 0.12) * 0.12;
            Location at = origin.clone().add(offset).add(0, y, 0);
            stand.teleport(at);
            for (Entity e : entities) if (e instanceof Chicken chicken) chicken.teleport(at.clone().add(0, 0.6, 0));
        }

        private void pose(Pose pose) {
            if (Mannequin.validPoses().contains(pose)) npc.setPose(pose, true);
        }

        private void emoteFrames() {
            if (emote == null) return;
            int t = tick - 1;
            int length = emote.duration() > 0 ? emote.duration() + 20 : duration;
            int local = t % Math.max(1, length); // replay the emote while the preview lasts
            for (EmoteScript.Frame frame : emote.framesAt(local)) {
                if (frame.swing() != null) {
                    if (frame.swing() != EmoteScript.Swing.OFF) npc.swingMainHand();
                    if (frame.swing() != EmoteScript.Swing.MAIN) npc.swingOffHand();
                }
                if (frame.sneak() != null && !emote.seat()) pose(frame.sneak() ? Pose.SNEAKING : Pose.STANDING);
                if (frame.jump() > 0 && !emote.seat()) {
                    npc.setGravity(true);
                    if (npc.isOnGround()) npc.setVelocity(new Vector(0, frame.jump(), 0));
                }
                if (!frame.effect().isEmpty()) frame.effect().play(npc.getLocation());
            }
        }

        private void glyphs(@Nullable FearlandCosmetic fc) {
            if (fc == null) return;
            glyphSpec = GlyphSpec.parse(fc);
            float s = glyphSpec.scale();
            boolean spray = cosmetic.getSlot() == CosmeticSlot.SPRAY;
            // spray: on an imaginary wall beside the mannequin, facing the player; emoji: above its head
            Location at = spray ? side(1.4).add(0, 1.0, 0) : origin.clone().add(0, 2.35, 0);
            at.setYaw(origin.getYaw());
            Vector3f shift = new Vector3f(0, -0.5f * glyphSpec.height() * s, 0);
            glyph = spawn(at, TextDisplay.class, d -> {
                d.text(glyphSpec.component());
                d.setBillboard(spray ? Display.Billboard.FIXED : Display.Billboard.CENTER);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setShadowed(false);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(6);
                d.setTransformation(new Transformation(shift, new AxisAngle4f(), new Vector3f(0.01f, 0.01f, 0.01f), new AxisAngle4f()));
            });
            if (spray) npc.swingMainHand();
        }

        private void glyphStep(@Nullable FearlandCosmetic fc) {
            if (glyph == null || glyphSpec == null || fc == null) return;
            float s = glyphSpec.scale();
            Vector3f shift = new Vector3f(0, -0.5f * glyphSpec.height() * s, 0);
            boolean emoji = cosmetic.getSlot() == CosmeticSlot.EMOJI;
            int cycle = emoji ? tick % 60 : tick;
            if (cycle == 1) {
                glyph.setInterpolationDelay(0);
                glyph.setTransformation(new Transformation(shift, new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
                if (emoji) {
                    ConfigurationNode effect = fc.node("effect");
                    if (!effect.virtual()) EffectSpec.parse(effect).play(origin);
                } else {
                    npc.swingMainHand();
                }
            } else if (emoji && cycle == 45) {
                glyph.setInterpolationDelay(0);
                glyph.setTransformation(new Transformation(shift, new AxisAngle4f(), new Vector3f(0.01f, 0.01f, 0.01f), new AxisAngle4f()));
            }
        }

        void cleanup() {
            for (Runnable cleanup : cleanups) {
                try {
                    cleanup.run();
                } catch (RuntimeException ignored) {
                    // the entity may already be gone
                }
            }
            if (companion != null) {
                try {
                    companion.remove();
                } catch (RuntimeException | LinkageError e) {
                    plugin.getLogger().log(Level.WARNING, "Preview companion cleanup failed for " + cosmetic.getId(), e);
                }
            }
            for (Entity entity : entities) {
                entity.eject();
                FearlandEntities.remove(entity);
            }
            entities.clear();
        }
    }

    /** {@code /previa <id>}: the same preview as the dialog's PRÉVIA button. */
    private final class CommandHandler implements org.bukkit.command.CommandExecutor, org.bukkit.command.TabCompleter {
        @Override
        public boolean onCommand(@NotNull org.bukkit.command.CommandSender sender, @NotNull org.bukkit.command.Command command,
                                 @NotNull String label, @NotNull String[] args) {
            if (!(sender instanceof Player player)) return true;
            if (args.length == 0) {
                end(player.getUniqueId());
                return true;
            }
            start(player, args[0]);
            return true;
        }

        @Override
        public List<String> onTabComplete(@NotNull org.bukkit.command.CommandSender sender, @NotNull org.bukkit.command.Command command,
                                          @NotNull String alias, @NotNull String[] args) {
            if (args.length != 1) return List.of();
            String prefix = args[0].toLowerCase(java.util.Locale.ROOT);
            return Cosmetics.values().stream().map(Cosmetic::getId).filter(id -> id.startsWith(prefix)).sorted().limit(50).toList();
        }
    }
}
