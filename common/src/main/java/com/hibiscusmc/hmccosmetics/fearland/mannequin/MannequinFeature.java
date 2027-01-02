package com.hibiscusmc.hmccosmetics.fearland.mannequin;

import br.fearland.core.Services;
import br.fearland.essentials.texture.LiteTexture;
import br.fearland.holograms.HologramHandle;
import br.fearland.holograms.HologramService;
import br.fearland.holograms.definition.HologramId;
import br.fearland.paper.dialog.DialogArt;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetic;
import com.hibiscusmc.hmccosmetics.cosmetic.Cosmetics;
import com.hibiscusmc.hmccosmetics.cosmetic.types.CosmeticBalloonType;
import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.FearlandFeature;
import com.hibiscusmc.hmccosmetics.fearland.Permissions;
import com.hibiscusmc.hmccosmetics.fearland.effect.AuraRig;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectCatalog;
import com.hibiscusmc.hmccosmetics.fearland.gui.SampleArt;
import com.hibiscusmc.hmccosmetics.fearland.model.CatalogEntry;
import com.hibiscusmc.hmccosmetics.fearland.model.OwnState;
import com.hibiscusmc.hmccosmetics.fearland.service.CosmeticsService;
import com.nexomc.nexo.api.NexoItems;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.entity.Dummy;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The shop mannequins of {@code manequins.yml} (only servers that have the file). Everything is spawned by the plugin,
 * not persistent, and seen per player: the doll and the piece with the Completa texture, a still picture with the Lite.
 */
public final class MannequinFeature implements FearlandFeature, Listener {

    private static final long REFRESH_TICKS = 20;
    private static final double EFFECT_REACH = 8;
    private static final double CLICK_REACH = 8;
    private static final int AURA_TICKS = 100;
    private static final int EFFECT_PAUSE = 20;
    private static volatile MannequinFeature instance;

    /** What one slot has in the world. */
    private static final class Shown {
        CatalogEntry entry;
        final List<Entity> full = new ArrayList<>();
        final List<Entity> flat = new ArrayList<>();
        @Nullable ModeledEntity balloon;
        @Nullable HologramHandle buy;
        @Nullable HologramHandle own;
        final Map<UUID, String> seen = new HashMap<>(); // player -> what was applied to them
        int nextEffect; // server tick from which the effect may play again
    }

    private Plugin plugin;
    private File file;
    private MannequinConfig config;
    private final Map<Integer, Shown> shown = new HashMap<>();
    private final Map<Integer, String> problems = new HashMap<>();
    private BukkitTask task;

    /** {@code /cosmeticos manequim <n>}, the click on a mannequin: answers only from close by. */
    public static void click(@NotNull Player player, @NotNull String number, @NotNull java.util.function.Consumer<String> use) {
        MannequinFeature feature = instance;
        if (feature == null || feature.config == null || !number.matches("[1-9][0-9]?")) return;
        Shown s = feature.shown.get(Integer.parseInt(number));
        MannequinConfig.Slot slot = feature.config.slots().get(Integer.parseInt(number));
        if (s == null || slot == null || !player.getWorld().getName().equals(feature.config.world())) return;
        if (player.getLocation().distanceSquared(new Location(player.getWorld(), slot.x(), slot.y(), slot.z())) > CLICK_REACH * CLICK_REACH) return;
        use.accept(s.entry.id());
    }

    @Override
    public void start(@NotNull Plugin owner) {
        plugin = owner;
        file = new File(owner.getDataFolder(), "manequins.yml");
        instance = this;
        Bukkit.getPluginManager().registerEvents(this, owner);
        load();
    }

    @Override
    public void stop() {
        instance = null;
        HandlerList.unregisterAll(this);
        clear();
    }

    @Override
    public void reload() {
        if (plugin == null) return;
        clear();
        load();
    }

