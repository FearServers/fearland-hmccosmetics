package com.hibiscusmc.hmccosmetics.fearland.preview;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemProfile;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAttachEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHurtAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSwingAnimation;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemSwingAnimation;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every packet of a preview, sent to one player only. The only class that touches PacketEvents (a separate plugin,
 * {@code softdepend}); it is loaded only when {@link #available()}. Entities are virtual: ids come from the server's
 * own counter (so a click on one reaches {@code PlayerUseUnknownEntityEvent}) and nothing exists in the world.
 * Metadata indexes are Paper 26.3's, derived in {@code evidence/preview-packets-spike.md}.
 */
final class PreviewPackets {

    // LivingEntity 8..14, Avatar 15 (main hand), 16 (skin parts), Mannequin 17..19
    private static final int SKIN_PARTS = 16, PROFILE = 17, IMMOVABLE = 18, DESCRIPTION = 19;
    // Display 8..22
    private static final int INTERPOLATION = 10, TRANSLATION = 11, SCALE = 12, BILLBOARD = 15, VIEW_RANGE = 17;
    // TextDisplay 23.., ItemDisplay / BlockDisplay 23
    private static final int CONTENT = 23, BACKGROUND = 25;
    // Interaction 8, 9
    private static final int WIDTH = 8, HEIGHT = 9;

    private final Player viewer;
    private final List<Integer> spawned = new ArrayList<>();

    PreviewPackets(@NotNull Player viewer) {
        this.viewer = viewer;
    }

    static boolean available() {
        return Bukkit.getPluginManager().isPluginEnabled("packetevents");
    }

    /** Every id spawned so far and not yet destroyed. */
    List<Integer> spawnedIds() {
        return List.copyOf(spawned);
    }

    private void send(PacketWrapper<?> packet) {
        if (viewer.isOnline()) PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
    }

    private int spawn(EntityType type, Location at, List<EntityData<?>> data) {
        int id = SpigotReflectionUtil.generateEntityId();
        spawned.add(id);
        // a random uuid: never the owner's, so nothing mistakes this for the player
        send(new WrapperPlayServerSpawnEntity(id, UUID.randomUUID(), type, SpigotConversionUtil.fromBukkitLocation(at),
            at.getYaw(), 0, new Vector3d(0, 0, 0)));
        if (!data.isEmpty()) send(new WrapperPlayServerEntityMetadata(id, data));
        return id;
    }

    private void meta(int id, EntityData<?>... data) {
        send(new WrapperPlayServerEntityMetadata(id, List.of(data)));
    }

    // ---- the NPC

    /** The viewer's skin (the signed {@code textures} property), as a profile a Mannequin takes. */
    static @NotNull ItemProfile skinOf(@NotNull Player player) {
        List<ItemProfile.Property> properties = new ArrayList<>();
        for (var property : player.getPlayerProfile().getProperties()) {
            if (property.getName().equals("textures")) {
                properties.add(new ItemProfile.Property(property.getName(), property.getValue(), property.getSignature()));
            }
        }
        return new ItemProfile(player.getName(), player.getUniqueId(), properties);
    }

    /** A Mannequin without label, immovable, with every skin layer; {@code profile} null = the default skin. */
    int mannequin(@NotNull Location at, @Nullable ItemProfile profile) {
        List<EntityData<?>> data = new ArrayList<>();
        data.add(new EntityData<>(SKIN_PARTS, EntityDataTypes.BYTE, (byte) 0x7F));
        if (profile != null) data.add(new EntityData<>(PROFILE, EntityDataTypes.RESOLVABLE_PROFILE, profile));
        data.add(new EntityData<>(IMMOVABLE, EntityDataTypes.BOOLEAN, true));
        data.add(new EntityData<>(DESCRIPTION, EntityDataTypes.OPTIONAL_ADV_COMPONENT, Optional.empty()));
        return spawn(EntityTypes.MANNEQUIN, at, data);
    }

    void equip(int id, @NotNull org.bukkit.inventory.EquipmentSlot slot, @Nullable ItemStack item) {
        EquipmentSlot target = switch (slot) {
            case HEAD -> EquipmentSlot.HELMET;
            case OFF_HAND -> EquipmentSlot.OFF_HAND;
            default -> EquipmentSlot.MAIN_HAND;
        };
        send(new WrapperPlayServerEntityEquipment(id, List.of(new Equipment(target, SpigotConversionUtil.fromBukkitItemStack(item)))));
    }

    void teleport(int id, @NotNull Location at) {
        send(new WrapperPlayServerEntityTeleport(id, SpigotConversionUtil.fromBukkitLocation(at), false));
    }

    /** Turns the body and the head. */
    void rotate(int id, float yaw) {
        send(new WrapperPlayServerEntityRotation(id, yaw, 0, false));
        send(new WrapperPlayServerEntityHeadLook(id, yaw));
    }

    void passengers(int vehicle, int... riders) {
        send(new WrapperPlayServerSetPassengers(vehicle, riders));
    }

    void swing(int id) {
        // 26.3 moved the swing out of the animation packet (SWING_MAIN_ARM has no id there): a packet of its own
        send(new WrapperPlayServerSwingAnimation(id, InteractionHand.MAIN_HAND, new ItemSwingAnimation(ItemSwingAnimation.Type.WHACK, 6)));
    }

    void hurt(int id) {
        send(new WrapperPlayServerHurtAnimation(id, 0f));
    }

    /** The client's death animation (tips over, red). */
    void die(int id) {
        send(new WrapperPlayServerEntityStatus(id, 3));
    }

    void destroy(int... ids) {
        if (ids.length == 0) return;
        for (int id : ids) spawned.remove((Integer) id);
        send(new WrapperPlayServerDestroyEntities(ids));
    }

    /** Destroys everything this object spawned, in one packet; safe to call twice. */
    void destroyAll() {
        if (spawned.isEmpty()) return;
        int[] ids = spawned.stream().mapToInt(Integer::intValue).toArray();
        spawned.clear();
        send(new WrapperPlayServerDestroyEntities(ids));
    }

    // ---- hologram and click zone

    /** A text display (centred towards the viewer); {@code lift} raises it, as a passenger, above the NPC's head. */
    int hologram(@NotNull Location at, @NotNull Component text, float lift) {
        List<EntityData<?>> data = new ArrayList<>();
        data.add(new EntityData<>(TRANSLATION, EntityDataTypes.VECTOR3F, new Vector3f(0, lift, 0)));
        data.add(new EntityData<>(BILLBOARD, EntityDataTypes.BYTE, (byte) 3));
        data.add(new EntityData<>(CONTENT, EntityDataTypes.ADV_COMPONENT, text));
        data.add(new EntityData<>(BACKGROUND, EntityDataTypes.INT, 0x40000000));
        return spawn(EntityTypes.TEXT_DISPLAY, at, data);
    }

    void setText(int id, @NotNull Component text) {
        meta(id, new EntityData<>(CONTENT, EntityDataTypes.ADV_COMPONENT, text));
    }

    /** An invisible, generous click box. */
    int interaction(@NotNull Location at, float width, float height) {
        return spawn(EntityTypes.INTERACTION, at, List.of(
            new EntityData<>(WIDTH, EntityDataTypes.FLOAT, width), new EntityData<>(HEIGHT, EntityDataTypes.FLOAT, height)));
    }

    // ---- helpers of the demonstrations

    /** An invisible marker armour stand carrying {@code head} (backpack, balloon). */
    int stand(@NotNull Location at, boolean small, @Nullable ItemStack head) {
        // Entity 0 flags: invisible 0x20; ArmorStand 15 (after Avatar-free LivingEntity 8..14): flags small 0x01, marker 0x10
        int id = spawn(EntityTypes.ARMOR_STAND, at, List.of(
            new EntityData<>(0, EntityDataTypes.BYTE, (byte) 0x20),
            new EntityData<>(15, EntityDataTypes.BYTE, (byte) (0x10 | (small ? 0x01 : 0)))));
        if (head != null) equip(id, org.bukkit.inventory.EquipmentSlot.HEAD, head);
        return id;
    }

    /** An invisible baby chicken at the balloon: the lead needs a leashable mob. */
    int anchor(@NotNull Location at) {
        return spawn(EntityTypes.CHICKEN, at, List.of(new EntityData<>(0, EntityDataTypes.BYTE, (byte) 0x20)));
    }

    void leash(int mob, int holder) {
        send(new WrapperPlayServerAttachEntity(mob, holder, true));
    }

    /** One element of an orbit: an item, block or text display that interpolates its teleports over {@code ticks}. */
    int orbitElement(@NotNull com.hibiscusmc.hmccosmetics.fearland.effect.DisplaySpec.Type type, @Nullable ItemStack item,
                     @Nullable BlockData block, @Nullable Component text, float scale, int ticks, @NotNull Location at) {
        List<EntityData<?>> data = new ArrayList<>();
        data.add(new EntityData<>(INTERPOLATION, EntityDataTypes.INT, ticks));
        data.add(new EntityData<>(VIEW_RANGE, EntityDataTypes.FLOAT, 0.5f));
        float shift = type == com.hibiscusmc.hmccosmetics.fearland.effect.DisplaySpec.Type.BLOCK ? -scale / 2 : 0;
        data.add(new EntityData<>(TRANSLATION, EntityDataTypes.VECTOR3F, new Vector3f(shift, shift, shift)));
        data.add(new EntityData<>(SCALE, EntityDataTypes.VECTOR3F, new Vector3f(scale, scale, scale)));
        EntityType entity;
        switch (type) {
            case ITEM -> {
                entity = EntityTypes.ITEM_DISPLAY;
                data.add(new EntityData<>(CONTENT, EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item)));
            }
            case BLOCK -> {
                entity = EntityTypes.BLOCK_DISPLAY;
                data.add(new EntityData<>(CONTENT, EntityDataTypes.BLOCK_STATE, SpigotConversionUtil.fromBukkitBlockData(block).getGlobalId()));
            }
            default -> {
                entity = EntityTypes.TEXT_DISPLAY;
                data.add(new EntityData<>(BILLBOARD, EntityDataTypes.BYTE, (byte) 3));
                data.add(new EntityData<>(CONTENT, EntityDataTypes.ADV_COMPONENT, text == null ? Component.empty() : text));
                data.add(new EntityData<>(BACKGROUND, EntityDataTypes.INT, 0));
            }
        }
        return spawn(entity, at, data);
    }
}
