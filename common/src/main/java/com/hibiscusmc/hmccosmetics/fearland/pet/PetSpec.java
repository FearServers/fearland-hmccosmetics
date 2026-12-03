package com.hibiscusmc.hmccosmetics.fearland.pet;

import com.hibiscusmc.hmccosmetics.fearland.FearlandCosmetic;
import com.hibiscusmc.hmccosmetics.fearland.effect.EffectSpec;
import me.lojosho.hibiscuscommons.config.serializer.ItemSerializer;
import me.lojosho.shaded.configurate.ConfigurationNode;
import me.lojosho.shaded.configurate.yaml.YamlConfigurationLoader;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * <pre>
 * pet:
 *   entity: SLIME | ALLAY | VEX | BAT | ... | ITEM_DISPLAY
 *   display: {material: PAPER, model-data: 3}   # ITEM_DISPLAY only; same format as cosmetic items (nexo:id works)
 *   item: nexo:pet_fox                          # shortcut for display.material
 *   transform: GROUND                           # ItemDisplay transform
 *   scale: 0.6                                  # Attribute SCALE for mobs, display scale for ITEM_DISPLAY
 *   offset: [0.8, 0.5, 0.3]                     # [side (right +), up, back] relative to the owner's yaw
 *   bob: 0.08                                   # vertical bob amplitude
 * effect: {...}                                 # optional EffectSpec, played at the pet
 * effect-every: 20                              # ticks between effects
 * </pre>
 */
public record PetSpec(@NotNull String cosmeticId, @Nullable EntityType type, @Nullable ItemStack display,
                      @NotNull ItemDisplay.ItemDisplayTransform transform, double scale,
                      double side, double up, double back, double bob, @NotNull EffectSpec effect, int effectEvery) {

    public boolean isDisplay() {
        return type == null;
    }

    public static @NotNull PetSpec parse(@NotNull FearlandCosmetic cosmetic) {
        ConfigurationNode pet = cosmetic.node("pet");
        String entity = pet.node("entity").getString("ITEM_DISPLAY").toUpperCase(Locale.ROOT);
        EntityType type = null;
        ItemStack display = null;
        if (entity.equals("ITEM_DISPLAY")) {
            display = displayItem(pet);
            if (display == null) throw new IllegalArgumentException("pet " + cosmetic.getId() + ": ITEM_DISPLAY needs pet.display or pet.item");
        } else {
            type = EntityType.valueOf(entity);
            Class<?> cls = type.getEntityClass();
            if (cls == null || !org.bukkit.entity.LivingEntity.class.isAssignableFrom(cls) || org.bukkit.entity.Player.class.isAssignableFrom(cls)) {
                throw new IllegalArgumentException("pet " + cosmetic.getId() + ": " + entity + " is not a living mob");
            }
        }
        List<? extends ConfigurationNode> offset = pet.node("offset").childrenList();
        EffectSpec effect = EffectSpec.NONE;
        if (!cosmetic.node("effect").virtual()) effect = EffectSpec.parse(cosmetic.node("effect"));
        return new PetSpec(cosmetic.getId(), type, display,
            ItemDisplay.ItemDisplayTransform.valueOf(pet.node("transform").getString("GROUND").toUpperCase(Locale.ROOT)),
            pet.node("scale").getDouble(1.0),
            at(offset, 0, 0.8), at(offset, 1, 0.5), at(offset, 2, 0.3), pet.node("bob").getDouble(0.06),
            effect, Math.max(2, cosmetic.node("effect-every").getInt(20)));
    }

    private static double at(List<? extends ConfigurationNode> list, int index, double fallback) {
        return list.size() > index ? list.get(index).getDouble(fallback) : fallback;
    }

    private static @Nullable ItemStack displayItem(ConfigurationNode pet) {
        try {
            ConfigurationNode node = pet.node("display");
            if (node.virtual()) {
                String shortcut = pet.node("item").getString();
                if (shortcut == null) return null;
                node = YamlConfigurationLoader.builder().build().createNode();
                node.node("material").set(shortcut);
            }
            return ItemSerializer.INSTANCE.deserialize(ItemStack.class, node);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid pet display item: " + e.getMessage(), e);
        }
    }
}
