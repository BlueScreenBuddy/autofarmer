package com.example.autofarmer;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Uses one fixed drop per block and no effects, because the simulated server has neither loot tables nor sounds. */
class CropHarvesterTest {

    private ServerMock server;
    private WorldMock world;
    private Block harvester;
    private Inventory output;
    private Inventory input;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        world.loadChunk(0, 0);
        harvester = world.getBlockAt(8, 70, 8);
        harvester.setType(Material.LODESTONE);
        output = server.createInventory(null, 9);
        input = server.createInventory(null, 9);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void run(Inventory in, List<Inventory> out, String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        Settings settings = Settings.from(config, w -> fail(w));
        new CropHarvester(settings, in, out, b -> List.of(new ItemStack(dropOf(b.getType()))),
                (block, old) -> {})
                .harvestArea(harvester);
    }

    private static Material dropOf(Material block) {
        return switch (block) {
            case KELP_PLANT -> Material.KELP;
            case CARROTS -> Material.CARROT;
            case COCOA -> Material.COCOA_BEANS;
            case SWEET_BERRY_BUSH -> Material.SWEET_BERRIES;
            default -> block;
        };
    }

    private Block at(int dx, int dy, int dz, Material type) {
        Block block = world.getBlockAt(8 + dx, 70 + dy, 8 + dz);
        block.setType(type);
        return block;
    }

    private Block crop(int dx, Material type, int age) {
        Block block = at(dx, 0, 0, type);
        Ageable data = (Ageable) block.getBlockData();
        data.setAge(age);
        block.setBlockData(data);
        return block;
    }

    private static int age(Block block) {
        return ((Ageable) block.getBlockData()).getAge();
    }

    private List<Item> itemsOnGround() {
        return List.copyOf(world.getEntitiesByClass(Item.class));
    }

    @Test
    void ripeCropIsStoredAndReplanted() {
        Block ripe = crop(1, Material.CARROTS, 7);
        Block young = crop(2, Material.CARROTS, 6);
        run(null, List.of(output), "");
        assertEquals(0, age(ripe));
        assertEquals(6, age(young));
        assertTrue(output.contains(Material.CARROT, 1));
        assertFalse(output.contains(Material.CARROT, 2));
        assertTrue(itemsOnGround().isEmpty());
    }

    @Test
    void replantingUsesOneSeedAndSkipsCropsWithout() {
        Block a = crop(1, Material.CARROTS, 7);
        Block b = crop(2, Material.CARROTS, 7);
        input.addItem(new ItemStack(Material.CARROT, 1));
        run(input, List.of(output), "");
        assertEquals(7, age(a) + age(b), "exactly one of the two should be harvested");
        assertTrue(input.isEmpty());
    }

    @Test
    void berryBushGoesBackToAgeOneWithoutASeed() {
        Block bush = crop(1, Material.SWEET_BERRY_BUSH, 3);
        run(input, List.of(output), "");
        assertEquals(1, age(bush));
        assertTrue(output.contains(Material.SWEET_BERRIES));
    }

    @Test
    void cocoaKeepsItsFacing() {
        Block pod = at(1, 0, 0, Material.COCOA);
        BlockData data = pod.getBlockData();
        ((Directional) data).setFacing(BlockFace.EAST);
        ((Ageable) data).setAge(2);
        pod.setBlockData(data);
        run(null, List.of(output), "");
        assertEquals(0, age(pod));
        assertEquals(BlockFace.EAST, ((Directional) pod.getBlockData()).getFacing());
    }

    @Test
    void columnKeepsItsBase() {
        for (int y = 0; y < 3; y++) at(1, y, 0, Material.SUGAR_CANE);
        run(null, List.of(output), "");
        assertEquals(Material.SUGAR_CANE, world.getBlockAt(9, 70, 8).getType());
        assertEquals(Material.AIR, world.getBlockAt(9, 71, 8).getType());
        assertEquals(Material.AIR, world.getBlockAt(9, 72, 8).getType());
        assertTrue(output.contains(Material.SUGAR_CANE, 2));
        assertFalse(output.contains(Material.SUGAR_CANE, 3));
    }

