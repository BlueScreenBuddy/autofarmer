package com.example.autofarmer;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * A block position that refers to its world by name, so it stays valid while that world is unloaded.
 */
public record BlockPos(String world, int x, int y, int z) {

    public static BlockPos of(Block block) {
        return new BlockPos(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    /** Returns the block, or null if its world or chunk isn't loaded. Never loads a chunk. */
    public Block blockIfLoaded() {
        World w = Bukkit.getWorld(world);
        if (w == null || !w.isChunkLoaded(x >> 4, z >> 4)) return null;
        return w.getBlockAt(x, y, z);
    }
}
