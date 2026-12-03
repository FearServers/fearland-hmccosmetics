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

import java.util.Locale;

/**
 * <pre>
 * pet:
 *   entity: SLIME | ALLAY | VEX | BAT | ... | ITEM_DISPLAY | MODEL
 *   model: fearland_horn_mount                   # MODEL: ModelEngine blueprint (the complete animated model)
 *   animations: {idle: ., walk: ., run: .}       # MODEL, chosen by the pet's own speed
 *   animation-speed: {walk: 0.14, run: 0.29}     # ground speed (blocks/tick) at which the clips were authored
 *   display: {material: PAPER, model-data: 3}    # ITEM_DISPLAY only; same format as cosmetic items (nexo:id works)
 *   item: nexo:pet_fox                           # shortcut for display.material
 *   transform: GROUND                            # ItemDisplay transform
 *   scale: 0.6                                   # Attribute SCALE for mobs, display scale, model scale for MODEL
 *   hover: 0.0                                   # height above the ground (flying pets); 0 = on the ground
 *   bob: 0.08                                    # vertical bob amplitude (flying pets)
 *   hop: 0.0                                     # hop height while moving (slime)
 *   follow: {stop: 1.8, resume: 3.0, walk: 0.12, run: 0.28, run-distance: 6, teleport: 24}
 * effect: {...}                                  # optional EffectSpec, played at the pet
 * effect-every: 20                               # ticks between effects
 * </pre>
 */
public record PetSpec(@NotNull String cosmeticId, @Nullable EntityType type, @Nullable ItemStack display,
                      @NotNull ItemDisplay.ItemDisplayTransform transform, double scale, @Nullable String model,
                      @Nullable String idle, @Nullable String walk, @Nullable String run, double walkRef, double runRef,
                      double hover, double bob, double hop, @NotNull PetMath.Gait gait,
                      @NotNull EffectSpec effect, int effectEvery) {

    public boolean isModel() {
        return model != null;
    }

    public boolean isDisplay() {
        return type == null && model == null;
    }

    public static @NotNull PetSpec parse(@NotNull FearlandCosmetic cosmetic) {
        ConfigurationNode pet = cosmetic.node("pet");
        String entity = pet.node("entity").getString("ITEM_DISPLAY").toUpperCase(Locale.ROOT);
        EntityType type = null;
        ItemStack display = null;
        String model = null;
        if (entity.equals("MODEL")) {
            model = pet.node("model").getString();
            if (model == null) throw new IllegalArgumentException("pet " + cosmetic.getId() + ": MODEL needs pet.model");
        } else if (entity.equals("ITEM_DISPLAY")) {
            display = displayItem(pet);
            if (display == null) throw new IllegalArgumentException("pet " + cosmetic.getId() + ": ITEM_DISPLAY needs pet.display or pet.item");
        } else {
            type = EntityType.valueOf(entity);
            Class<?> cls = type.getEntityClass();
            if (cls == null || !org.bukkit.entity.LivingEntity.class.isAssignableFrom(cls) || org.bukkit.entity.Player.class.isAssignableFrom(cls)) {
                throw new IllegalArgumentException("pet " + cosmetic.getId() + ": " + entity + " is not a living mob");
            }
        }
        EffectSpec effect = EffectSpec.NONE;
        if (!cosmetic.node("effect").virtual()) effect = EffectSpec.parse(cosmetic.node("effect"));
        ConfigurationNode follow = pet.node("follow");
        double stop = follow.node("stop").getDouble(1.8);
        PetMath.Gait gait = new PetMath.Gait(stop, Math.max(stop + 0.5, follow.node("resume").getDouble(3.0)),
            follow.node("walk").getDouble(0.12), Math.min(follow.node("run").getDouble(0.28), 0.4),
            follow.node("run-distance").getDouble(6.0), follow.node("teleport").getDouble(24.0));
        return new PetSpec(cosmetic.getId(), type, display,
            ItemDisplay.ItemDisplayTransform.valueOf(pet.node("transform").getString("GROUND").toUpperCase(Locale.ROOT)),
            pet.node("scale").getDouble(1.0), model,
            pet.node("animations", "idle").getString(), pet.node("animations", "walk").getString(), pet.node("animations", "run").getString(),
            pet.node("animation-speed", "walk").getDouble(0), pet.node("animation-speed", "run").getDouble(0),
            pet.node("hover").getDouble(0), pet.node("bob").getDouble(0), pet.node("hop").getDouble(0), gait,
            effect, Math.max(2, cosmetic.node("effect-every").getInt(20)));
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
