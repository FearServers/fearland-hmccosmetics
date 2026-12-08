package com.hibiscusmc.hmccosmetics.fearland.effect;

import me.lojosho.hibiscuscommons.config.serializer.ItemSerializer;
import me.lojosho.shaded.configurate.BasicConfigurationNode;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Items and blocks named by the effect catalog ({@code minecraft:<id>}, {@code nexo:<id>}), resolved once and cached
 * until reload. A name that cannot be resolved is logged once and then ignored (the particle or display is skipped).
 */
public final class EffectMaterials {

    private static final Map<String, Optional<ItemStack>> ITEMS = new ConcurrentHashMap<>();
    private static final Map<String, Optional<BlockData>> BLOCKS = new ConcurrentHashMap<>();

    private EffectMaterials() {
    }

    /** A copy of the item; {@code nexo:<id>} goes through HMCC's item serializer (the same path as cosmetic items). */
    public static @Nullable ItemStack item(@NotNull String id) {
        return ITEMS.computeIfAbsent(id, EffectMaterials::resolveItem).map(ItemStack::clone).orElse(null);
    }

    public static @Nullable BlockData block(@NotNull String id) {
        return BLOCKS.computeIfAbsent(id, EffectMaterials::resolveBlock).map(BlockData::clone).orElse(null);
    }

    public static void clear() {
        ITEMS.clear();
        BLOCKS.clear();
    }

    private static Optional<ItemStack> resolveItem(String id) {
        try {
            if (id.startsWith("minecraft:") || !id.contains(":")) {
                Material material = Material.matchMaterial(id);
                if (material != null && material.isItem()) return Optional.of(new ItemStack(material));
            } else {
                BasicConfigurationNode node = BasicConfigurationNode.root();
                node.node("material").set(id);
                ItemStack item = ItemSerializer.INSTANCE.deserialize(ItemStack.class, node);
                if (item != null && !item.getType().isAir()) return Optional.of(item);
            }
        } catch (Exception | LinkageError e) {
            warn("item " + id + ": " + e.getMessage());
            return Optional.empty();
        }
        warn("unknown item " + id);
        return Optional.empty();
    }

    private static Optional<BlockData> resolveBlock(String id) {
        try {
            return Optional.of(Bukkit.createBlockData(id));
        } catch (IllegalArgumentException e) {
            warn("unknown block " + id);
            return Optional.empty();
        }
    }

    private static void warn(String message) {
        Logger.getLogger("HMCCosmetics").log(Level.WARNING, "FearLand effects: " + message);
    }
}
