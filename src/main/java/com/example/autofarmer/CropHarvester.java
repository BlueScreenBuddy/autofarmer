package com.example.autofarmer;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Harvests the crops around a harvester block.
 *
 * Drops go straight from the crop into the output containers, so items that players dropped nearby are
 * never touched. Whatever doesn't fit is dropped where the crop was.
 *
 * Container layout (chests, trapped chests and barrels):
 *   - ABOVE        → INPUT:  spare seeds, see below.
 *   - Any SIDE     → OUTPUT: filled in the order north, south, east, west.
 *
 * Replanting uses a seed from the crop's own drops. If it dropped none, the seed comes from the input
 * container, and the crop is skipped if that has none either. With no input container it is free.
 */
public class CropHarvester {

    private static final BlockFace[] HORIZONTAL = {
            BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };

    private final Settings settings;
    private final Inventory input;
    private final List<Inventory> outputs;
    private final Function<Block, Collection<ItemStack>> dropsOf;
    /** Called with each harvested block and the block data it had before. */
    private final BiConsumer<Block, BlockData> effect;

    CropHarvester(Settings settings, Inventory input, List<Inventory> outputs,
                  Function<Block, Collection<ItemStack>> dropsOf, BiConsumer<Block, BlockData> effect) {
        this.settings = settings;
        this.input = input;
        this.outputs = outputs;
        this.dropsOf = dropsOf;
        this.effect = effect;
    }

    public static void harvestAround(Block harvester, Settings settings) {
        new CropHarvester(settings, findInput(harvester), findOutputs(harvester),
                Block::getDrops, CropHarvester::playBreakEffect).harvestArea(harvester);
    }

