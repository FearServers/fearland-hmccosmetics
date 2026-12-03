package com.hibiscusmc.hmccosmetics.fearland.entity;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

/** Collision top of one block cell, the world function of {@code MountPhysics} and {@code PetMath}. */
public final class Collision {

    private Collision() {
    }

    /** Top of the collision shape inside the cell (0 = passable); unloaded chunks and the sky count as walls. */
    public static double height(World world, int x, int y, int z) {
        if (y < world.getMinHeight()) return 0;
        if (y >= world.getMaxHeight()) return 0;
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return 2.0;
        Block block = world.getBlockAt(x, y, z);
        if (block.isPassable()) return 0;
        double top = 0;
        for (BoundingBox box : block.getCollisionShape().getBoundingBoxes()) top = Math.max(top, box.getMaxY());
        return top;
    }
}