    private void load() {
        config = null;
        problems.clear();
        if (!file.isFile()) return;
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException e) {
            plugin.getLogger().log(Level.WARNING, "manequins.yml cannot be read; no mannequins", e);
            return;
        }
        config = MannequinConfig.read(yaml);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::refresh, REFRESH_TICKS, REFRESH_TICKS);
    }

    private void clear() {
        if (task != null) task.cancel();
        task = null;
        shown.values().forEach(this::remove);
        shown.clear();
        MannequinRules.onDisplay(java.util.Set.of());
    }

    private void remove(Shown s) {
        s.full.forEach(Entity::remove);
        s.flat.forEach(Entity::remove);
        if (s.balloon != null) s.balloon.destroy();
        HologramService holograms = Services.find(HologramService.class).orElse(null);
        if (holograms != null) {
            if (s.buy != null) holograms.delete(s.buy.id());
            if (s.own != null) holograms.delete(s.own.id());
        }
    }

    /** Every two seconds: the sources (the showcase rotates), then what each player sees. */
    private void refresh() {
        World world = Bukkit.getWorld(config.world());
        CosmeticsService service;
        try {
            service = CosmeticsService.get();
        } catch (IllegalStateException notYet) {
            return;
        }
        if (world == null) {
            warn(0, "o mundo \"" + config.world() + "\" não está carregado");
            return;
        }
        List<String> showcase = service.showcase(Instant.now()).products();
        config.slots().forEach((number, slot) -> {
            MannequinRules.Resolved resolved = MannequinRules.resolve(slot.source(), showcase, service::entry);
            Shown current = shown.get(number);
            CatalogEntry entry = resolved.entry();
            if (entry == null) warn(number, resolved.problem());
            if (current != null && entry != null && current.entry.equals(entry)
                    && current.full.stream().allMatch(Entity::isValid) && current.flat.stream().allMatch(Entity::isValid)) return;
            if (current != null) remove(shown.remove(number));
            // entities in a chunk nobody loads would vanish; they appear when a player is near
            if (entry == null || !world.isChunkLoaded((int) Math.floor(slot.x()) >> 4, (int) Math.floor(slot.z()) >> 4)) return;
            try {
                shown.put(number, spawn(world, number, slot, entry));
                problems.remove(number);
            } catch (RuntimeException e) {
                warn(number, "não foi possível mostrar " + entry.id() + ": " + e);
            }
        });
        MannequinRules.onDisplay(shown.values().stream().map(s -> s.entry.id()).collect(java.util.stream.Collectors.toSet()));
        shown.forEach((number, s) -> world.getPlayers().forEach(player -> show(player, s, service)));
        playEffects(world);
    }

    private void warn(int number, String problem) {
        if (!problem.equals(problems.put(number, problem))) plugin.getLogger().warning("[manequim " + number + "] " + problem);
    }

    private static boolean lite(Player player) {
        return Services.find(LiteTexture.class).map(l -> l.uses(player.getUniqueId())).orElse(false);
    }

    private void show(Player player, Shown s, CosmeticsService service) {
        boolean lite = lite(player);
        boolean owned = service.state(player, s.entry.id()) != OwnState.LOCKED;
        String now = player.getEntityId() + ":" + lite + ":" + owned;
        if (now.equals(s.seen.put(player.getUniqueId(), now))) return;
        s.full.forEach(e -> visible(player, e, !lite));
        s.flat.forEach(e -> visible(player, e, lite));
        if (s.balloon != null && s.balloon.getBase() instanceof Dummy<?> dummy) dummy.setForceHidden(player, lite);
        if (s.buy != null && s.own != null) {
            (owned ? s.buy : s.own).hideFrom(player.getUniqueId());
            (owned ? s.own : s.buy).showTo(player.getUniqueId());
        }
    }

    private void visible(Player player, Entity entity, boolean visible) {
        if (visible) player.showEntity(plugin, entity);
        else player.hideEntity(plugin, entity);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        shown.values().forEach(s -> s.seen.remove(event.getPlayer().getUniqueId()));
    }

    // ---- the doll and the piece

    private Shown spawn(World world, int number, MannequinConfig.Slot slot, CatalogEntry entry) {
        Shown s = new Shown();
        s.entry = entry;
        Location floor = new Location(world, slot.x(), slot.y(), slot.z(), slot.yaw(), 0f);
        MannequinRules.Look look = MannequinRules.look(entry.category());
        Cosmetic cosmetic = Cosmetics.getCosmetic(entry.id());
        ItemStack item = cosmetic == null ? null : cosmetic.getItem();
        try {
            if (look != MannequinRules.Look.PICTURE) {
                var body = NexoItems.itemFromId("wooden_mannequin");
                if (body == null) throw new IllegalStateException("falta o item Nexo wooden_mannequin");
                item(s.full, floor.clone().add(0, 0.5, 0), body.build(), ItemDisplay.ItemDisplayTransform.NONE, 1f);
            }
            switch (look) {
                case HEAD -> piece(s, floor, item, 1.75, 0, 0f);
                case BACK -> piece(s, floor, item, 3.41, 0, 180f);
                case HAND -> piece(s, floor, item, 0.8, 0.4, 0f);
                case BALLOON -> balloon(s, floor, cosmetic, item);
                case PICTURE -> picture(s.full, floor, entry);
                // the doll stays and the effect plays around it, see playEffects
                case EFFECT -> { }
            }
            picture(s.flat, floor, entry);
            holograms(s, number, world.getName(), slot);
        } catch (RuntimeException e) {
            remove(s);
            throw e;
        }
        return s;
    }

    private void piece(Shown s, Location floor, @Nullable ItemStack item, double height, double side, float turn) {
        if (item == null || item.getType() == Material.AIR) throw new IllegalStateException("o cosmético não tem item no pack");
        Location at = beside(floor, side).add(0, height, 0);
        at.setYaw(floor.getYaw() + turn);
        item(s.full, at, item, ItemDisplay.ItemDisplayTransform.HEAD, 0.625f);
    }

    /** {@code side} blocks to the doll's right. */
    private static Location beside(Location floor, double side) {
        double yaw = Math.toRadians(floor.getYaw());
        return floor.clone().add(-Math.cos(yaw) * side, 0, -Math.sin(yaw) * side);
    }

    private void balloon(Shown s, Location floor, @Nullable Cosmetic cosmetic, @Nullable ItemStack item) {
        if (cosmetic instanceof CosmeticBalloonType type && type.getModelName() != null
                && ModelEngineAPI.getBlueprint(type.getModelName()) != null) {
            Dummy<Object> dummy = new Dummy<>();
            Location at = beside(floor, 0.94).add(0, 2.44, 0);
            dummy.setLocation(at);
            dummy.setYBodyRot(at.getYaw());
            dummy.setYHeadRot(at.getYaw());
            for (Player player : floor.getWorld().getPlayers()) dummy.setForceHidden(player, true);
            dummy.setDetectingPlayers(true);
            ModeledEntity entity = ModelEngineAPI.createModeledEntity(dummy);
            ActiveModel model = ModelEngineAPI.createActiveModel(type.getModelName());
            entity.addModel(model, false);
            model.getAnimationHandler().playAnimation("idle", 0, 0, 1, false);
            s.balloon = entity;
        } else {
            piece(s, floor, item, 2.44, 0.94, 0f);
        }
        string(s, beside(floor, 0.35).add(0, 0.8, 0), beside(floor, 0.94).add(0, 2.44, 0));
    }

    /** The balloon's string: a thin block stretched from the hand to the balloon. */
    private void string(Shown s, Location from, Location to) {
        Vector3f way = to.clone().subtract(from).toVector().toVector3f();
        Location at = from.clone();
        at.setYaw(0f);
        s.full.add(from.getWorld().spawn(at, BlockDisplay.class, display -> {
            prepare(display);
            display.setBlock(Material.BROWN_CONCRETE.createBlockData());
            Quaternionf turn = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(way).normalize());
            Vector3f size = new Vector3f(0.025f, way.length(), 0.025f);
            Vector3f corner = new Vector3f(-size.x / 2, 0, -size.z / 2).rotate(turn);
            display.setTransformation(new Transformation(corner, turn, size, new Quaternionf()));
        }));
    }

    private void item(List<Entity> into, Location at, ItemStack item, ItemDisplay.ItemDisplayTransform transform, float scale) {
        into.add(at.getWorld().spawn(at, ItemDisplay.class, display -> {
            prepare(display);
            display.setItemStack(item);
            display.setItemDisplayTransform(transform);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
        }));
    }

    /** The cosmetic's still picture from the menu, floating where the doll would be. */
    private void picture(List<Entity> into, Location floor, CatalogEntry entry) {
        SampleArt samples = SampleArt.bundled();
        String id = samples.bigId(entry.id());
        Component glyph = samples.pieces(id).glyph(id, 0, NamedTextColor.WHITE);
        // the glyph hangs below its line (144 px tall, ascent 7): 2.8 puts the middle of the picture 1.9 over the floor
        Location at = floor.clone().add(0, 2.8, 0);
        into.add(at.getWorld().spawn(at, TextDisplay.class, display -> {
            prepare(display);
            display.text(glyph);
            display.setBillboard(Display.Billboard.VERTICAL);
            display.setDefaultBackground(false);
            display.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
            display.setLineWidth(1000);
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.15f / 2), new Quaternionf()));
        }));
    }

    private static void prepare(Display display) {
        display.setPersistent(false);
        display.setVisibleByDefault(false);
    }

    private void holograms(Shown s, int number, String world, MannequinConfig.Slot slot) {
        HologramService holograms = Services.find(HologramService.class).orElse(null);
        if (holograms == null) {
            warn(number, "FearLandHolograms não está disponível: sem nome nem preço");
            return;
        }
        String cash = MiniMessage.miniMessage().serialize(DialogArt.ui().glyph("cash", 0, NamedTextColor.WHITE));
        String price = String.format(java.util.Locale.GERMANY, "%,d", s.entry.price());
        for (boolean owned : new boolean[] {false, true}) {
            HologramId id = HologramId.of("manequim-" + number + (owned ? "-seu" : "-comprar"));
            holograms.delete(id);
            HologramHandle handle = holograms.createTransient(MannequinHologram.build(id, world, slot, s.entry, owned,
                cash, price, "cosmeticos manequim " + number));
            if (owned) s.own = handle;
            else s.buy = handle;
        }
    }

    // ---- effects

    private void playEffects(World world) {
        shown.forEach((number, s) -> {
            if (MannequinRules.look(s.entry.category()) != MannequinRules.Look.EFFECT) return;
            if (!(Cosmetics.getCosmetic(s.entry.id()) instanceof FearlandCosmetic cosmetic)) return;
            MannequinConfig.Slot slot = config.slots().get(number);
            Location at = new Location(world, slot.x(), slot.y(), slot.z(), slot.yaw(), 0f);
            List<Player> near = world.getPlayers().stream()
                .filter(p -> !lite(p) && p.getLocation().distanceSquared(at) <= EFFECT_REACH * EFFECT_REACH)
                .toList();
            int now = Bukkit.getCurrentTick();
            if (near.isEmpty() || now < s.nextEffect) return;
            if (s.entry.category() == com.hibiscusmc.hmccosmetics.fearland.model.Category.AURAS) {
                near.forEach(viewer -> aura(cosmetic, at, viewer));
                s.nextEffect = now + AURA_TICKS;
            } else {
                // one at a time: the next play waits for this one to finish, plus a short pause
                var sequence = EffectCatalog.sequence(cosmetic);
                sequence.playAt(plugin, at, near, null);
                s.nextEffect = now + sequence.durationTicks() + EFFECT_PAUSE;
            }
        });
    }

    private void aura(FearlandCosmetic cosmetic, Location at, Player viewer) {
        AuraRig rig = AuraRig.preview(plugin, cosmetic, at, viewer);
        int[] left = {AURA_TICKS};
        Bukkit.getScheduler().runTaskTimer(plugin, run -> {
            left[0] -= 2;
            if (left[0] <= 0 || instance != this || !viewer.isOnline() || viewer.getWorld() != at.getWorld()) {
                rig.close();
                run.cancel();
                return;
            }
            rig.tick(at);
        }, 2L, 2L);
    }

    // ---- /cosmeticos admin manequim <n> <id | vitrine:1-4 | aqui>

    public static void admin(@NotNull CommandSender sender, @NotNull String[] args) {
        MannequinFeature feature = instance;
        if (!sender.hasPermission(Permissions.ADMIN)) {
            say(sender, "#e22c27", "Você não tem permissão para isso.");
        } else if (feature == null || feature.config == null) {
            say(sender, "#e22c27", "Este servidor não tem manequins (falta o manequins.yml).");
        } else if (args.length != 2 || !args[0].matches("[1-9][0-9]?")) {
            say(sender, "#e22c27", "Uso: /cosmeticos admin manequim <número> <id, vitrine:1-4 ou aqui>");
        } else {
            feature.change(sender, Integer.parseInt(args[0]), args[1]);
        }
    }

    private void change(CommandSender sender, int number, String value) {
        MannequinConfig.Slot slot = config.slots().get(number);
        MannequinConfig.Slot next;
        if (value.equalsIgnoreCase("aqui")) {
            if (!(sender instanceof Player player) || !player.getWorld().getName().equals(config.world())) {
                say(sender, "#e22c27", "Use no mundo " + config.world() + ", parado onde o manequim deve ficar.");
                return;
            }
            Location at = player.getLocation();
            next = new MannequinConfig.Slot(at.getX(), at.getY(), at.getZ(), at.getYaw(), slot == null ? "vitrine:1" : slot.source());
        } else {
            if (slot == null) {
                say(sender, "#e22c27", "O manequim " + number + " não existe. Crie com /cosmeticos admin manequim " + number + " aqui.");
                return;
            }
            CosmeticsService service = CosmeticsService.get();
            MannequinRules.Resolved resolved = MannequinRules.resolve(value, service.showcase(Instant.now()).products(), service::entry);
            if (resolved.entry() == null) {
                say(sender, "#e22c27", "Nada mudou: " + resolved.problem() + ".");
                return;
            }
            next = new MannequinConfig.Slot(slot.x(), slot.y(), slot.z(), slot.yaw(), value);
        }
        config = config.with(number, next);
        if (shown.containsKey(number)) remove(shown.remove(number));
        refresh();
        say(sender, "#fcc850", "Manequim " + number + " atualizado.");
        save(config.write());
    }

    private void save(String yaml) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                File temp = new File(file.getPath() + ".tmp");
                Files.writeString(temp.toPath(), yaml, StandardCharsets.UTF_8);
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "manequins.yml was not saved", e);
            }
        });
    }

    /** Tab completion of the arguments after {@code admin manequim}. */
    public static @NotNull List<String> complete(@NotNull CommandSender sender, @NotNull String[] args) {
        MannequinFeature feature = instance;
        if (feature == null || feature.config == null || !sender.hasPermission(Permissions.ADMIN)) return List.of();
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            feature.config.slots().keySet().forEach(n -> out.add(Integer.toString(n)));
        } else if (args.length == 2) {
            out.add("aqui");
            for (int i = 1; i <= 4; i++) out.add("vitrine:" + i);
            for (var category : com.hibiscusmc.hmccosmetics.fearland.model.Category.values()) {
                if (MannequinRules.look(category) == null) continue;
                CosmeticsService.get().catalog(category).stream().filter(CatalogEntry::sold).forEach(e -> out.add(e.id()));
            }
        }
        String typed = args[args.length - 1].toLowerCase(java.util.Locale.ROOT);
        return out.stream().filter(value -> value.startsWith(typed)).toList();
    }

    private static void say(CommandSender sender, String color, String text) {
        sender.sendMessage(Component.text(text, TextColor.fromHexString(color)));
    }
}