    void harvestArea(Block harvester) {
        World world = harvester.getWorld();
        int radius = settings.radius();
        int minY = Math.max(harvester.getY() - radius, world.getMinHeight());
        int maxY = Math.min(harvester.getY() + radius, world.getMaxHeight() - 1);

        for (int x = harvester.getX() - radius; x <= harvester.getX() + radius; x++) {
            for (int z = harvester.getZ() - radius; z <= harvester.getZ() + radius; z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    tryHarvest(world.getBlockAt(x, y, z));
                }
            }
        }
    }

    private void tryHarvest(Block block) {
        Crop crop = Crop.fromBlock(block.getType());
        if (crop == null || !settings.isEnabled(crop)) return;
        switch (crop.kind()) {
            case AGEABLE -> harvestAgeable(block, crop);
            case COLUMN  -> harvestColumn(block, crop);
            case FRUIT   -> harvestFruit(block);
        }
    }

    // -------------------------------------------------------------------------
    // Crop kinds
    // -------------------------------------------------------------------------

    private void harvestAgeable(Block block, Crop crop) {
        if (!(block.getBlockData() instanceof Ageable ageable)) return;
        if (ageable.getAge() < ageable.getMaximumAge()) return;

        List<ItemStack> drops = new ArrayList<>(dropsOf.apply(block));
        if (crop.seed() != null && !takeSeed(drops, crop.seed())
                && input != null && !consumeSeed(input, crop.seed())) return;

        // Keeps the rest of the block data, such as which way a cocoa pod faces
        ageable.setAge(crop.replantAge());
        harvest(block, ageable, drops);
    }

    /** Harvests everything above the bottom block, which stays and regrows. */
    private void harvestColumn(Block base, Crop crop) {
        if (crop.matches(base.getRelative(BlockFace.DOWN).getType())) return;

        List<Block> column = new ArrayList<>();
        Block current = base.getRelative(BlockFace.UP);
        while (crop.matches(current.getType())) {
            column.add(current);
            current = current.getRelative(BlockFace.UP);
        }
        if (column.isEmpty()) return;
        if (crop == Crop.CACTUS && current.getType() == Material.CACTUS_FLOWER) column.add(current);

        BlockData empty = (crop == Crop.KELP ? Material.WATER : Material.AIR).createBlockData();
        // From the top down, or the upper blocks would lose their support and pop off by themselves
        for (Block block : column.reversed()) harvest(block, empty, dropsOf.apply(block));
    }

    /** Harvests a pumpkin or melon only if it grew from a stem, so decorative ones are left alone. */
    private void harvestFruit(Block fruit) {
        if (hasAttachedStem(fruit)) harvest(fruit, Material.AIR.createBlockData(), dropsOf.apply(fruit));
    }

    private static boolean hasAttachedStem(Block fruit) {
        Material stemType = fruit.getType() == Material.PUMPKIN
                ? Material.ATTACHED_PUMPKIN_STEM : Material.ATTACHED_MELON_STEM;
        for (BlockFace face : HORIZONTAL) {
            Block stem = neighbourIfLoaded(fruit, face);
            if (stem != null && stem.getType() == stemType
                    && stem.getBlockData() instanceof Directional directional
                    && directional.getFacing() == face.getOppositeFace()) return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Breaking and storing
    // -------------------------------------------------------------------------

    private void harvest(Block block, BlockData replacement, Collection<ItemStack> drops) {
        BlockData old = block.getBlockData();
        block.setBlockData(replacement);
        effect.accept(block, old);

        for (ItemStack drop : drops) {
            for (ItemStack rest : store(drop)) block.getWorld().dropItemNaturally(block.getLocation(), rest);
        }
    }

    private static void playBreakEffect(Block block, BlockData old) {
        World world = block.getWorld();
        world.spawnParticle(Particle.BLOCK, block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5,
                12, 0.25, 0.25, 0.25, old);
        world.playSound(block.getLocation(), old.getSoundGroup().getBreakSound(), 0.6f, 1f);
    }

    /** Puts the stack into the first containers with room, and returns what didn't fit. */
    private Collection<ItemStack> store(ItemStack stack) {
        Collection<ItemStack> remaining = List.of(stack);
        for (Inventory output : outputs) {
            remaining = output.addItem(remaining.toArray(ItemStack[]::new)).values();
            if (remaining.isEmpty()) break;
        }
        return remaining;
    }

    /** Removes one seed from the drops. Returns false if there is none. */
    private static boolean takeSeed(List<ItemStack> drops, Material seed) {
        for (int i = 0; i < drops.size(); i++) {
            ItemStack drop = drops.get(i);
            if (drop.getType() != seed) continue;
            if (drop.getAmount() > 1) {
                ItemStack rest = drop.clone();
                rest.setAmount(drop.getAmount() - 1);
                drops.set(i, rest);
            } else {
                drops.remove(i);
            }
            return true;
        }
        return false;
    }

    private static boolean consumeSeed(Inventory inventory, Material seed) {
        int slot = inventory.first(seed);
        if (slot < 0) return false;
        ItemStack item = inventory.getItem(slot);
        if (item.getAmount() > 1) {
            item.setAmount(item.getAmount() - 1);
            inventory.setItem(slot, item);
        } else {
            inventory.setItem(slot, null);
        }
        return true;
    }

    // -------------------------------------------------------------------------
    // Containers
    // -------------------------------------------------------------------------

    public static Inventory findInput(Block harvester) {
        return containerInventory(harvester.getRelative(BlockFace.UP));
    }

    public static List<Inventory> findOutputs(Block harvester) {
        List<Inventory> found = new ArrayList<>();
        for (BlockFace face : HORIZONTAL) {
            Inventory inventory = containerInventory(neighbourIfLoaded(harvester, face));
            if (inventory != null) found.add(inventory);
        }
        return found;
    }

    private static Inventory containerInventory(Block block) {
        if (block == null) return null;
        BlockState state = block.getState();
        if (state instanceof Chest chest) return chest.getInventory();
        if (state instanceof Barrel barrel) return barrel.getInventory();
        return null;
    }

    private static Block neighbourIfLoaded(Block block, BlockFace face) {
        int x = block.getX() + face.getModX();
        int z = block.getZ() + face.getModZ();
        return block.getWorld().isChunkLoaded(x >> 4, z >> 4) ? block.getRelative(face) : null;
    }
}
