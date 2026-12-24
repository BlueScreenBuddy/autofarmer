package com.example.autofarmer;

import org.bukkit.ExplosionResult;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the whole plugin on the simulated server. */
class PluginTest {

    private ServerMock server;
    private WorldMock world;
    private AutoFarmer plugin;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        world.loadChunk(0, 0);
        plugin = MockBukkit.load(AutoFarmer.class);
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private BlockPlaceEvent place(Block block) {
        var replaced = block.getState();
        block.setType(Material.LODESTONE);
        BlockPlaceEvent event = new BlockPlaceEvent(block, replaced, block.getRelative(0, -1, 0),
                HarvesterItem.create(plugin), player, true, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    private String savedFile() throws Exception {
        return Files.readString(new File(plugin.getDataFolder(), "harvesters.yml").toPath());
    }

    private void configure(String yaml) throws Exception {
        Files.writeString(new File(plugin.getDataFolder(), "autofarmer.yml").toPath(), yaml);
        plugin.reload();
    }

    @Test
    void placingAndBreakingAreSavedImmediately() throws Exception {
        Block block = world.getBlockAt(3, 70, 3);
        place(block);
        assertTrue(savedFile().contains("world,3,70,3," + player.getUniqueId()));

        BlockBreakEvent event = new BlockBreakEvent(block, player);
        server.getPluginManager().callEvent(event);
        assertFalse(savedFile().contains("world,3,70,3"));
        assertFalse(event.isDropItems());
        assertEquals(1, world.getEntitiesByClass(Item.class).size());
    }

    @Test
    void oldConfigWithoutMessagesStillHasText() throws Exception {
        configure("harvest-radius: 6\n");
        assertEquals(6, plugin.getSettings().radius());
        assertEquals("§a[AutoFarmer] §fHarvester removed.", plugin.getSettings().message("removed"));
    }

    @Test
    void everyMessageUsedInTheCodeExists() {
        for (String key : List.of("placed", "removed", "limit-reached", "no-permission-place",
                "no-permission-break", "no-permission-command", "status-title", "status-radius", "status-next",
                "status-output-ok", "status-output-full", "status-output-none", "status-input-ok",
                "status-input-none", "received", "given", "player-not-found", "console-needs-player",
                "reloaded", "help-title", "help-give", "help-reload")) {
            assertNotEquals(key, plugin.getSettings().message(key));
        }
    }

    @Test
    void limitStopsFurtherPlacing() throws Exception {
        configure("max-harvesters-per-player: 1\n");
        assertFalse(place(world.getBlockAt(1, 70, 1)).isCancelled());
        assertTrue(place(world.getBlockAt(5, 70, 1)).isCancelled());
        assertEquals(1, plugin.getHarvesterManager().size());
    }

    @Test
    void explosionDropsTheHarvesterAndUnregistersIt() {
        Block block = world.getBlockAt(3, 70, 3);
        place(block);
        List<Block> blocks = new ArrayList<>(List.of(block));
        Block source = world.getBlockAt(4, 70, 3);
        server.getPluginManager().callEvent(new BlockExplodeEvent(
                source, source.getState(), blocks, 1f, ExplosionResult.DESTROY));

        assertTrue(blocks.isEmpty());
        assertEquals(Material.AIR, block.getType());
        assertEquals(0, plugin.getHarvesterManager().size());
        Item dropped = world.getEntitiesByClass(Item.class).iterator().next();
        assertTrue(HarvesterItem.isHarvesterItem(dropped.getItemStack(), plugin));
    }

    @Test
    void vanishedHarvesterIsForgottenWithinOneInterval() {
        Block block = world.getBlockAt(3, 70, 3);
        place(block);
        block.setType(Material.AIR);
        server.getScheduler().performTicks(1200);
        assertEquals(0, plugin.getHarvesterManager().size());
    }

    @Test
    void harvesterInAnUnloadedWorldIsKept() throws Exception {
        Files.writeString(new File(plugin.getDataFolder(), "harvesters.yml").toPath(),
                "harvesters:\n- not_loaded,1,2,3\n");
        plugin.getHarvesterManager().load();
        server.getScheduler().performTicks(1200);
        place(world.getBlockAt(3, 70, 3));
        assertTrue(savedFile().contains("not_loaded,1,2,3"));
    }

    @Test
    void customTextureChangesTheItemModel() throws Exception {
        assertFalse(HarvesterItem.create(plugin).getItemMeta().hasItemModel());
        configure("custom-texture: true\n");
        assertEquals("autofarmer:auto_harvester",
                HarvesterItem.create(plugin).getItemMeta().getItemModel().toString());
    }

    @Test
    void displayFollowsTheHarvesterAndTheSetting() throws Exception {
        configure("custom-texture: true\n");
        Block block = world.getBlockAt(3, 70, 3);
        place(block);
        server.getScheduler().performTicks(2);
        assertEquals(1, world.getEntitiesByClass(ItemDisplay.class).size());

        configure("custom-texture: false\n");
        assertEquals(0, world.getEntitiesByClass(ItemDisplay.class).size());
        configure("custom-texture: true\n");
        assertEquals(1, world.getEntitiesByClass(ItemDisplay.class).size());

        server.getPluginManager().callEvent(new BlockBreakEvent(block, player));
        assertEquals(0, world.getEntitiesByClass(ItemDisplay.class).size());
    }

    @Test
    void rightClickShowsStatus() {
        Block block = world.getBlockAt(3, 70, 3);
        place(block);
        block.getRelative(BlockFace.NORTH).setType(Material.CHEST);
        block.getRelative(BlockFace.EAST).setType(Material.BARREL);
        player.nextMessage(); // "Harvester placed!"
        server.getPluginManager().callEvent(new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND));

        assertEquals("§6§lAuto Harvester", player.nextMessage());
        assertEquals("§7Radius: §f4 blocks", player.nextMessage());
        assertTrue(player.nextMessage().startsWith("§7Next harvest: §f"));
        assertEquals("§7Output: §f2 container(s)", player.nextMessage());
        assertEquals("§7Seeds: §ffrom the harvest", player.nextMessage());
    }

    @Test
    void eachHarvesterRunsOncePerIntervalAndTheyAreSpreadOut() {
        Set<Integer> slots = new HashSet<>();
        for (int x = 0; x < 50; x++) {
            BlockPos pos = new BlockPos("world", x * 9, 64, 0);
            int runs = 0;
            for (int tick = 0; tick < 1200; tick++) {
                if (HarvesterManager.ticksUntilDue(pos, tick, 1200) == 0) {
                    runs++;
                    slots.add(tick);
                }
            }
            assertEquals(1, runs);
        }
        assertTrue(slots.size() > 40, "only " + slots.size() + " different ticks");
    }
}