    @Test
    void harvestedKelpLeavesWater() {
        at(1, 0, 0, Material.KELP_PLANT);
        at(1, 1, 0, Material.KELP_PLANT);
        at(1, 2, 0, Material.KELP);
        run(null, List.of(output), "");
        assertEquals(Material.KELP_PLANT, world.getBlockAt(9, 70, 8).getType());
        assertEquals(Material.WATER, world.getBlockAt(9, 71, 8).getType());
        assertEquals(Material.WATER, world.getBlockAt(9, 72, 8).getType());
        assertTrue(output.contains(Material.KELP, 2));
    }

    @Test
    void cactusFlowerIsCollectedWithTheCactus() {
        at(1, 0, 0, Material.CACTUS);
        at(1, 1, 0, Material.CACTUS);
        at(1, 2, 0, Material.CACTUS_FLOWER);
        run(null, List.of(output), "");
        assertEquals(Material.AIR, world.getBlockAt(9, 72, 8).getType());
        assertTrue(output.contains(Material.CACTUS_FLOWER));
        assertTrue(output.contains(Material.CACTUS));
    }

    @Test
    void onlyFruitOnAStemIsHarvested() {
        Block decorative = at(-2, 0, 0, Material.PUMPKIN);
        Block grown = at(2, 0, 0, Material.PUMPKIN);
        Block stem = at(2, 0, 1, Material.ATTACHED_PUMPKIN_STEM);
        Directional facing = (Directional) stem.getBlockData();
        facing.setFacing(BlockFace.NORTH);
        stem.setBlockData(facing);
        // Next to the stem, but not the pumpkin it is attached to
        Block neighbour = at(3, 0, 1, Material.PUMPKIN);

        run(null, List.of(output), "");
        assertEquals(Material.AIR, grown.getType());
        assertEquals(Material.PUMPKIN, decorative.getType());
        assertEquals(Material.PUMPKIN, neighbour.getType());
    }

    @Test
    void droppedPlayerItemsAreLeftAlone() {
        world.dropItem(new Location(world, 9, 70, 9), new ItemStack(Material.DIAMOND_SWORD));
        crop(1, Material.CARROTS, 7);
        run(null, List.of(output), "");
        assertEquals(1, itemsOnGround().size());
        assertFalse(output.contains(Material.DIAMOND_SWORD));
    }

    @Test
    void fullContainerSpillsIntoTheNextThenTheGround() {
        for (int i = 0; i < 9; i++) output.setItem(i, new ItemStack(Material.STONE, 64));
        Inventory second = server.createInventory(null, 9);
        crop(1, Material.CARROTS, 7);
        run(null, List.of(output, second), "");
        assertTrue(second.contains(Material.CARROT));

        crop(1, Material.CARROTS, 7);
        run(null, List.of(output), "");
        assertEquals(Material.CARROT, itemsOnGround().getFirst().getItemStack().getType());
    }

    @Test
    void disabledCropIsSkipped() {
        Block ripe = crop(1, Material.CARROTS, 7);
        run(null, List.of(output), "crops:\n  carrots: false");
        assertEquals(7, age(ripe));
    }

    @Test
    void unloadedChunksAreNeitherHarvestedNorLoaded() {
        harvester = world.getBlockAt(15, 70, 8);
        Block ripe = crop(9, Material.CARROTS, 7); // x = 17, in the next chunk
        world.unloadChunk(1, 0);
        run(null, List.of(output), "");
        assertFalse(world.isChunkLoaded(1, 0));
        world.loadChunk(1, 0);
        assertEquals(7, age(ripe));
    }

    @Test
    void cropsOutsideTheRadiusAreSkipped() {
        Block ripe = crop(5, Material.CARROTS, 7);
        run(null, List.of(output), "");
        assertEquals(7, age(ripe));
    }
}
