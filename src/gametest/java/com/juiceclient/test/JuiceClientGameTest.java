package com.juiceclient.test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.terraformersmc.modmenu.gui.ModsScreen;
import org.lwjgl.glfw.GLFW;

import net.minecraft.world.level.material.FogType;
import net.minecraft.client.renderer.fog.environment.DarknessFogEnvironment;
import net.minecraft.client.renderer.fog.environment.BlindnessFogEnvironment;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import com.juiceclient.Trajectory;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import com.juiceclient.AutoDrop;
import com.juiceclient.AutoDropMode;
import com.juiceclient.AutoTotem;
import com.juiceclient.InventoryClicks;
import com.juiceclient.BaseRule;
import com.juiceclient.DroppedItems;
import com.juiceclient.AutoEat;
import com.juiceclient.FreeLook;
import com.juiceclient.FullBright;
import com.juiceclient.HeldUse;
import com.juiceclient.PlayerAlerts;
import com.juiceclient.SectionToggle;
import com.juiceclient.PutAllFilter;
import com.juiceclient.PutAllItemsScreen;
import com.juiceclient.QuickUseAction;
import com.juiceclient.ItemGroup;
import com.juiceclient.SortGroupsScreen;
import com.juiceclient.SortMode;
import com.juiceclient.SortPriority;
import com.juiceclient.SortPriorityScreen;
import com.juiceclient.Sorter;
import com.juiceclient.TakeAll;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import com.juiceclient.SmartTool;
import com.juiceclient.ItemMode;
import com.juiceclient.MobWarning;
import com.juiceclient.ModuleSplash;
import com.juiceclient.JuiceClient;
import com.juiceclient.LavaGuard;
import com.juiceclient.MobTracerScreen;
import net.minecraft.world.item.ItemStack;
import com.juiceclient.HotbarSlotKind;
import com.juiceclient.HotbarFillScreen;
import com.juiceclient.HotbarFill;
import com.juiceclient.JuiceClientConfig;
import com.juiceclient.SettingsTransfer;
import com.juiceclient.JuiceClientConfigScreen;
import com.juiceclient.JuiceClientExcludedBlocksScreen;
import com.juiceclient.JuiceClientModMenu;
import com.juiceclient.JuiceClientMobsScreen;
import com.juiceclient.JuiceClientRenderer;
import com.juiceclient.JuiceClientRuleBlocksScreen;
import com.juiceclient.JuiceClientRuleEntitiesScreen;
import com.juiceclient.JuiceClientRuleScreen;
import com.juiceclient.JuiceClientRulesScreen;
import com.juiceclient.BaseTracker;
import com.juiceclient.TracerMode;
import com.juiceclient.XRay;
import com.juiceclient.JuiceClientXRayBlocksScreen;

public class JuiceClientGameTest implements FabricClientGameTest {
	private static final int TIMEOUT_TICKS = 200;
	private static final BlockPos ENCLOSED_TORCH = new BlockPos(56, 100, 8);
	private static final BlockPos FAR_TORCH = new BlockPos(72, 100, 24);
	private static final BlockPos BEHIND_TORCH = new BlockPos(-24, 100, -8);
	private static final BlockPos MARKER = new BlockPos(24, 100, 72);

	/**
	 * Test groups to run, from {@code gradlew runClientGameTest -Ptests=autoEat,modMenu}: each word picks the groups
	 * whose names hold it, ignoring case. Empty runs everything. Some groups lean on earlier ones, such as the
	 * screenshots on the scene built before them, so pick those together.
	 */
	private static final List<String> FILTER = java.util.Arrays.stream(System.getProperty("juiceclient.tests", "").split(","))
			.map(word -> word.trim().toLowerCase(java.util.Locale.ROOT)).filter(word -> !word.isEmpty()).toList();
	private static final Set<String> USED_FILTER_WORDS = new java.util.HashSet<>();
	private static final List<String> WORLD_TESTS = List.of("AutoClutch", "BlockUpdates", "ChunkReload", "ExcludedBlocksScreen", "BaseRules", "RuleLabels", "HostileMobs", "EntityRules", "ModuleSplash", "XRay", "FullBright", "MobWarning", "PiglinWarning", "DroppedItems", "SmartTool", "LavaGuard", "FallGuard", "HotbarFill", "MobTracers", "AutoEat", "QuickUse", "AutoTotem", "AutoArmor", "AutoDrop", "AutoDropKeepStack", "AntiDrop", "AutoWeapon", "SettingsTransfer", "FoodResupply", "NameTags", "TakeAll", "Sort", "Trajectory", "BossBarStack", "ArmorStatus", "EnchantDescriptions", "MapPreview", "CustomRule", "BasePriority", "RuleScreens", "surveyStructures", "buildScene", "TracerModes", "ItemLabelDistance", "takeScreenshots", "takeBusynessScreenshot", "ToggleKey", "FreeLook", "LogoutSpots", "EnemyInfo", "ElytraSwap", "AutoSwim", "AutoClicker", "Zoom", "ChatFilter", "SettingsKeys", "SoundMute", "TrapEsp", "AreaSave", "ChatKeys", "AutoLogout");

	private static boolean selected(String name) {
		if (FILTER.isEmpty()) {
			return true;
		}

		boolean selected = false;

		for (String word : FILTER) {
			if (name.toLowerCase(java.util.Locale.ROOT).contains(word)) {
				USED_FILTER_WORDS.add(word);
				selected = true;
			}
		}

		return selected;
	}

	private static boolean anySelected(List<String> names) {
		return FILTER.isEmpty() || names.stream().anyMatch(name -> FILTER.stream().anyMatch(word -> name.toLowerCase(java.util.Locale.ROOT).contains(word)));
	}

	private static void run(String name, Runnable test) {
		if (selected(name)) {
			JuiceClient.LOGGER.info("Running test group {}", name);
			test.run();
		}
	}

	/** A word that picked nothing is most likely a typo, which shouldn't pass as a run with nothing failing. */
	private static void checkFilterUsed() {
		List<String> unused = FILTER.stream().filter(word -> !USED_FILTER_WORDS.contains(word)).toList();
		check(unused.isEmpty(), "No test group matches " + unused);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		run("logLightEmittingBlocks", () -> logLightEmittingBlocks());
		run("ColorValidation", () -> testColorValidation());
		run("PlayerAlerts", () -> testPlayerAlerts());
		run("SectionToggles", () -> testSectionToggles(context));
		run("BlockHighlightFade", () -> testBlockHighlightFade());
		run("BusynessGradient", () -> testBusynessGradient());
		run("ConfigStorage", () -> testConfigStorage());
		run("ModMenu", () -> testModMenu(context));
		run("PutAllItemsFromTitleScreen", () -> testPutAllItemsFromTitleScreen(context));
		run("SetAllFound", () -> testSetAllFound(context));

		// A word that matched nothing yet is for a test in the world, even one missing from the list.
		if (!anySelected(WORLD_TESTS) && USED_FILTER_WORDS.containsAll(FILTER)) {
			checkFilterUsed();
			return;
		}

		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			TestServerContext server = singleplayer.getServer();
			TestServerConnection connection = singleplayer.getConnection();

			server.runCommand("gamemode spectator @a");
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("tp @a 8.5 100 8.5 -90 0");
			connection.waitForChunksDownload();

			// Joining a world with the mod on lists what's on.
			context.waitFor(client -> JuiceClient.SPLASH.isShowing(), TIMEOUT_TICKS);
			context.takeScreenshot("juiceclient_module_splash_join");

			run("BlockUpdates", () -> testBlockUpdates(context, server));
			run("ChunkReload", () -> testChunkReload(context, server, connection));
			run("ExcludedBlocksScreen", () -> testExcludedBlocksScreen(context, server));
			run("BaseRules", () -> testBaseRules(context, server));
			run("RuleLabels", () -> testRuleLabels(context, server, connection));
			run("HostileMobs", () -> testHostileMobs(context, server, connection));
			run("EntityRules", () -> testEntityRules(context, server, connection));
			run("ModuleSplash", () -> testModuleSplash(context));
			run("XRay", () -> testXRay(context, server, connection));
			run("FullBright", () -> testFullBright(context, server, connection));
			run("MobWarning", () -> testMobWarning(context, server));
			run("PiglinWarning", () -> testPiglinWarning(context, server));
			run("DroppedItems", () -> testDroppedItems(context, server));
			run("SmartTool", () -> testSmartTool(context, server));
			run("LavaGuard", () -> testLavaGuard(context, server));
			run("FallGuard", () -> testFallGuard(context, server));
			run("HotbarFill", () -> testHotbarFill(context, server));
			run("MobTracers", () -> testMobTracers(context, server, connection));
			run("AutoEat", () -> testAutoEat(context, server));
			run("AutoEatMobs", () -> testAutoEatMobs(context, server));
			run("AutoGap", () -> testAutoGap(context, server));
			run("QuickUse", () -> testQuickUse(context, server));
			run("AutoTotem", () -> testAutoTotem(context, server));
			run("AutoArmor", () -> testAutoArmor(context, server));
			run("AutoDrop", () -> testAutoDrop(context, server));
			run("AutoDropKeepStack", () -> testAutoDropKeepStack(context, server));
			run("AntiDrop", () -> testAntiDrop(context, server));
			run("AutoWeapon", () -> testAutoWeapon(context, server));
			run("SettingsTransfer", () -> testSettingsTransfer(context));
			run("FoodResupply", () -> testFoodResupply(context, server));
			run("NameTags", () -> testNameTags(context, server));
			run("TakeAll", () -> testTakeAll(context, server));
			run("Sort", () -> testSort(context, server));
			run("Trajectory", () -> testTrajectory(context, server));
			run("AutoClutch", () -> testAutoClutch(context, server));
			run("BossBarStack", () -> testBossBarStack(context, server));
			run("ArmorStatus", () -> testArmorStatus(context, server));
			run("EnchantDescriptions", () -> testEnchantDescriptions(context));
			run("MapPreview", () -> testMapPreview(context, server));
			run("CustomRule", () -> testCustomRule(context, server));
			run("BasePriority", () -> testBasePriority(context, server));
			run("RuleScreens", () -> testRuleScreens(context));
			run("surveyStructures", () -> surveyStructures(context, server, connection));
			run("buildScene", () -> buildScene(context, server));
			run("TracerModes", () -> testTracerModes(context, server));
			run("ItemLabelDistance", () -> testItemLabelDistance());
			run("takeScreenshots", () -> takeScreenshots(context, server, connection));
			run("takeBusynessScreenshot", () -> takeBusynessScreenshot(context, server, connection));
			run("LogoutSpots", () -> testLogoutSpots());
			run("EnemyInfo", () -> testEnemyInfo(context, server));
			run("ElytraSwap", () -> testElytraSwap(context, server));
			run("AutoSwim", () -> testAutoSwim(context, server));
			run("AutoClicker", () -> testAutoClicker(context, server));
			run("Zoom", () -> testZoom(context, server));
			run("ChatFilter", () -> testChatFilter(context));
			run("SettingsKeys", () -> testSettingsKeys(context));
			run("SoundMute", () -> testSoundMute(context, server));
			run("TrapEsp", () -> testTrapEsp(context, server));
			run("AreaSave", () -> testAreaSave(context, server));
			run("ChatKeys", () -> testChatKeys(context, server));
			run("ToggleKey", () -> testToggleKey(context));
			run("FreeLook", () -> testFreeLook(context, server, connection));
		}

		context.waitFor(client -> !FreeLook.isActive(), TIMEOUT_TICKS);

		context.waitFor(client -> JuiceClient.TRACKER.chunkCount() == 0, TIMEOUT_TICKS);
		run("AutoLogout", () -> testAutoLogout(context));
		checkFilterUsed();
	}

	private static void logLightEmittingBlocks() {
		List<String> tracked = new ArrayList<>();
		List<String> excluded = new ArrayList<>();

		for (Block block : BuiltInRegistries.BLOCK) {
			boolean emits = false;
			boolean isTracked = false;

			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				emits |= state.getLightEmission() > 0;
				isTracked |= JuiceClient.CONFIG.isTracked(state);
			}

			if (emits) {
				(isTracked ? tracked : excluded).add(BuiltInRegistries.BLOCK.getKey(block).getPath());
			}
		}

		JuiceClient.LOGGER.info("Tracked light blocks ({}): {}", tracked.size(), tracked);
		JuiceClient.LOGGER.info("Excluded light blocks ({}): {}", excluded.size(), excluded);
	}

	private static void testBlockUpdates(ClientGameTestContext context, TestServerContext server) {
		BlockPos pos = new BlockPos(24, 100, 8);
		server.runCommand("setblock 24 99 8 minecraft:stone");

		server.runCommand("setblock 24 100 8 minecraft:torch");
		awaitSource(context, pos, true);
		server.runCommand("setblock 24 100 8 minecraft:air");
		awaitSource(context, pos, false);

		// Light level depends on the state: a lit lamp counts, an unlit one doesn't.
		server.runCommand("setblock 24 100 8 minecraft:redstone_lamp[lit=true]");
		awaitSource(context, pos, true);
		server.runCommand("setblock 24 100 8 minecraft:redstone_lamp[lit=false]");
		awaitSource(context, pos, false);

		// Naturally generating light sources are never tracked. The marker proves their updates have arrived.
		server.runCommand("setblock 24 101 24 minecraft:glowstone");
		server.runCommand("setblock 24 101 25 minecraft:lava");
		server.runCommand("setblock 24 101 26 minecraft:magma_block");
		server.runCommand("setblock 24 99 72 minecraft:stone");
		server.runCommand("setblock 24 100 72 minecraft:torch");
		awaitSource(context, MARKER, true);
		assertNotSource(context, new BlockPos(24, 101, 24));
		assertNotSource(context, new BlockPos(24, 101, 25));
		assertNotSource(context, new BlockPos(24, 101, 26));
		server.runCommand("setblock 24 100 72 minecraft:air");
		awaitSource(context, MARKER, false);

		server.runCommand("setblock 24 101 24 minecraft:air");
		server.runCommand("setblock 24 101 25 minecraft:air");
		server.runCommand("setblock 24 101 26 minecraft:air");
	}

	private static void testChunkReload(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		BlockPos pos = new BlockPos(24, 100, 8);
		server.runCommand("setblock 24 100 8 minecraft:torch");
		awaitSource(context, pos, true);

		server.runCommand("tp @a 5000 100 5000");
		awaitSource(context, pos, false);
		connection.waitForChunksDownload();

		// Coming back, the torch can only be found by the scan of the received chunk.
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		awaitSource(context, pos, true);
		connection.waitForChunksDownload();

		server.runCommand("setblock 24 100 8 minecraft:air");
		awaitSource(context, pos, false);
	}

	private static void testBaseRules(ClientGameTestContext context, TestServerContext server) {
		// All in one chunk, with a sponge elsewhere as proof that earlier block updates have arrived.
		BaseRule marker = new BaseRule("Marker", List.of("minecraft:sponge"), 1, 1);
		BaseRule chests = new BaseRule("Chests", List.of("minecraft:chest"), 2, 1);
		BaseRule combo = new BaseRule("Combo", List.of("minecraft:furnace", "minecraft:crafting_table", "minecraft:torch", "minecraft:wall_torch"), 1, 2);
		BaseRule light = BaseRule.lightSources();
		setRules(context, marker, chests, combo, light);
		light.enabled = false;
		applyRules(context);
		server.runCommand("fill 32 99 32 47 99 47 minecraft:stone");

		// A minimum count: one chest isn't enough, and the second lights up both.
		BlockPos chest1 = new BlockPos(34, 100, 34);
		BlockPos chest2 = new BlockPos(38, 100, 34);
		server.runCommand("setblock 34 100 34 minecraft:chest");
		sync(context, server, marker);
		assertNotSource(context, chest1);
		server.runCommand("setblock 38 100 34 minecraft:chest");
		awaitSource(context, chest1, true);
		awaitSource(context, chest2, true);
		server.runCommand("setblock 38 100 34 minecraft:air");
		awaitSource(context, chest1, false);

		// A combination: two of one type aren't enough, and a second type completes it.
		BlockPos furnace1 = new BlockPos(34, 100, 38);
		BlockPos furnace2 = new BlockPos(36, 100, 38);
		BlockPos table = new BlockPos(38, 100, 38);
		server.runCommand("setblock 34 100 38 minecraft:furnace");
		server.runCommand("setblock 36 100 38 minecraft:furnace");
		sync(context, server, marker);
		assertNotSource(context, furnace1);
		server.runCommand("setblock 38 100 38 minecraft:crafting_table");
		awaitSource(context, furnace1, true);
		awaitSource(context, furnace2, true);
		awaitSource(context, table, true);
		// Only the matching rule's blocks count, so the lone chest still isn't a target.
		assertNotSource(context, chest1);
		check(highlightedBlocks(context, 2, 2) == 3, "Combo should light up 3 blocks: " + highlightedBlocks(context, 2, 2));

		// Two rules matching together add up.
		server.runCommand("setblock 38 100 34 minecraft:chest");
		awaitSource(context, chest1, true);
		check(highlightedBlocks(context, 2, 2) == 5, "Both rules should count: " + highlightedBlocks(context, 2, 2));

		// Up close a chest in plain view fades out, but one behind a wall stays highlighted.
		Vec3 nearChest = new Vec3(34.5, 100.5, 30.5);
		check(context.computeOnClient(client -> JuiceClientRenderer.isInSight(client.level, chest1.asLong(), nearChest)), "Chest in the open should be in sight");
		server.runCommand("fill 32 99 32 40 102 32 minecraft:stone");
		sync(context, server, marker);
		check(!context.computeOnClient(client -> JuiceClientRenderer.isInSight(client.level, chest1.asLong(), nearChest)), "Chest behind a wall should be out of sight");
		server.runCommand("fill 32 99 32 40 102 32 minecraft:air");
		server.runCommand("fill 32 99 32 47 99 32 minecraft:stone");
		sync(context, server, marker);
		check(context.computeOnClient(client -> JuiceClientRenderer.isInSight(client.level, chest1.asLong(), nearChest)), "Chest should be in sight again");

		// Switching a rule off applies through a rescan.
		context.runOnClient(client -> combo.enabled = false);
		applyRules(context);
		awaitSource(context, furnace1, false);
		check(highlightedBlocks(context, 2, 2) == 2, "Disabled rule still counted: " + highlightedBlocks(context, 2, 2));
		context.runOnClient(client -> {
			combo.enabled = true;
			chests.enabled = false;
		});
		applyRules(context);
		awaitSource(context, furnace1, true);
		awaitSource(context, chest1, false);
		context.runOnClient(client -> chests.enabled = true);
		applyRules(context);
		server.runCommand("fill 32 100 32 47 101 47 minecraft:air");
		sync(context, server, marker);
		check(highlightedBlocks(context, 2, 2) == 0, "Cleared chunk still highlighted");

		// A torch and a wall torch share a name, so together they're one type and the combo doesn't match.
		BlockPos torch = new BlockPos(34, 100, 34);
		server.runCommand("setblock 34 100 34 minecraft:torch");
		server.runCommand("setblock 36 100 36 minecraft:stone");
		server.runCommand("setblock 37 100 36 minecraft:wall_torch[facing=east]");
		sync(context, server, marker);
		assertNotSource(context, torch);
		server.runCommand("fill 32 100 32 47 100 47 minecraft:air");

		// Light sources are a rule like any other, and still depend on the state.
		BlockPos lamp = new BlockPos(40, 100, 40);
		context.runOnClient(client -> light.enabled = true);
		applyRules(context);
		server.runCommand("setblock 40 100 40 minecraft:redstone_lamp[lit=false]");
		sync(context, server, marker);
		assertNotSource(context, lamp);
		server.runCommand("setblock 40 100 40 minecraft:redstone_lamp[lit=true]");
		awaitSource(context, lamp, true);
		context.runOnClient(client -> light.enabled = false);
		applyRules(context);
		awaitSource(context, lamp, false);
		server.runCommand("setblock 40 100 40 minecraft:air");

		// A rule on a common block stays within the cap, through both block updates and scans.
		BaseRule stone = new BaseRule("Stone", List.of("minecraft:stone"), 1, 1);
		context.runOnClient(client -> JuiceClient.CONFIG.rules.add(stone));
		applyRules(context);
		server.runCommand("fill 80 100 80 95 104 95 minecraft:stone");
		context.waitFor(client -> highlightedBlocksNow(5, 5) == BaseTracker.MAX_FOUND_PER_CHUNK, TIMEOUT_TICKS);
		context.waitTicks(10);
		check(highlightedBlocks(context, 5, 5) == BaseTracker.MAX_FOUND_PER_CHUNK, "Block updates passed the cap");
		context.runOnClient(client -> JuiceClient.rescanLoadedChunks());
		check(highlightedBlocks(context, 5, 5) == BaseTracker.MAX_FOUND_PER_CHUNK, "A scan passed the cap");
		server.runCommand("fill 80 100 80 95 104 95 minecraft:air");
		server.runCommand("fill 32 99 32 47 99 47 minecraft:air");
		server.runCommand("setblock 24 100 72 minecraft:air");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.resetRules();
			JuiceClient.applyRuleChanges();
		});
	}

	private static void testHostileMobs(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		check(context.computeOnClient(client -> !JuiceClient.CONFIG.showHostileMobs), "Hostile mob highlights should start off");
		server.runCommand("difficulty normal");

		// Behind a wall, with no base anywhere near, to show mobs don't depend on a highlight being drawn.
		server.runCommand("fill 13 97 2 13 104 15 minecraft:stone");
		server.runCommand("summon minecraft:zombie 16.5 99 6.5 {NoAI:1b}");
		server.runCommand("summon minecraft:slime 16.5 99 11.5 {NoAI:1b,Size:1}");
		server.runCommand("summon minecraft:cow 16.5 99 3.5 {NoAI:1b}");
		server.runCommand("summon minecraft:wolf 16.5 99 14.5 {NoAI:1b}");
		connection.waitForChunksRender();

		Vec3 camera = new Vec3(8.5, 100, 8.5);
		context.waitFor(client -> JuiceClientRenderer.nearestMobs(client.level, JuiceClient.CONFIG, camera, 0F, 1000).size() == 2, TIMEOUT_TICKS);
		List<AABB> mobs = context.computeOnClient(client -> JuiceClientRenderer.nearestMobs(client.level, JuiceClient.CONFIG, camera, 1F, 1000));
		check(mobs.stream().anyMatch(mob -> mob.contains(16.5, 100, 6.5)), "The zombie's box isn't where the zombie is: " + mobs);
		check(mobs.stream().anyMatch(mob -> mob.contains(16.5, 99.2, 11.5)), "The slime's box isn't where the slime is: " + mobs);
		List<AABB> capped = context.computeOnClient(client -> JuiceClientRenderer.nearestMobs(client.level, JuiceClient.CONFIG, new Vec3(16.5, 100, 12), 1F, 1));
		check(capped.size() == 1 && capped.getFirst().contains(16.5, 99.2, 11.5), "The cap should keep the nearest mob: " + capped);

		// The default list has to be every hostile mob and nothing else, and the screen every mob and nothing else.
		context.runOnClient(client -> {
			List<String> wrongDefault = new ArrayList<>();
			List<String> wrongChoice = new ArrayList<>();
			List<EntityType<?>> choices = JuiceClientMobsScreen.mobTypes();

			for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
				Entity entity = type.create(client.level, EntitySpawnReason.LOAD);

				if (entity == null) {
					continue;
				}

				if (entity instanceof Enemy != JuiceClient.CONFIG.isMobHighlighted(type)) {
					wrongDefault.add(type.toShortString());
				}

				if (entity instanceof Mob != choices.contains(type)) {
					wrongChoice.add(type.toShortString());
				}
			}

			check(wrongDefault.isEmpty(), "Wrong default for: " + wrongDefault);
			check(wrongChoice.isEmpty(), "Wrongly offered or left out: " + wrongChoice);
		});

		// Taking a mob off and putting another on, through the screen.
		context.setScreen(() -> new JuiceClientMobsScreen(null));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_mobs");
		context.getInput().typeChars("Zombie");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_mobs_search");
		context.setScreen(() -> null);
		context.setScreen(() -> new JuiceClientMobsScreen(null));
		context.waitTicks(5);
		context.getInput().typeChars("Slime");
		context.waitTicks(5);
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> !JuiceClient.CONFIG.isMobHighlighted(EntityTypes.SLIME), TIMEOUT_TICKS);
		context.setScreen(() -> null);
		context.setScreen(() -> new JuiceClientMobsScreen(null));
		context.waitTicks(5);
		context.getInput().typeChars("Cow");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_mobs_cow");
		context.setScreen(() -> null);
		context.runOnClient(client -> JuiceClient.CONFIG.setMobHighlighted(EntityTypes.COW, true));
		List<AABB> edited = context.computeOnClient(client -> JuiceClientRenderer.nearestMobs(client.level, JuiceClient.CONFIG, camera, 1F, 1000));
		check(edited.size() == 2 && edited.stream().anyMatch(mob -> mob.contains(16.5, 99.5, 3.5)) && edited.stream().noneMatch(mob -> mob.contains(16.5, 99.2, 11.5)), "List changes didn't apply: " + edited);
		context.runOnClient(client -> JuiceClient.CONFIG.showHostileMobs = true);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_mobs_edited");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.showHostileMobs = false;
			JuiceClient.CONFIG.resetMobs();
		});
		check(context.computeOnClient(client -> JuiceClient.CONFIG.isMobHighlighted(EntityTypes.SLIME) && !JuiceClient.CONFIG.isMobHighlighted(EntityTypes.COW)), "Reset didn't restore the default list");

		context.waitTicks(5);
		context.takeScreenshot("juiceclient_hostile_mobs_off");
		context.runOnClient(client -> JuiceClient.CONFIG.showHostileMobs = true);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_hostile_mobs");
		// Outlined as glowing, following the mob's shape: the zombie is, the cow isn't, and turning highlights off ends it.
		check(context.computeOnClient(client -> {
			Entity zombie = null;
			Entity cow = null;

			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity.getType() == EntityTypes.ZOMBIE) {
					zombie = entity;
				} else if (entity.getType() == EntityTypes.COW) {
					cow = entity;
				}
			}

			return zombie != null && cow != null && client.shouldEntityAppearGlowing(zombie) && !client.shouldEntityAppearGlowing(cow);
		}), "The zombie should be outlined and the cow not");
		context.runOnClient(client -> JuiceClient.CONFIG.showHostileMobs = false);
		check(context.computeOnClient(client -> java.util.stream.StreamSupport.stream(client.level.entitiesForRendering().spliterator(), false)
				.noneMatch(entity -> entity.getType() == EntityTypes.ZOMBIE && client.shouldEntityAppearGlowing(entity))), "With mob highlights off, no outline");
		context.runOnClient(client -> JuiceClient.CONFIG.showHostileMobs = false);

		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill 13 97 2 13 104 15 minecraft:air");
		context.waitFor(client -> JuiceClientRenderer.nearestMobs(client.level, JuiceClient.CONFIG, camera, 0F, 1000).isEmpty(), TIMEOUT_TICKS);
	}

	private static void testEntityRules(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		// The default rules: two armor stands, a named pig and a tamed horse, each in a chunk of its own.
		server.runCommand("summon minecraft:armor_stand 20.5 100 4.5 {NoGravity:1b}");
		context.waitTicks(25);
		check(context.computeOnClient(client -> highlight(1, 0)) == null, "One armor stand shouldn't be enough");
		server.runCommand("summon minecraft:armor_stand 22.5 100 4.5 {NoGravity:1b}");
		server.runCommand("summon minecraft:pig 36.5 100 4.5 {NoAI:1b,NoGravity:1b,CustomName:\"Bob\"}");
		server.runCommand("summon minecraft:horse 52.5 100 4.5 {NoAI:1b,NoGravity:1b,Tame:1b}");
		server.runCommand("summon minecraft:horse 54.5 100 12.5 {NoAI:1b,NoGravity:1b}");
		// Camels are tamed from birth, so only a saddled one counts.
		server.runCommand("summon minecraft:camel 52.5 100 -11.5 {NoAI:1b,NoGravity:1b}");
		server.runCommand("summon minecraft:camel 36.5 100 -11.5 {NoAI:1b,NoGravity:1b,equipment:{saddle:{id:\"minecraft:saddle\",count:1}}}");
		context.waitFor(client -> labelText(1, 0).equals(List.of("Armor Stand x2")), TIMEOUT_TICKS);
		context.waitFor(client -> labelText(2, 0).equals(List.of("Named Mob x1")), TIMEOUT_TICKS);
		context.waitFor(client -> labelText(3, 0).equals(List.of("Tamed Animal x1")), TIMEOUT_TICKS);
		context.waitFor(client -> labelText(2, -1).equals(List.of("Tamed Animal x1")), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> highlight(3, -1)) == null, "A camel without a saddle shouldn't count as tamed");
		BaseTracker.ChunkHighlight stands = context.computeOnClient(client -> highlight(1, 0));
		check(stands.matches().getFirst().rule().name.equals("Player Entities") && stands.sourceCount() == 2, "Armor stands should match Player Entities");
		check(stands.targetColors()[0] == 0xFFFFAAAA, "Entity rule's tracer should be in its color");

		// The label's first line says how far the nearest find is, and where.
		Vec3 camera = new Vec3(20.5, 100.5, 14.5);
		String info = context.computeOnClient(client -> JuiceClientRenderer.labelInfo(
				JuiceClient.TRACKER.snapshot(camera, TracerMode.NEAREST_PER_CHUNK).stream().filter(highlight -> highlight.chunkX() == 1 && highlight.chunkZ() == 0).findFirst().orElseThrow(),
				true, true));
		check(info.equals("10m \u00B7 20, 100, 4"), "Wrong label info: " + info);

		// Other players are outlined, and the player looking never is.
		check(context.computeOnClient(client -> !JuiceClientRenderer.isOutlined(client.player)), "The player looking shouldn't be outlined");
		check(context.computeOnClient(client -> JuiceClientRenderer.otherPlayers(client.level, client.player, 0F)).isEmpty(), "The player looking shouldn't be highlighted");
		check(context.computeOnClient(client -> JuiceClientRenderer.otherPlayers(client.level, null, 0F)).size() == 1, "Players should be found");
		// Players are yellow, friends green, whatever the case the name was added in.
		check(context.computeOnClient(client -> JuiceClientRenderer.otherPlayers(client.level, null, 0F).getFirst().argb()) == 0xFFFFFF55, "A player who isn't a friend should be yellow");
		context.runOnClient(client -> JuiceClient.CONFIG.setFriend(client.player.getGameProfile().name().toUpperCase(java.util.Locale.ROOT), true));
		check(context.computeOnClient(client -> JuiceClientRenderer.otherPlayers(client.level, null, 0F).getFirst().argb()) == 0xFF55FF55, "A friend should be green");
		context.runOnClient(client -> JuiceClient.CONFIG.setFriend(client.player.getGameProfile().name(), false));
		check(context.computeOnClient(client -> JuiceClient.CONFIG.friends().isEmpty()), "Removing a friend should match their name ignoring case");
		// /jfriend adds and removes by name, offline players too, and the Friends screen lists them.
		context.runOnClient(client -> client.player.connection.sendCommand("jfriend add Notch"));
		context.waitTicks(2);
		check(context.computeOnClient(client -> JuiceClient.CONFIG.isFriend("notch")), "/jfriend add should add a friend");
		context.setScreen(() -> new com.juiceclient.FriendsScreen(null));
		context.waitTicks(3);
		context.takeScreenshot("juiceclient_friends");
		context.setScreen(() -> null);
		context.runOnClient(client -> client.player.connection.sendCommand("jfriend remove notch"));
		context.waitTicks(2);
		check(context.computeOnClient(client -> JuiceClient.CONFIG.friends().isEmpty()), "/jfriend remove should remove a friend");

		server.runCommand("tp @a 36 112 -14 0 35");
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_entity_rules");
		// Entities matching a rule are outlined along their shape in the rule's color, rather than boxed as blocks.
		context.runOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity.getType() == EntityTypes.ARMOR_STAND) {
					check(JuiceClientRenderer.outlineColor(entity) == 0xFFAAAA, "An armor stand should be outlined in its rule's color");
				} else if (entity.getType() == EntityTypes.HORSE && !((net.minecraft.world.entity.animal.equine.AbstractHorse) entity).isTamed()) {
					check(!JuiceClientRenderer.isOutlined(entity), "An untamed horse shouldn't be outlined");
				}
			}
		});

		// Choosing an entity through the screen. A plain horse then counts too, under its own name.
		BaseRule pets = context.computeOnClient(client -> JuiceClient.CONFIG.rules.stream().filter(rule -> rule.name.equals("Pets & Named Mobs")).findFirst().orElseThrow());
		context.setScreen(() -> {
			Screen settings = new JuiceClientConfigScreen(null);
			return new JuiceClientRuleEntitiesScreen(new JuiceClientRuleScreen(settings, pets), settings, pets);
		});
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_entities");
		context.getInput().typeChars("Horse");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_entities_search");
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> pets.entities().contains(EntityTypes.HORSE), TIMEOUT_TICKS);
		context.clickScreenButton("gui.done");
		context.waitFor(client -> client.gui.screen() instanceof JuiceClientRuleScreen, TIMEOUT_TICKS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_edit_entities");
		context.setScreen(() -> null);
		context.waitFor(client -> labelText(3, 0).equals(List.of("Horse x2")), TIMEOUT_TICKS);

		// Gone once the entities are.
		server.runCommand("kill @e[type=!player]");
		context.waitFor(client -> highlight(1, 0) == null && highlight(2, 0) == null && highlight(3, 0) == null, TIMEOUT_TICKS);
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		connection.waitForChunksDownload();
		context.runOnClient(client -> {
			JuiceClient.CONFIG.resetRules();
			JuiceClient.applyRuleChanges();
		});
	}

	/** Each section of the splash as "Title: entry, entry". */
	private static List<String> splashText(List<ModuleSplash.Group> groups) {
		return groups.stream().map(group -> group.title().getString() + ": "
				+ String.join(", ", group.entries().stream().map(Component::getString).toList())).toList();
	}

	private static void testModuleSplash(ClientGameTestContext context) {
		// What's listed follows the settings, with empty rules left out.
		List<String> lines = context.computeOnClient(client -> splashText(ModuleSplash.groups(JuiceClient.CONFIG, false)));
		check(lines.getFirst().startsWith("Block and Entity ESP: Chunk Highlights, Block Highlights") && lines.get(1).startsWith("Finding: ") && lines.get(1).contains("Player Storage"), "Splash is missing modules or rules: " + lines);
		check(lines.stream().noneMatch(line -> line.contains("Mob Highlights") || line.contains("Custom") || line.contains("Free Look")), "Splash lists something that's off: " + lines);
		check(lines.stream().anyMatch(line -> line.startsWith("Tools: ") && line.contains("Auto Armor")), "Splash should group the tools: " + lines);
		JuiceClientConfig allOff = new JuiceClientConfig();
		allOff.showChunkHighlights = false;
		allOff.espEnabled = false;
		allOff.showBlockHighlights = false;
		allOff.showTracers = false;
		allOff.showLabels = false;
		allOff.mobWarning = false;
		allOff.playerAlerts = false;
		allOff.smartTool = false;
		allOff.lavaGuard = false;
		allOff.fallGuard = false;
		allOff.hotbarFill = false;
		allOff.mobTracers = false;
		allOff.autoEat = false;
		allOff.autoTotem = false;
		allOff.autoArmor = false;
		allOff.autoDrop = false;
		allOff.autoGap = false;
		allOff.antiDrop = false;
		allOff.sortButtons = false;
		allOff.trajectories = false;
		allOff.autoClutch = false;
		allOff.stackBossBars = false;
		allOff.armorStatus = false;
		allOff.autoWeapon = false;
		allOff.logoutSpots = false;
		allOff.enemyInfo = false;
		allOff.chatStack = false;
		allOff.elytraSwap = false;
		allOff.autoSwim = false;
		allOff.trapEsp = false;
		List<String> none = context.computeOnClient(client -> splashText(ModuleSplash.groups(allOff, false)));
		check(none.isEmpty(), "Splash should have no sections with everything off: " + none);

		// Turning the mod on shows it. Turning it off doesn't, and nor does changing a module or Free Look.
		context.waitFor(client -> !JuiceClient.SPLASH.isShowing(), TIMEOUT_TICKS);
		context.runOnClient(client -> JuiceClient.CONFIG.showHostileMobs = true);
		context.waitTicks(5);
		check(!context.computeOnClient(client -> JuiceClient.SPLASH.isShowing()), "Splash shouldn't show for changing a module");
		context.runOnClient(FreeLook::toggle);
		context.waitTicks(5);
		check(context.computeOnClient(client -> FreeLook.isActive()), "Free Look didn't turn on");
		check(!context.computeOnClient(client -> JuiceClient.SPLASH.isShowing()), "Splash shouldn't show for turning Free Look on");
		context.runOnClient(FreeLook::toggle);
		context.waitTicks(5);
		check(!context.computeOnClient(client -> JuiceClient.SPLASH.isShowing()), "Splash shouldn't show for turning Free Look off");
		context.runOnClient(client -> JuiceClient.CONFIG.enabled = false);
		context.waitTicks(5);
		check(!context.computeOnClient(client -> JuiceClient.SPLASH.isShowing()), "Splash shouldn't show for turning the mod off");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.showPlayers = true;
			JuiceClient.CONFIG.enabled = true;
		});
		context.waitFor(client -> JuiceClient.SPLASH.isShowing(), TIMEOUT_TICKS);
		context.waitTicks(5);
		context.runOnClient(client -> client.player.sendOverlayMessage(Component.translatable("message.juiceclient.enabled")));
		context.takeScreenshot("juiceclient_module_splash");
		context.waitFor(client -> !JuiceClient.SPLASH.isShowing(), TIMEOUT_TICKS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_module_splash_gone");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.showHostileMobs = false;
			JuiceClient.CONFIG.showPlayers = false;
		});
	}

	private static void testRuleLabels(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		BaseRule chests = new BaseRule("Chests", List.of("minecraft:chest"), 1, 1);
		chests.setColor("FF55FF55");
		BaseRule workshop = new BaseRule("Workshop", List.of("minecraft:chest", "minecraft:furnace", "minecraft:crafting_table"), 1, 2);
		workshop.setColor("FFFF8800");
		BaseRule quiet = new BaseRule("Quiet", List.of("minecraft:sponge"), 1, 1);
		quiet.setColor("FFFF55FF");
		quiet.showLabel = false;
		BaseRule many = new BaseRule("Many", List.of(
				"minecraft:bricks", "minecraft:bookshelf", "minecraft:cobblestone", "minecraft:gold_block",
				"minecraft:iron_block", "minecraft:melon", "minecraft:oak_planks", "minecraft:pumpkin"
		), 1, 1);
		many.setColor("FF55FFFF");
		BaseRule portals = new BaseRule("Portals", List.of("minecraft:nether_portal", "minecraft:red_bed", "minecraft:oak_door"), 1, 1);
		setRules(context, chests, workshop, BaseRule.lightSources(), quiet, many, portals);

		// One rule, counted. The label lists what was found and how many, in the rule's color.
		server.runCommand("fill 18 100 18 20 100 18 minecraft:chest");
		context.waitFor(client -> labelText(1, 1).equals(List.of("Chest x3")), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> highlight(1, 1).labelLines().getFirst().argb()) == 0xFF55FF55, "Label should be in the rule's color");

		// Two rules in one chunk: a box each, and a chest is only listed once, under the first rule.
		server.runCommand("setblock 34 100 18 minecraft:chest");
		server.runCommand("setblock 37 100 18 minecraft:chest");
		server.runCommand("setblock 40 100 18 minecraft:furnace");
		server.runCommand("setblock 42 100 18 minecraft:crafting_table");
		context.waitFor(client -> labelText(2, 1).size() == 3, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> labelText(2, 1)).equals(List.of("Chest x2", "Crafting Table x1", "Furnace x1")), "Wrong label: " + context.computeOnClient(client -> labelText(2, 1)));
		check(context.computeOnClient(client -> highlight(2, 1).matches().size()) == 2, "Both rules should have a box");
		check(context.computeOnClient(client -> highlight(2, 1).labelLines().get(1).argb()) == 0xFFFF8800, "Second rule's items should use its color");

		// Far off, the two labels join into one: the chests added up, under the first rule, then the workshop's items.
		List<String> merged = context.computeOnClient(client -> BaseTracker.mergedLabelLines(List.of(highlight(1, 1), highlight(2, 1)), JuiceClient.CONFIG.rules)
				.stream().map(BaseTracker.LabelLine::text).toList());
		check(merged.equals(List.of("Chest x5", "Crafting Table x1", "Furnace x1")), "Wrong joined label: " + merged);
		check(context.computeOnClient(client -> BaseTracker.mergedLabelLines(List.of(highlight(1, 1), highlight(2, 1)), JuiceClient.CONFIG.rules)
				.getFirst().argb()) == 0xFF55FF55, "Joined items should keep their rule's color");
		// Overlapping boxes of the same kind join, directly or through another, as do ones just apart, and the rest stay
		// apart, nearest first: the fourth is 2 pixels below the third, and the last overlaps the first but is of another
		// kind.
		List<List<Integer>> groups = JuiceClientRenderer.groupOverlapping(List.of(
				new int[] {0, 0, 10, 10}, new int[] {50, 0, 60, 10}, new int[] {8, 5, 20, 15}, new int[] {18, 17, 30, 25}, new int[] {100, 100, 110, 110},
				new int[] {2, 2, 8, 8}), List.of("a", "a", "a", "a", "a", "b"));
		check(groups.equals(List.of(List.of(0, 2, 3), List.of(1), List.of(4), List.of(5))), "Wrong label groups: " + groups);
		// Seen from far off, both chunks' labels, led by Chests, join into one.
		Vec3 before = context.computeOnClient(client -> client.player.position());
		server.runCommand("tp @a -40 106 24 -90 4");
		connection.waitForChunksRender();
		context.waitTicks(10);
		context.waitFor(client -> !JuiceClient.SPLASH.isShowing(), 400);
		context.takeScreenshot("juiceclient_rule_labels_far");
		server.runCommand("tp @a " + before.x + " " + before.y + " " + before.z);
		context.waitTicks(10);

		// Light sources are labeled too, with wall variants merged into one count.
		server.runCommand("fill 48 99 16 63 99 31 minecraft:stone");
		server.runCommand("setblock 50 100 18 minecraft:torch");
		server.runCommand("setblock 52 100 18 minecraft:stone");
		server.runCommand("setblock 53 100 18 minecraft:wall_torch[facing=east]");
		server.runCommand("setblock 56 100 18 minecraft:lantern");
		context.waitFor(client -> labelText(3, 1).equals(List.of("Torch x2", "Lantern x1")) || labelText(3, 1).equals(List.of("Lantern x1", "Torch x2")), TIMEOUT_TICKS);

		// A rule can stay highlighted without a label.
		server.runCommand("setblock 18 100 34 minecraft:sponge");
		context.waitFor(client -> highlight(1, 2) != null, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> highlight(1, 2).labelLines().isEmpty()), "Rule with its label off still has one");

		// Long lists are cut short and say by how much.
		server.runCommand("setblock 34 100 34 minecraft:bricks");
		server.runCommand("setblock 35 100 34 minecraft:bookshelf");
		server.runCommand("setblock 36 100 34 minecraft:cobblestone");
		server.runCommand("setblock 37 100 34 minecraft:gold_block");
		server.runCommand("setblock 38 100 34 minecraft:iron_block");
		server.runCommand("setblock 39 100 34 minecraft:melon");
		server.runCommand("setblock 40 100 34 minecraft:oak_planks");
		server.runCommand("setblock 41 100 34 minecraft:pumpkin");
		context.waitFor(client -> labelText(2, 2).contains("+2 more"), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> labelText(2, 2).size()) == BaseTracker.MAX_LABEL_ITEMS + 1, "Label wasn't cut short");

		// Things made of several blocks count once each: two lit nether portals of 6 blocks, a bed and a door.
		for (int z : new int[] {50, 54}) {
			server.runCommand("fill 18 100 " + z + " 21 104 " + z + " minecraft:obsidian");
			server.runCommand("fill 19 101 " + z + " 20 103 " + z + " minecraft:air");
			server.runCommand("setblock 19 101 " + z + " minecraft:fire");
		}

		server.runCommand("fill 24 99 56 30 99 60 minecraft:stone");
		server.runCommand("setblock 26 100 58 minecraft:red_bed[part=foot,facing=south]");
		server.runCommand("setblock 26 100 59 minecraft:red_bed[part=head,facing=south]");
		server.runCommand("setblock 28 100 58 minecraft:oak_door[half=lower]");
		server.runCommand("setblock 28 101 58 minecraft:oak_door[half=upper]");
		List<String> severalBlocks = List.of("Nether Portal x2", "Oak Door x1", "Red Bed x1");
		context.waitFor(client -> labelText(1, 3).equals(severalBlocks), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> highlight(1, 3).matches().getFirst().blockCount()) == 16, "Every block should still be found");
		server.runCommand("fill 18 99 50 30 104 60 minecraft:air");
		context.waitFor(client -> highlight(1, 3) == null, TIMEOUT_TICKS);

		// Only blocks behind a match get highlighted, nearest first, with a chest in two rules taking the first's color.
		BlockPos nearChest = new BlockPos(34, 100, 18);
		Vec3 besideChest = Vec3.atCenterOf(nearChest);
		List<JuiceClientRenderer.BlockMark> marks = context.computeOnClient(client -> JuiceClientRenderer.nearestBlocks(
				JuiceClient.TRACKER.snapshot(besideChest, TracerMode.NEAREST_PER_CHUNK), besideChest, 1000));
		check(marks.getFirst().pos() == nearChest.asLong() && marks.getFirst().argb() == 0xFF55FF55, "Nearest block should be the chest, in the first rule's color");
		check(marks.stream().filter(mark -> mark.pos() == nearChest.asLong()).count() == 1, "A block in two rules should only be marked once");
		// 3 + 4 chests, furnace and table + 3 lights + sponge + 8 of the long list.
		check(marks.size() == 3 + 4 + 3 + 1 + 8, "Wrong number of marks: " + marks.size());
		check(marks.stream().anyMatch(mark -> mark.pos() == new BlockPos(40, 100, 18).asLong() && mark.argb() == 0xFFFF8800), "Furnace should use its rule's color");
		List<JuiceClientRenderer.BlockMark> capped = context.computeOnClient(client -> JuiceClientRenderer.nearestBlocks(
				JuiceClient.TRACKER.snapshot(besideChest, TracerMode.NEAREST_PER_CHUNK), besideChest, 3));
		check(capped.size() == 3 && capped.equals(marks.subList(0, 3)), "The cap should keep the nearest blocks");

		// Hidden under stone, the blocks should still show.
		server.runCommand("fill 16 101 16 63 101 31 minecraft:stone");
		server.runCommand("tp @a 40 118 -8 0 50");
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_rule_labels");
		context.runOnClient(client -> JuiceClient.CONFIG.showBlockHighlights = false);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_block_highlights_off");
		context.runOnClient(client -> JuiceClient.CONFIG.showBlockHighlights = true);

		context.runOnClient(client -> JuiceClient.CONFIG.showLabels = false);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_labels_off");
		context.runOnClient(client -> JuiceClient.CONFIG.showLabels = true);

		server.runCommand("fill 16 99 16 63 101 40 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		connection.waitForChunksDownload();
		context.waitFor(client -> highlight(1, 1) == null, TIMEOUT_TICKS);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.resetRules();
			JuiceClient.applyRuleChanges();
		});
	}

	private static void testBasePriority(ClientGameTestContext context, TestServerContext server) {
		// Three near chunks of a low priority rule, and a far one of a high priority rule.
		BaseRule low = new BaseRule("Low", List.of("minecraft:sponge"), 1, 1);
		low.priority = 1;
		BaseRule high = new BaseRule("High", List.of("minecraft:melon"), 1, 1);
		high.priority = 9;
		setRules(context, low, high);
		server.runCommand("setblock 20 100 40 minecraft:sponge");
		server.runCommand("setblock 36 100 40 minecraft:sponge");
		server.runCommand("setblock 52 100 40 minecraft:sponge");
		server.runCommand("setblock 100 100 40 minecraft:melon");
		context.waitFor(client -> highlight(1, 2) != null && highlight(2, 2) != null && highlight(3, 2) != null && highlight(6, 2) != null, TIMEOUT_TICKS);

		Vec3 camera = new Vec3(8.5, 100.5, 40.5);
		List<String> kept = context.computeOnClient(client -> JuiceClient.TRACKER.snapshot(camera, TracerMode.NEAREST_PER_CHUNK, 2).stream()
				.map(highlight -> highlight.chunkX() + "," + highlight.chunkZ()).toList());
		check(kept.equals(List.of("6,2", "1,2")), "The high priority base, then the nearest, should be kept: " + kept);

		// Equal priorities: the nearest win.
		context.runOnClient(client -> high.priority = 1);
		List<String> nearest = context.computeOnClient(client -> JuiceClient.TRACKER.snapshot(camera, TracerMode.NEAREST_PER_CHUNK, 2).stream()
				.map(highlight -> highlight.chunkX() + "," + highlight.chunkZ()).toList());
		check(nearest.equals(List.of("1,2", "2,2")), "With equal priorities the nearest should be kept: " + nearest);
		context.runOnClient(client -> high.priority = 9);

		// The one chunk traced comes from the kept ones.
		long[] traced = context.computeOnClient(client -> JuiceClient.TRACKER.snapshot(camera, TracerMode.MOST_SOURCES, 1).stream()
				.flatMapToLong(highlight -> java.util.Arrays.stream(highlight.targets())).toArray());
		check(traced.length == 1 && traced[0] == BlockPos.asLong(100, 100, 40), "The traced chunk should be one of those kept");

		// Highest Priority traces the one high priority find past the nearer low priority ones.
		List<Long> highest = targets(context, camera, TracerMode.HIGHEST_PRIORITY);
		check(highest.equals(List.of(BlockPos.asLong(100, 100, 40))), "Highest Priority should trace the high priority find: " + highest);

		// In a chunk with both, it's the high priority block, even though the low one is nearer.
		server.runCommand("setblock 30 100 40 minecraft:melon");
		context.waitFor(client -> targets(JuiceClient.TRACKER.snapshot(camera, TracerMode.HIGHEST_PRIORITY)).equals(List.of(BlockPos.asLong(30, 100, 40))), TIMEOUT_TICKS);
		server.runCommand("setblock 30 100 40 minecraft:air");
		context.waitFor(client -> targets(JuiceClient.TRACKER.snapshot(camera, TracerMode.HIGHEST_PRIORITY)).equals(List.of(BlockPos.asLong(100, 100, 40))), TIMEOUT_TICKS);

		// Equal priorities: the nearest.
		context.runOnClient(client -> high.priority = 1);
		List<Long> tiedHighest = targets(context, camera, TracerMode.HIGHEST_PRIORITY);
		check(tiedHighest.equals(List.of(BlockPos.asLong(20, 100, 40))), "Highest Priority should break ties by distance: " + tiedHighest);

		// A rule with tracers off is passed over.
		context.runOnClient(client -> {
			high.priority = 9;
			high.showTracer = false;
		});
		List<Long> noTracer = targets(context, camera, TracerMode.HIGHEST_PRIORITY);
		check(noTracer.equals(List.of(BlockPos.asLong(20, 100, 40))), "Highest Priority should skip rules with tracers off: " + noTracer);
		context.runOnClient(client -> high.showTracer = true);

		// The renderer follows the setting, and All shows every one.
		context.runOnClient(client -> JuiceClient.CONFIG.maxBases = 2);
		context.waitFor(client -> JuiceClient.RENDERER.highlightCount() == 2, TIMEOUT_TICKS);
		context.runOnClient(client -> JuiceClient.CONFIG.maxBases = JuiceClientConfig.MAX_BASES_LIMIT + 1);
		context.waitFor(client -> JuiceClient.RENDERER.highlightCount() == 4, TIMEOUT_TICKS);
		context.runOnClient(client -> JuiceClient.CONFIG.maxBases = 10);

		server.runCommand("setblock 20 100 40 minecraft:air");
		server.runCommand("setblock 36 100 40 minecraft:air");
		server.runCommand("setblock 52 100 40 minecraft:air");
		server.runCommand("setblock 100 100 40 minecraft:air");
		context.waitFor(client -> highlight(1, 2) == null && highlight(6, 2) == null, TIMEOUT_TICKS);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.resetRules();
			JuiceClient.applyRuleChanges();
		});
	}

	/** Drops the player from a height onto a stone pad, and returns the health left after landing, on the server. */
	private static float fall(ClientGameTestContext context, TestServerContext server, int x, int height) {
		server.runCommand("fill " + (x - 2) + " 99 38 " + (x + 2) + " 99 42 minecraft:stone");
		server.runCommand("fill " + (x - 2) + " 100 38 " + (x + 2) + " " + (101 + height) + " 42 minecraft:air");
		server.runOnServer(minecraftServer -> {
			ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.setHealth(20F);
			player.getFoodData().setFoodLevel(20);
		});
		server.runCommand("tp @a " + x + ".5 " + (100 + height) + " 40.5 0 0");
		context.waitTicks(3);
		context.waitFor(client -> client.player.onGround() || client.player.isInWater() || client.player.isDeadOrDying(), TIMEOUT_TICKS);
		context.waitTicks(10);
		return server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getHealth());
	}

	private static boolean blockIs(TestServerContext server, BlockPos pos, Block block) {
		return server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(pos).is(block));
	}

	private static void testAutoClutch(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoClutch && JuiceClient.CONFIG.autoClutchHeight == 10), "Auto clutch should start on, at 10 blocks");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:water_bucket");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);

		// Water from the hotbar, with the sword in hand before and after.
		float health = fall(context, server, 40, 30);
		check(health == 20F, "Water should have broken a 30 block fall, but health is " + health);
		check(blockIs(server, new BlockPos(40, 100, 40), Blocks.WATER), "The water should be where the player landed");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0 && client.player.getInventory().getItem(3).is(Items.BUCKET)),
				"The sword should be back in hand, with the bucket emptied");
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().getSelectedSlot()) == 0,
				"The server should be back on the sword");

		// A high fall, moving a few blocks a tick by the end, still gets the water down in time.
		server.runCommand("item replace entity @a hotbar.3 with minecraft:water_bucket");
		health = fall(context, server, 100, 60);
		check(health == 20F, "Water should have broken a 60 block fall, but health is " + health);

		// A cobweb in the offhand.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:cobweb 4");
		health = fall(context, server, 50, 25);
		check(health == 20F, "A cobweb should have broken a 25 block fall, but health is " + health);
		check(blockIs(server, new BlockPos(50, 100, 40), Blocks.COBWEB), "The cobweb should be where the player landed");
		server.runCommand("setblock 50 100 40 minecraft:air");

		// A hay bale only softens the fall, and water comes before it.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:hay_block 2");
		health = fall(context, server, 80, 20);
		check(health >= 15F && health < 20F, "A hay bale should have softened a 20 block fall, but health is " + health);
		check(blockIs(server, new BlockPos(80, 100, 40), Blocks.HAY_BLOCK), "The hay bale should be where the player landed");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:water_bucket");
		health = fall(context, server, 90, 20);
		check(health == 20F && blockIs(server, new BlockPos(90, 100, 40), Blocks.WATER), "Water should come before hay: " + health);
		server.runCommand("item replace entity @a hotbar.5 with minecraft:air");

		// A fall shorter than the setting is left alone.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:water_bucket");
		health = fall(context, server, 60, 8);
		check(health < 20F && !blockIs(server, new BlockPos(60, 100, 40), Blocks.WATER), "A fall under 10 blocks shouldn't be clutched: " + health);

		// Unless it could kill: on 2 hearts, the same 8 block fall, doing 5 damage, is clutched.
		server.runCommand("setblock 60 100 40 minecraft:air");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:water_bucket");
		server.runCommand("fill 58 99 38 62 99 42 minecraft:stone");
		server.runCommand("fill 58 100 38 62 110 42 minecraft:air");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(4F));
		server.runCommand("tp @a 60.5 108 40.5 0 0");
		context.waitTicks(3);
		context.waitFor(client -> client.player.onGround() || client.player.isInWater() || client.player.isDeadOrDying(), TIMEOUT_TICKS);
		context.waitTicks(10);
		float lowHealth = server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getHealth());
		check(lowHealth >= 4F && blockIs(server, new BlockPos(60, 100, 40), Blocks.WATER), "An 8 block fall on 2 hearts should be clutched: " + lowHealth);
		server.runCommand("item replace entity @a hotbar.3 with minecraft:water_bucket");

		// Turned off, nothing is placed.
		context.runOnClient(client -> JuiceClient.CONFIG.autoClutch = false);
		health = fall(context, server, 70, 14);
		check(health < 20F && !blockIs(server, new BlockPos(70, 100, 40), Blocks.WATER), "Auto clutch shouldn't act while off: " + health);

		context.runOnClient(client -> JuiceClient.CONFIG.autoClutch = true);

		// A fall that could kill puts a totem in early, long before landing, without the usual wait. One that can't
		// leaves the offhand alone.
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoTotemFalls), "Totems for deadly falls should start on");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:torch");
		server.runCommand("item replace entity @a inventory.9 with minecraft:totem_of_undying");
		context.runOnClient(client -> JuiceClient.CONFIG.autoTotemDelay = 400);
		context.waitTicks(5);
		health = fall(context, server, 110, 8);
		check(context.computeOnClient(client -> client.player.getOffhandItem().is(Items.TORCH)), "A fall that can't kill shouldn't bring a totem in");
		server.runCommand("fill 108 99 38 112 99 42 minecraft:stone");
		server.runCommand("fill 108 100 38 112 160 42 minecraft:air");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		server.runCommand("tp @a 110.5 150 40.5 0 0");
		context.waitTicks(3);
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || client.player.onGround(), TIMEOUT_TICKS);
		double totemAt = context.computeOnClient(client -> client.player.getY());
		check(totemAt > 130, "The totem should go in early in a 50 block fall, not at y " + totemAt);
		context.waitFor(client -> client.player.onGround(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().isAlive()), "The totem should have saved the player");
		server.runCommand("effect clear @a");

		// Water breaks the fall, so a long one into water doesn't need the totem.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:torch");
		server.runCommand("item replace entity @a inventory.9 with minecraft:totem_of_undying");
		server.runCommand("fill 118 98 38 122 98 42 minecraft:stone");
		server.runCommand("fill 118 99 38 122 100 42 minecraft:water");
		server.runCommand("fill 118 101 38 122 160 42 minecraft:air");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		server.runCommand("tp @a 120.5 150 40.5 0 0");
		context.waitTicks(3);
		context.waitFor(client -> client.player.isInWater() || client.player.onGround(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getOffhandItem().is(Items.TORCH)), "A fall into water shouldn't bring a totem in");

		// Lava can kill from any height, so even a short fall into it does.
		server.runCommand("fill 128 98 38 132 98 42 minecraft:stone");
		server.runCommand("fill 128 99 38 132 99 42 minecraft:lava");
		server.runCommand("fill 128 100 38 132 110 42 minecraft:air");
		server.runCommand("tp @a 130.5 106 40.5 0 0");
		context.waitTicks(3);
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || client.player.isInLava() || client.player.onGround(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && !client.player.isInLava()),
				"A fall into lava should bring a totem in before reaching it");
		server.runCommand("tp @a 120.5 101 40.5 0 0");
		server.runCommand("effect give @a minecraft:fire_resistance 5");
		server.runCommand("fill 128 98 38 132 110 42 minecraft:air");
		context.waitTicks(20);

		// With a totem in the hotbar, a fall swaps it in as the offhand key does, not through the inventory, and the
		// slot in hand goes back; the shield ends up where the totem was.
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoTotemHotbar), "Spare totem in hotbar should start on");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:totem_of_undying");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		server.runCommand("fill 138 99 38 142 99 42 minecraft:stone");
		server.runCommand("fill 138 100 38 142 160 42 minecraft:air");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		context.waitTicks(5);
		int closesBefore = context.computeOnClient(client -> InventoryClicks.closesSent());
		server.runCommand("tp @a 140.5 150 40.5 0 0");
		context.waitTicks(3);
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || client.player.onGround(), TIMEOUT_TICKS);
		double keyTotemAt = context.computeOnClient(client -> client.player.getY());
		check(keyTotemAt > 130, "The hotbar totem should go in early in a 50 block fall, not at y " + keyTotemAt);
		context.waitTicks(5);
		check(context.computeOnClient(client -> InventoryClicks.closesSent()) == closesBefore, "The hotbar totem should go in without an inventory click");
		check(server.computeOnServer(minecraftServer -> {
			ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && player.getInventory().getItem(5).is(Items.SHIELD) && player.getInventory().getSelectedSlot() == 0;
		}), "The server should have the totem in the offhand, the shield in slot 6 and slot 1 in hand");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The slot in hand should go back");
		context.waitFor(client -> client.player.onGround(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().isAlive()), "The hotbar totem should have saved the player");
		server.runCommand("effect clear @a");

		// With a totem already in the offhand, none is moved into the hotbar. Turned off and on first, so the shield from
		// the fall isn't still waiting to go back.
		context.runOnClient(client -> JuiceClient.CONFIG.autoTotem = false);
		context.waitTicks(2);
		context.runOnClient(client -> JuiceClient.CONFIG.autoTotem = true);
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a inventory.12 with minecraft:totem_of_undying");
		context.waitTicks(30);
		check(context.computeOnClient(client -> AutoTotem.findHotbar(client.player.getInventory()) < 0), "With a totem in the offhand, none should go in the hotbar");

		// With a shield there, standing still, a spare totem is moved down into the hotbar; turned off, it isn't.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		context.runOnClient(client -> JuiceClient.CONFIG.autoTotemHotbar = false);
		context.waitTicks(30);
		check(context.computeOnClient(client -> AutoTotem.findHotbar(client.player.getInventory()) < 0), "Turned off, no spare totem should go in the hotbar");
		context.runOnClient(client -> JuiceClient.CONFIG.autoTotemHotbar = true);
		context.waitFor(client -> AutoTotem.findHotbar(client.player.getInventory()) >= 0, TIMEOUT_TICKS);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> {
			Inventory inventory = minecraftServer.getPlayerList().getPlayers().getFirst().getInventory();
			return inventory.getItem(1).is(Items.TOTEM_OF_UNDYING) && inventory.getItem(0).is(Items.IRON_SWORD) && inventory.getItem(21).isEmpty();
		}), "The spare totem should be in the first empty hotbar slot");

		// With one in the hotbar already, no other is brought down.
		server.runCommand("item replace entity @a inventory.14 with minecraft:totem_of_undying");
		context.waitTicks(40);
		check(context.computeOnClient(client -> {
			Inventory inventory = client.player.getInventory();
			int inHotbar = 0;

			for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
				inHotbar += inventory.getItem(slot).is(Items.TOTEM_OF_UNDYING) ? 1 : 0;
			}

			return inHotbar == 1 && inventory.getItem(23).is(Items.TOTEM_OF_UNDYING);
		}), "With a totem in the hotbar already, no second one should go there");
		check(context.computeOnClient(client -> {
			JuiceClientConfig loaded = JuiceClientConfig.fromProperties(JuiceClient.CONFIG.toProperties());
			JuiceClient.CONFIG.autoTotemHotbar = false;
			boolean off = !JuiceClientConfig.fromProperties(JuiceClient.CONFIG.toProperties()).autoTotemHotbar;
			JuiceClient.CONFIG.autoTotemHotbar = true;
			return loaded.autoTotemHotbar && off;
		}), "Spare totem in hotbar should be saved and loaded");
		server.runCommand("clear @a");
		server.runCommand("fill 138 99 38 142 160 42 minecraft:air");
		server.runCommand("fill 118 98 38 122 101 42 minecraft:air");
		context.waitTicks(10);
		context.runOnClient(client -> JuiceClient.CONFIG.autoTotemDelay = 5);
		server.runCommand("effect clear @a");
		server.runCommand("fill 108 99 38 112 101 42 minecraft:air");

		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		for (int x : new int[] {40, 50, 60, 70, 80, 90, 100}) {
			server.runCommand("fill " + (x - 2) + " 99 38 " + (x + 2) + " 101 42 minecraft:air");
		}
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testTrajectory(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.trajectories), "Trajectories should start on");
		server.runCommand("gamemode spectator @a");
		server.runCommand("clear @a");
		server.runCommand("tp @a 0.5 100 200.5 0 -20");
		context.waitTicks(20);
		server.runCommand("fill -8 99 196 8 99 260 minecraft:stone");
		server.runCommand("fill -8 100 196 8 110 260 minecraft:air");
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 100 200.5 0 -20");
		context.waitFor(client -> client.player.onGround(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(context.computeOnClient(client -> Trajectory.predict(client.player, 1F) == null), "Nothing in hand should have no path");

		// An ender pearl: the player lands where the path said.
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:ender_pearl");
		context.waitTicks(5);
		Trajectory.Path pearlPath = context.computeOnClient(client -> Trajectory.predict(client.player, 1F));
		check(pearlPath != null && pearlPath.hit() != null && pearlPath.face() == net.minecraft.core.Direction.UP && Math.abs(pearlPath.hit().y - 100) < 0.01,
				"A pearl thrown upwards should be shown landing on the floor: " + (pearlPath == null ? null : pearlPath.hit()));
		check(pearlPath.hit().z > 215, "The pearl should be shown landing well ahead: " + pearlPath.hit());
		context.takeScreenshot("juiceclient_trajectory_pearl");
		context.runOnClient(client -> client.gameMode.useItem(client.player, net.minecraft.world.InteractionHand.MAIN_HAND));
		context.waitFor(client -> client.player.position().z > 210, TIMEOUT_TICKS);
		context.waitTicks(10);
		Vec3 landed = context.computeOnClient(client -> client.player.position());
		// Pearls are thrown with a little random spread, which adds up over 40 blocks.
		check(Math.abs(landed.x - pearlPath.hit().x) < 1.0 && Math.abs(landed.z - pearlPath.hit().z) < 2.5,
				"The pearl landed at " + landed + ", but the path said " + pearlPath.hit());

		// A loaded crossbow: the arrow sticks where the path ends.
		server.runCommand("effect give @a minecraft:instant_health 1 5");
		// Aimed down, as the shot's random spread moves a flat shot's landing a long way.
		server.runCommand("tp @a 0.5 100 200.5 0 10");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:crossbow[charged_projectiles=[{id:\"minecraft:arrow\",count:1}]]");
		context.waitTicks(20);
		Trajectory.Path arrowPath = context.computeOnClient(client -> Trajectory.predict(client.player, 1F));
		check(arrowPath != null && arrowPath.hit() != null && arrowPath.face() == net.minecraft.core.Direction.UP, "A loaded crossbow should show where the arrow lands");
		context.takeScreenshot("juiceclient_trajectory_crossbow");
		context.runOnClient(client -> client.gameMode.useItem(client.player, net.minecraft.world.InteractionHand.MAIN_HAND));
		context.waitTicks(80);
		Vec3 stuck = server.computeOnServer(minecraftServer -> minecraftServer.overworld()
				.getEntities(net.minecraft.world.entity.EntityTypes.ARROW, new net.minecraft.world.phys.AABB(-8, 90, 196, 8, 120, 400), arrow -> true)
				.stream().findFirst().map(net.minecraft.world.entity.Entity::position).orElse(null));
		check(stuck != null && Math.abs(stuck.x - arrowPath.hit().x) < 1.0 && Math.abs(stuck.z - arrowPath.hit().z) < 1.0,
				"The arrow stuck at " + stuck + ", but the path said " + arrowPath.hit());

		// A bow only shows a path while it's drawn.
		server.runCommand("kill @e[type=minecraft:arrow]");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:bow");
		server.runCommand("item replace entity @a inventory.0 with minecraft:arrow");
		context.waitTicks(5);
		check(context.computeOnClient(client -> Trajectory.predict(client.player, 1F) == null), "A bow not being drawn should have no path");

		server.runCommand("clear @a");
		server.runCommand("fill -8 99 196 8 99 260 minecraft:air");
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(20);
	}

	private static void testArmorStatus(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.armorStatus && com.juiceclient.ArmorStatus.replacesArmorBar()), "Armor status should start on");
		check(com.juiceclient.ArmorStatus.percentLeft(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK)) == -1, "A stick has no durability");
		server.runCommand("gamemode survival @a");
		server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:iron_chestplate[damage=120]");
		server.runCommand("item replace entity @a armor.feet with minecraft:leather_boots[damage=64]");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		context.waitFor(client -> !client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty(), TIMEOUT_TICKS);
		List<Integer> percents = context.computeOnClient(client -> java.util.Arrays.stream(com.juiceclient.ArmorStatus.SLOTS)
				.map(slot -> com.juiceclient.ArmorStatus.percentLeft(client.player.getItemBySlot(slot))).toList());
		// Iron chestplate 240, leather boots 65.
		check(percents.equals(List.of(100, 50, -1, 2)), "Armor durability should read 100, 50, none, 2: " + percents);
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_armor_status");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		context.waitTicks(5);
	}

	private static void testEnchantDescriptions(ClientGameTestContext context) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.enchantDescriptions), "Enchantment descriptions should start on");
		// Every vanilla enchantment has a description.
		List<String> missing = context.computeOnClient(client -> client.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.listElements().filter(holder -> !net.minecraft.locale.Language.getInstance().has(com.juiceclient.EnchantDescriptions.descriptionKey(holder)))
				.map(holder -> holder.key().identifier().toString()).toList());
		check(missing.isEmpty(), "Every enchantment should have a description: " + missing);

		// A book shows the description right under the enchantment, and so does a sword.
		List<String> book = enchantTooltip(context, net.minecraft.world.item.Items.ENCHANTED_BOOK, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
		List<String> sword = enchantTooltip(context, net.minecraft.world.item.Items.DIAMOND_SWORD, net.minecraft.core.component.DataComponents.ENCHANTMENTS);
		for (List<String> lines : List.of(book, sword)) {
			int mending = lines.indexOf("Mending");
			int sharpness = lines.indexOf("Sharpness V");
			check(mending >= 0 && lines.get(mending + 1).equals(" Repairs the item with the experience") && lines.get(mending + 2).equals(" orbs you pick up.")
					&& sharpness >= 0 && lines.get(sharpness + 1).equals(" Increases melee damage."), "Descriptions should follow their enchantments: " + lines);
		}

		// Nothing else is added; the longer description wraps onto a second line.
		check(book.stream().filter(line -> line.startsWith(" ")).count() == 3, "Only the descriptions should be added: " + book);

		// Off, nothing is added.
		context.runOnClient(client -> JuiceClient.CONFIG.enchantDescriptions = false);
		List<String> off = enchantTooltip(context, net.minecraft.world.item.Items.ENCHANTED_BOOK, net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
		context.runOnClient(client -> JuiceClient.CONFIG.enchantDescriptions = true);
		check(off.stream().noneMatch(line -> line.startsWith(" ")), "Turned off, no descriptions should show: " + off);
	}

	private static void testMapPreview(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.mapPreview), "Map preview should start on");
		// A map the server hasn't sent has no picture, and says so.
		List<String> unknown = context.computeOnClient(client -> {
			ItemStack stack = new ItemStack(Items.FILLED_MAP);
			stack.set(net.minecraft.core.component.DataComponents.MAP_ID, new net.minecraft.world.level.saveddata.maps.MapId(9999));
			check(stack.getTooltipImage().isEmpty(), "An unknown map should have no picture");
			return tooltip(client, stack);
		});
		check(unknown.contains("No preview yet: carry the map once to load it"), "An unknown map should say it isn't loaded: " + unknown);

		// Carried, the server sends it and the tooltip shows the picture.
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.getInventory().setSelectedSlot(0);
			player.getInventory().setItem(0, net.minecraft.world.item.MapItem.create(minecraftServer.overworld(), 8, 8, (byte) 0, true, false));
		});
		context.waitFor(client -> client.player.getInventory().getItem(0).is(Items.FILLED_MAP)
				&& client.level.getMapData(client.player.getInventory().getItem(0).get(net.minecraft.core.component.DataComponents.MAP_ID)) != null, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).getTooltipImage().orElse(null) instanceof com.juiceclient.MapPreview.Preview
				&& !tooltip(client, client.player.getInventory().getItem(0)).contains("No preview yet: carry the map once to load it")), "A carried map should have a picture");
		context.waitTicks(40);

		// Hovered in the inventory.
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(2);
		double[] cursor = context.computeOnClient(client -> {
			var screen = client.gui.screen();
			double scale = client.getWindow().getGuiScale();
			// The first hotbar slot's middle: the inventory is 176 by 166, centred, with the hotbar at (8, 142).
			return new double[] {((screen.width - 176) / 2 + 16) * scale, ((screen.height - 166) / 2 + 150) * scale};
		});
		context.getInput().setCursorPos(cursor[0], cursor[1]);
		context.waitTicks(3);
		context.takeScreenshot("juiceclient_map_preview");

		// Off, no picture.
		context.runOnClient(client -> JuiceClient.CONFIG.mapPreview = false);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).getTooltipImage().isEmpty()), "Turned off, a map should have no picture");
		context.runOnClient(client -> JuiceClient.CONFIG.mapPreview = true);
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		context.waitTicks(5);
	}

	private static List<String> tooltip(net.minecraft.client.Minecraft client, ItemStack stack) {
		return stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
				.stream().map(net.minecraft.network.chat.Component::getString).toList();
	}

	/** The tooltip of the item with Sharpness V and Mending. */
	private static List<String> enchantTooltip(ClientGameTestContext context, net.minecraft.world.item.Item item,
			net.minecraft.core.component.DataComponentType<net.minecraft.world.item.enchantment.ItemEnchantments> component) {
		return context.computeOnClient(client -> {
			var enchantments = client.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
			var mutable = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
			mutable.set(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
			mutable.set(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING), 1);
			ItemStack stack = new ItemStack(item);
			stack.set(component, mutable.toImmutable());
			return stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
					.stream().map(net.minecraft.network.chat.Component::getString).toList();
		});
	}

	private static void testBossBarStack(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.stackBossBars), "Boss bars should start stacked");

		// Three bars named Wither and one named Raid show as two.
		for (String id : List.of("a", "b", "c")) {
			server.runCommand("bossbar add test:" + id + " \"Wither\"");
			server.runCommand("bossbar set test:" + id + " players @a");
		}

		server.runCommand("bossbar add test:raid \"Raid\"");
		server.runCommand("bossbar set test:raid players @a");
		context.waitFor(client -> bossBars(client).size() == 4, TIMEOUT_TICKS);
		List<String> stacked = context.computeOnClient(client -> com.juiceclient.BossBarStack.shownNames(bossBars(client)));
		check(stacked.equals(List.of("Wither x3", "Raid")), "Boss bars should stack by name: " + stacked);
		context.takeScreenshot("juiceclient_boss_bars_stacked");

		// Off, each shows on its own.
		context.runOnClient(client -> JuiceClient.CONFIG.stackBossBars = false);
		List<String> separate = context.computeOnClient(client -> com.juiceclient.BossBarStack.shownNames(bossBars(client)));
		check(separate.equals(List.of("Wither", "Wither", "Wither", "Raid")), "Unstacked boss bars should each show: " + separate);
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_boss_bars_separate");
		context.runOnClient(client -> JuiceClient.CONFIG.stackBossBars = true);

		for (String id : List.of("a", "b", "c", "raid")) {
			server.runCommand("bossbar remove test:" + id);
		}

		context.waitFor(client -> bossBars(client).isEmpty(), TIMEOUT_TICKS);
	}

	private static java.util.Collection<net.minecraft.client.gui.components.LerpingBossEvent> bossBars(net.minecraft.client.Minecraft client) {
		return ((com.juiceclient.mixin.BossHealthOverlayAccessor) client.gui.hud.getBossOverlay()).juiceclient$events().values();
	}

	private static void testCustomRule(ClientGameTestContext context, TestServerContext server) {
		BaseRule custom = context.computeOnClient(client -> JuiceClient.CONFIG.rules.stream().filter(rule -> rule.name.equals("Custom")).findFirst().orElseThrow());

		// Empty, it finds nothing: TNT placed now isn't highlighted.
		server.runCommand("setblock 18 100 18 minecraft:tnt");
		syncWithTorch(context, server);
		check(highlightedBlocks(context, 1, 1) == 0, "Empty Custom rule matched something");

		// Picking TNT by searching for it, as a player would, with a number of 2.
		context.setScreen(() -> {
			Screen settings = new JuiceClientModMenu().getModConfigScreenFactory().create(null);
			return new JuiceClientRuleBlocksScreen(new JuiceClientRuleScreen(settings, custom), settings, custom);
		});
		context.waitTicks(5);
		context.getInput().typeChars("TNT");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_custom_blocks");
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> custom.blocks().contains(Blocks.TNT), TIMEOUT_TICKS);
		context.runOnClient(client -> custom.minBlocks = 2);
		context.setScreen(() -> null);
		context.waitTicks(1);

		// One TNT is below the number, and two reach it.
		syncWithTorch(context, server);
		check(highlightedBlocks(context, 1, 1) == 0, "One TNT shouldn't reach a number of 2");
		server.runCommand("setblock 20 100 18 minecraft:tnt");
		context.waitFor(client -> labelText(1, 1).equals(List.of("TNT x2")), TIMEOUT_TICKS);

		server.runCommand("fill 18 100 18 20 100 18 minecraft:air");
		syncWithTorch(context, server);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.resetRules();
			JuiceClient.applyRuleChanges();
		});
	}

	private static void syncWithTorch(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("setblock 24 100 72 minecraft:torch");
		awaitSource(context, MARKER, true);
		server.runCommand("setblock 24 100 72 minecraft:air");
		awaitSource(context, MARKER, false);
	}

	private static BaseTracker.ChunkHighlight highlight(int chunkX, int chunkZ) {
		for (BaseTracker.ChunkHighlight highlight : JuiceClient.TRACKER.snapshot(Vec3.ZERO, TracerMode.NEAREST_PER_CHUNK)) {
			if (highlight.chunkX() == chunkX && highlight.chunkZ() == chunkZ) {
				return highlight;
			}
		}

		return null;
	}

	private static List<String> labelText(int chunkX, int chunkZ) {
		BaseTracker.ChunkHighlight highlight = highlight(chunkX, chunkZ);
		return highlight == null ? List.of() : highlight.labelLines().stream().map(BaseTracker.LabelLine::text).toList();
	}

	private static void setRules(ClientGameTestContext context, BaseRule... rules) {
		context.runOnClient(client -> {
			JuiceClient.CONFIG.rules.clear();
			JuiceClient.CONFIG.rules.addAll(List.of(rules));
		});
		applyRules(context);
	}

	private static void applyRules(ClientGameTestContext context) {
		context.runOnClient(client -> {
			JuiceClient.CONFIG.markRulesChanged();
			JuiceClient.applyRuleChanges();
		});
	}

	private static void sync(ClientGameTestContext context, TestServerContext server, BaseRule marker) {
		server.runCommand("setblock 24 100 72 minecraft:sponge");
		awaitSource(context, MARKER, true);
		server.runCommand("setblock 24 100 72 minecraft:air");
		awaitSource(context, MARKER, false);
	}

	private static int highlightedBlocks(ClientGameTestContext context, int chunkX, int chunkZ) {
		return context.computeOnClient(client -> highlightedBlocksNow(chunkX, chunkZ));
	}

	private static int highlightedBlocksNow(int chunkX, int chunkZ) {
		for (BaseTracker.ChunkHighlight highlight : JuiceClient.TRACKER.snapshot(Vec3.ZERO, TracerMode.NEAREST_PER_CHUNK)) {
			if (highlight.chunkX() == chunkX && highlight.chunkZ() == chunkZ) {
				return highlight.sourceCount();
			}
		}

		return 0;
	}

	private static void testRuleScreens(ClientGameTestContext context) {
		// Real navigation from the settings screen, with screenshots at each stop.
		context.setScreen(() -> new JuiceClientModMenu().getModConfigScreenFactory().create(null));
		context.waitTicks(5);
		context.setScreen(() -> new JuiceClientRulesScreen(new JuiceClientModMenu().getModConfigScreenFactory().create(null)));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rules");
		check(context.computeOnClient(client -> {
			List<BaseRule> sorted = JuiceClientRulesScreen.byPriority(JuiceClient.CONFIG.rules);

			for (int i = 1; i < sorted.size(); i++) {
				if (sorted.get(i - 1).priority < sorted.get(i).priority) {
					return false;
				}
			}

			return sorted.size() == JuiceClient.CONFIG.rules.size() && sorted.getLast().lightSources;
		}), "The rules should be listed highest priority first, with Light Sources last");

		int rulesBefore = context.computeOnClient(client -> JuiceClient.CONFIG.rules.size());
		context.clickScreenButton("options.juiceclient.rules.add");
		context.waitFor(client -> client.gui.screen() instanceof JuiceClientRuleScreen, TIMEOUT_TICKS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_edit");
		check(context.computeOnClient(client -> JuiceClient.CONFIG.rules.size()) == rulesBefore + 1, "Add Rule didn't add a rule");
		BaseRule added = context.computeOnClient(client -> JuiceClient.CONFIG.rules.getLast());

		// Picking a block through the picker, then back out level by level.
		context.setScreen(() -> {
			Screen settings = new JuiceClientModMenu().getModConfigScreenFactory().create(null);
			return new JuiceClientRuleBlocksScreen(new JuiceClientRuleScreen(settings, added), settings, added);
		});
		context.waitTicks(5);
		context.getInput().typeChars("Sponge");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_blocks");
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> added.blocks().contains(Blocks.SPONGE), TIMEOUT_TICKS);
		context.clickScreenButton("gui.done");
		context.waitFor(client -> client.gui.screen() instanceof JuiceClientRuleScreen, TIMEOUT_TICKS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_edit_chosen");

		// Deleting asks first, and No keeps the rule.
		context.clickScreenButton("options.juiceclient.rule.delete");
		context.waitFor(client -> client.gui.screen() instanceof ConfirmScreen, TIMEOUT_TICKS);
		context.clickScreenButton("gui.no");
		context.waitFor(client -> client.gui.screen() instanceof JuiceClientRuleScreen, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> JuiceClient.CONFIG.rules.contains(added)), "Answering No deleted the rule");
		context.clickScreenButton("options.juiceclient.rule.delete");
		context.waitFor(client -> client.gui.screen() instanceof ConfirmScreen, TIMEOUT_TICKS);
		context.clickScreenButton("gui.yes");
		context.waitFor(client -> client.gui.screen() instanceof JuiceClientRulesScreen, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> !JuiceClient.CONFIG.rules.contains(added)), "Answering Yes kept the rule");
		context.waitTicks(5);

		// Done goes back to the settings screen, which must draw properly on being returned to.
		context.clickScreenButton("gui.done");
		context.waitFor(client -> client.gui.screen() instanceof JuiceClientConfigScreen, TIMEOUT_TICKS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_settings_returned");

		// Searching the settings: a setting near the bottom comes up with its section's title, a section's title brings
		// the whole section, and no match says so.
		int allRows = context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows());
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter("anti drop"));
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_settings_search");
		int antiDropRows = context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows());
		check(antiDropRows == 3, "Anti Drop should show with its section and subsection titles: " + antiDropRows);
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter("trajectory color"));
		context.waitTicks(2);
		int colorRows = context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows());
		check(colorRows == 4, "A color field should show with its label: " + colorRows);
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter("free look"));
		context.waitTicks(2);
		int freeLookRows = context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows());
		// The Free Look section, and its key under Keys.
		check(freeLookRows == 4, "A matching section should show whole: " + freeLookRows);
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter("zzzz"));
		context.waitTicks(2);
		check(context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows()) == 1, "No match should show one message row");
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter(""));
		context.waitTicks(2);
		check(context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows()) == allRows, "Clearing the search should show everything again");

		// The index jumps to a section, clearing any search: its title ends up at the top of the list.
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter("anti drop"));
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).jumpTo("options.juiceclient.section.tools"));
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_settings_index");
		check(context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).shownRows()) == allRows, "Jumping should clear the search");
		int toolsOffset = context.computeOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).sectionOffset("options.juiceclient.section.tools"));
		check(toolsOffset >= -2 && toolsOffset <= 12, "Tools should be at the top of the list after jumping to it: " + toolsOffset);
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).jumpTo("options.juiceclient.section.bases"));
		context.setScreen(() -> null);

		// The light sources rule leads to the excluded blocks, and can't be deleted.
		BaseRule light = context.computeOnClient(client -> JuiceClient.CONFIG.rules.getFirst());
		check(light.lightSources, "Light sources should be the first default rule");
		context.setScreen(() -> new JuiceClientRuleScreen(null, light));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_rule_light");
		context.setScreen(() -> null);
	}

	/** Logs which rules structures set off by themselves, since that's what would make a rule a false alarm. */
	private static void surveyStructures(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		String[] structures = {
				"village_plains", "village_desert", "village_savanna", "village_snowy", "village_taiga",
				"igloo", "jungle_pyramid", "desert_pyramid", "swamp_hut", "pillager_outpost", "mansion", "monument", "shipwreck",
				"mineshaft", "stronghold", "ancient_city", "trial_chambers", "trail_ruins", "ruined_portal",
				"fortress", "bastion_remnant", "end_city"
		};
		int x = 4000;

		for (String structure : structures) {
			teleport(context, server, connection, x, 4000);
			// Client chunks can arrive before the server considers the player's own area fully loaded.
			context.waitTicks(40);
			int placeX = x;
			String placed = server.computeOnServer(minecraftServer -> {
				try {
					return "placed " + minecraftServer.getCommands().getDispatcher().execute(
							"place structure minecraft:" + structure + " " + placeX + " 64 4000",
							minecraftServer.createCommandSourceStack()
					);
				} catch (CommandSyntaxException e) {
					return e.getMessage();
				}
			});
			context.waitTicks(60);
			Map<String, Integer> matches = context.computeOnClient(client -> JuiceClient.TRACKER.matchesPerRule());
			JuiceClient.LOGGER.info("Structure survey: {} ({}) -> {}", structure, placed, matches);
			x += 2000;
		}

		teleport(context, server, connection, 8, 8);
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		connection.waitForChunksDownload();
	}

	/** Waits for the player to arrive first. Before that, waiting for chunks only sees the old position's chunks. */
	private static void teleport(ClientGameTestContext context, TestServerContext server, TestServerConnection connection, int x, int z) {
		server.runCommand("tp @a " + x + " 100 " + z);
		context.waitFor(client -> client.player.blockPosition().getX() == x && client.player.blockPosition().getZ() == z, TIMEOUT_TICKS);
		connection.waitForChunksDownload();
	}

	private static void buildScene(ClientGameTestContext context, TestServerContext server) {
		// A stone shell, so the torch inside can only be visible through walls.
		server.runCommand("fill 54 98 6 58 102 10 minecraft:stone hollow");
		server.runCommand("setblock 56 99 8 minecraft:stone");
		server.runCommand("setblock 56 100 8 minecraft:torch");
		server.runCommand("setblock 72 99 24 minecraft:stone");
		server.runCommand("setblock 72 100 24 minecraft:lantern");
		int renderDistance = context.computeOnClient(client -> client.options.getEffectiveRenderDistance());
		JuiceClient.LOGGER.info("Effective render distance: {}", renderDistance);
		server.runCommand("setblock -24 99 -8 minecraft:stone");
		server.runCommand("setblock -24 100 -8 minecraft:torch");

		awaitSource(context, ENCLOSED_TORCH, true);
		awaitSource(context, FAR_TORCH, true);
		awaitSource(context, BEHIND_TORCH, true);
	}

	private static void testTracerModes(ClientGameTestContext context, TestServerContext server) {
		BlockPos secondTorch = new BlockPos(60, 100, 8);
		server.runCommand("setblock 60 99 8 minecraft:stone");
		server.runCommand("setblock 60 100 8 minecraft:torch");
		awaitSource(context, secondTorch, true);

		// Standing right next to the enclosed torch, it's the nearest source in the nearest chunk.
		Vec3 camera = Vec3.atCenterOf(ENCLOSED_TORCH);
		List<Long> every = targets(context, camera, TracerMode.EVERY_SOURCE);
		List<Long> perChunk = targets(context, camera, TracerMode.NEAREST_PER_CHUNK);
		List<Long> nearestChunk = targets(context, camera, TracerMode.NEAREST_CHUNK);

		check(every.size() == 4 && every.contains(secondTorch.asLong()), "Every Source should target all 4 sources: " + every);
		check(perChunk.size() == 3 && !perChunk.contains(secondTorch.asLong()), "Nearest per Chunk should target one source per chunk: " + perChunk);
		check(nearestChunk.equals(List.of(ENCLOSED_TORCH.asLong())), "Nearest Chunk Only should target only the nearest source: " + nearestChunk);

		int[] colors = context.computeOnClient(client -> JuiceClient.TRACKER.snapshot(camera, TracerMode.EVERY_SOURCE).stream()
				.flatMapToInt(highlight -> java.util.Arrays.stream(highlight.targetColors())).distinct().toArray());
		check(colors.length == 1 && colors[0] == (BaseRule.lightSources().colorArgb() | 0xFF000000), "Tracers should be in the rule's color: " + java.util.Arrays.toString(colors));
		context.runOnClient(client -> JuiceClient.CONFIG.rules.getFirst().showTracer = false);
		check(targets(context, camera, TracerMode.EVERY_SOURCE).isEmpty(), "A rule with tracers off still has tracers");
		check(targets(context, camera, TracerMode.NEAREST_CHUNK).isEmpty(), "A rule with tracers off can still be the nearest chunk traced");
		context.runOnClient(client -> JuiceClient.CONFIG.rules.getFirst().showTracer = true);

		// Highlights stay on every chunk, whatever the tracer target.
		int chunks = context.computeOnClient(client -> JuiceClient.TRACKER.snapshot(camera, TracerMode.NEAREST_CHUNK).size());
		check(chunks == 3, "Nearest Chunk Only should keep all chunk highlights: " + chunks);

		// The busiest chunk wins even when another chunk is closer. Its nearest source is the target.
		Vec3 besideBehindTorch = Vec3.atCenterOf(BEHIND_TORCH);
		List<Long> mostSources = targets(context, besideBehindTorch, TracerMode.MOST_SOURCES);
		check(mostSources.equals(List.of(ENCLOSED_TORCH.asLong())), "Most Sources should target the 2-source chunk: " + mostSources);

		server.runCommand("setblock 60 100 8 minecraft:air");
		awaitSource(context, secondTorch, false);

		// With every chunk now tied at one source, the closest one wins.
		List<Long> tied = targets(context, besideBehindTorch, TracerMode.MOST_SOURCES);
		check(tied.equals(List.of(BEHIND_TORCH.asLong())), "Most Sources should break ties by distance: " + tied);
	}

	private static void testFreeLook(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		// Survival-style body on a floor, looking at the stone in front of its feet, with a light source nearby.
		// There first, so that the area is loaded to build in, whichever test was last.
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a -63.5 100 -63.5 0 60");
		connection.waitForChunksDownload();
		context.waitTicks(20);
		server.runCommand("fill -72 99 -72 -56 99 -56 minecraft:stone");
		server.runCommand("setblock -60 100 -62 minecraft:torch");
		server.runCommand("gamemode creative @a");
		server.runCommand("tp @a -63.5 100 -63.5 0 60");
		context.waitTicks(20);
		// Coming from far off, the floor can take a moment more to arrive: until it has, the look goes past it.
		context.waitFor(client -> client.hitResult instanceof BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK, TIMEOUT_TICKS);

		Vec3 bodyPosition = context.computeOnClient(client -> client.player.position());
		float bodyYaw = context.computeOnClient(client -> client.player.getYRot());
		BlockPos lookedAt = context.computeOnClient(client -> ((BlockHitResult) client.hitResult).getBlockPos());

		// Control: whether simulated mouse movement reaches the game at all depends on the window having focus.
		context.getInput().moveCursor(200, 0);
		context.waitTicks(5);
		float controlYaw = context.computeOnClient(client -> client.player.getYRot());
		boolean windowActive = context.computeOnClient(Minecraft::isWindowActive);
		JuiceClient.LOGGER.info("Simulated mouse control: body yaw {} -> {}, windowActive={}", bodyYaw, controlYaw, windowActive);
		context.runOnClient(client -> {
			client.player.setYRot(bodyYaw);
			client.player.yRotO = bodyYaw;
		});
		context.waitTicks(1);

		InputConstants.Key freeLookKey = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_R);
		context.getInput().pressKey(freeLookKey);
		context.waitFor(client -> FreeLook.isActive(), TIMEOUT_TICKS);

		// Clicks stay away from the body: the block survives here, and breaks to the same click below.
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		check(context.computeOnClient(client -> !client.level.getBlockState(lookedAt).isAir()), "Clicking during free look broke a block");

		// The movement keys and mouse steer the camera and leave the body where it was.
		context.getInput().holdKeyFor(options -> options.keyDown, 20);
		// The same call MouseHandler#turnPlayer makes for real mouse movement.
		context.runOnClient(client -> client.player.turn(200, 0));
		context.waitTicks(5);
		Vec3 cameraPosition = context.computeOnClient(client -> client.gameRenderer.mainCamera().position());
		float cameraYaw = context.computeOnClient(client -> client.gameRenderer.mainCamera().yRot());
		check(cameraPosition.distanceTo(bodyPosition) > 3.0, "Camera didn't move: " + cameraPosition);
		check(Math.abs(cameraYaw - bodyYaw) > 1F, "Camera didn't turn: " + cameraYaw);
		check(context.computeOnClient(client -> client.player.position().distanceTo(bodyPosition) < 0.01), "Body moved during free look");
		check(context.computeOnClient(client -> Math.abs(client.player.getYRot() - bodyYaw) < 0.01F), "Body turned during free look");
		check(context.computeOnClient(client -> client.player.input.getClass() == ClientInput.class), "Body still has keyboard input");

		context.runOnClient(client -> client.player.turn(-200, 0));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_freelook");

		// Coming back restores control of the body.
		context.getInput().pressKey(freeLookKey);
		context.waitFor(client -> !FreeLook.isActive(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.gameRenderer.mainCamera().position().distanceTo(client.player.getEyePosition()) < 1.0), "Camera didn't return to the body");
		check(context.computeOnClient(client -> client.player.input.getClass() != ClientInput.class), "Body didn't get its input back");

		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> client.level.getBlockState(lookedAt).isAir(), TIMEOUT_TICKS);

		testFreeLookDamage(context, server, freeLookKey);

		// Left on when leaving the world, so the caller can check that it switches itself off.
		server.runCommand("gamemode spectator @a");
		context.getInput().pressKey(freeLookKey);
		context.waitFor(client -> FreeLook.isActive(), TIMEOUT_TICKS);
	}

	private static void testFreeLookDamage(ClientGameTestContext context, TestServerContext server, InputConstants.Key freeLookKey) {
		server.runCommand("gamemode survival @a");
		// Healing back to full below relies on natural healing, which needs a full hunger bar, whatever earlier tests left.
		server.runOnServer(minecraftServer -> {
			ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.getFoodData().setFoodLevel(20);
			player.getFoodData().setSaturation(20F);
			JuiceClient.LOGGER.info("Free look damage test starting at health {}", player.getHealth());
		});
		server.runCommand("effect give @a minecraft:instant_damage 1 0");
		context.waitFor(client -> client.player.getHealth() < client.player.getMaxHealth(), TIMEOUT_TICKS);

		// Started while still flashing from that hit, it stays on. So does healing.
		context.getInput().pressKey(freeLookKey);
		context.waitFor(client -> FreeLook.isActive(), TIMEOUT_TICKS);
		context.waitTicks(20);
		check(context.computeOnClient(client -> FreeLook.isActive()), "An earlier hit switched free look off");
		server.runCommand("effect give @a minecraft:instant_health 1 0");
		context.waitFor(client -> client.player.getHealth() == client.player.getMaxHealth(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> FreeLook.isActive()), "Healing switched free look off");

		// A new hit does, and the body gets its controls back.
		hurtPlayer(server, 2F);
		context.waitFor(client -> !FreeLook.isActive(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.input.getClass() != ClientInput.class), "Body didn't get its input back after damage");
		context.waitTicks(20);

		// A hit absorbed by golden hearts leaves health untouched, and still counts.
		server.runCommand("effect give @a minecraft:absorption 30 1");
		context.waitFor(client -> client.player.getAbsorptionAmount() > 0F, TIMEOUT_TICKS);
		float healthBeforeAbsorbedHit = context.computeOnClient(client -> client.player.getHealth());
		context.getInput().pressKey(freeLookKey);
		context.waitFor(client -> FreeLook.isActive(), TIMEOUT_TICKS);
		context.waitTicks(5);
		hurtPlayer(server, 1F);
		context.waitFor(client -> !FreeLook.isActive(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getHealth() >= healthBeforeAbsorbedHit), "Absorbed hit test lost health");
	}

	private static void hurtPlayer(TestServerContext server, float amount) {
		server.runOnServer(minecraftServer -> {
			ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.invulnerableTime = 0;
			player.hurtServer(player.level(), player.damageSources().generic(), amount);
		});
	}

	private static void testBusynessGradient() {
		int base = 0x1800FFFF;
		check(JuiceClientRenderer.busyness(1) == 0F, "A single source should have no extra brightness");
		check(JuiceClientRenderer.brighten(base, 0F) == base, "A single source should keep the configured color");
		check(JuiceClientRenderer.busyness(32) == 1F && JuiceClientRenderer.busyness(5000) == 1F, "Brightness should cap at 32 sources");

		int previousAlpha = -1;
		int previousRed = -1;

		for (int count : new int[] {1, 2, 4, 8, 16, 32}) {
			int color = JuiceClientRenderer.brighten(base, JuiceClientRenderer.busyness(count));
			check(color >>> 24 > previousAlpha && (color >> 16 & 0xFF) > previousRed, "Should get brighter at " + count + " sources: " + Integer.toHexString(color));
			previousAlpha = color >>> 24;
			previousRed = color >> 16 & 0xFF;
		}

		// A color set fully transparent stays that way, and opaque white can't overflow.
		check(JuiceClientRenderer.brighten(0x00FF0000, 1F) >>> 24 == 0, "Transparent colors should stay transparent");
		check(JuiceClientRenderer.brighten(0xFFFFFFFF, 1F) == 0xFFFFFFFF, "White should stay white");

		check(JuiceClientRenderer.isCameraInChunk(new Vec3(16.0, 300.0, 31.9), 1, 1), "Camera should count as in its own chunk, at any height");
		check(!JuiceClientRenderer.isCameraInChunk(new Vec3(15.9, 100.0, 16.0), 1, 1), "Camera in the next chunk over shouldn't count");
		check(JuiceClientRenderer.isCameraInChunk(new Vec3(-0.5, 100.0, -16.5), -1, -2), "Negative coordinates should round down");
	}

	private static void takeBusynessScreenshot(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		// Side by side: chunks with 1, 8 and 64 sources.
		server.runCommand("fill 16 99 48 63 99 63 minecraft:stone");
		server.runCommand("setblock 24 100 56 minecraft:torch");
		server.runCommand("fill 32 100 48 35 100 49 minecraft:torch");
		server.runCommand("fill 48 100 48 55 100 55 minecraft:torch");
		awaitSource(context, new BlockPos(55, 100, 55), true);

		context.runOnClient(client -> JuiceClient.CONFIG.showTracers = false);
		server.runCommand("tp @a 40 118 34 0 45");
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_busyness");
		context.runOnClient(client -> JuiceClient.CONFIG.showTracers = true);
	}

	private static List<Long> targets(ClientGameTestContext context, Vec3 camera, TracerMode mode) {
		return context.computeOnClient(client -> targets(JuiceClient.TRACKER.snapshot(camera, mode)));
	}

	private static void testAutoEatMobs(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoEatMobRange == 10), "Auto eat should wait for mobs within 10 blocks");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:cooked_beef 8");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);

		// A zombie 8 blocks away holds off the meal.
		server.runCommand("summon minecraft:zombie 16.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitTicks(30);
		check(context.computeOnClient(client -> !AutoEat.isEating() && client.player.getInventory().getItem(5).getCount() == 8), "Shouldn't eat with a zombie 8 blocks away");

		// Gone, the meal goes ahead.
		server.runCommand("kill @e[type=minecraft:zombie]");
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(15);

		// One coming close mid-meal stops it, and the sword is back in hand.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		server.runCommand("summon minecraft:zombie 10.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0 && !client.player.isUsingItem()),
				"A zombie coming close should stop the meal, with the sword back in hand");
		check(context.computeOnClient(client -> client.player.getInventory().getItem(5).getCount() == 7), "The stopped meal shouldn't be eaten");

		// Behind a wall, it can't get at the player, so the meal goes ahead.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(20));
		server.runCommand("kill @e[type=minecraft:zombie]");
		server.runCommand("fill 10 99 6 10 103 11 minecraft:stone");
		server.runCommand("summon minecraft:zombie 11.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		server.runCommand("fill 10 99 6 10 103 11 minecraft:air");
		context.waitTicks(15);

		// Further away than the range, it doesn't matter; nor with the range off.
		server.runCommand("kill @e[type=minecraft:zombie]");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		server.runCommand("summon minecraft:zombie 21.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		server.runCommand("kill @e[type=minecraft:zombie]");
		context.waitTicks(15);
		context.runOnClient(client -> JuiceClient.CONFIG.autoEatMobRange = 0);
		server.runCommand("summon minecraft:zombie 10.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);

		context.runOnClient(client -> JuiceClient.CONFIG.autoEatMobRange = 10);
		server.runCommand("kill @e[type=minecraft:zombie]");
		context.waitTicks(15);

		// Not while running, and setting off at a sprint stops a meal; walking is fine.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(20));
		server.runCommand("fill 8 99 7 60 99 9 minecraft:barrier");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:cooked_beef 8");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.runOnClient(client -> {
			client.options.keySprint.setDown(true);
			client.options.keyUp.setDown(true);
		});
		context.waitTicks(30);
		check(context.computeOnClient(client -> !AutoEat.isEating() && client.player.getInventory().getItem(5).getCount() == 8 && client.player.getX() > 12),
				"Shouldn't eat while running");
		// Letting go of sprint keeps the run going until the player stops, as in the game.
		context.runOnClient(client -> {
			client.options.keySprint.setDown(false);
			client.options.keyUp.setDown(false);
		});
		context.waitTicks(3);
		context.runOnClient(client -> client.options.keyUp.setDown(true));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.options.keyUp.isDown()), "Should eat while walking");
		context.runOnClient(client -> client.options.keySprint.setDown(true));
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(5).getCount() == 8 && client.player.getInventory().getSelectedSlot() == 0),
				"Sprinting off should stop the meal, with the sword back in hand");
		context.runOnClient(client -> {
			client.options.keySprint.setDown(false);
			client.options.keyUp.setDown(false);
		});
		server.runCommand("fill 8 99 7 60 99 9 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");

		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(20));
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		context.waitTicks(5);
	}

	private static void testAutoGap(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoGap && JuiceClient.CONFIG.autoGapHealth == 5), "Auto gap should start on, at 5 hearts");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:enchanted_golden_apple 2");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:golden_apple 2");
		// Auto Eat off, and a zombie close by: neither holds off a golden apple.
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			JuiceClient.CONFIG.autoEat = false;
		});
		server.runCommand("summon minecraft:zombie 10.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(5);

		// Above 5 hearts, nothing.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(12F));
		context.waitTicks(20);
		check(context.computeOnClient(client -> !AutoEat.isEating() && client.player.getInventory().getItem(6).getCount() == 2), "Shouldn't eat a golden apple above 5 hearts");

		// At 4 hearts, the golden apple first, then the sword is back.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(8F));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 6), "The golden apple should come before the enchanted one");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(6).getCount() == 1 && client.player.getInventory().getSelectedSlot() == 0
				&& client.player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)), "One golden apple should be eaten, with Regeneration, and the sword back");

		// With Regeneration still going, no more.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(6F));
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(6).getCount() == 1 && !AutoEat.isEating()), "Shouldn't eat another with Regeneration on");

		// With no golden apple left, the enchanted one.
		server.runCommand("effect clear @a");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:air");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(6F));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 4), "With no golden apple, the enchanted one should be eaten");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);

		// Off, nothing.
		server.runCommand("effect clear @a");
		context.runOnClient(client -> JuiceClient.CONFIG.autoGap = false);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(6F));
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(4).getCount() == 1 && !AutoEat.isEating()), "Auto gap shouldn't act while off");

		// With none in the hotbar, a golden apple comes down from the inventory, ahead of the enchanted one, only once health
		// is low, and not while running, as anticheats hold back a player moving items while moving.
		server.runCommand("effect clear @a");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		server.runCommand("item replace entity @a hotbar.4 with minecraft:air");
		server.runCommand("fill 8 99 8 30 99 8 minecraft:barrier");
		server.runCommand("item replace entity @a inventory.5 with minecraft:enchanted_golden_apple");
		server.runCommand("item replace entity @a inventory.9 with minecraft:golden_apple 3");
		context.waitTicks(5);
		context.runOnClient(client -> JuiceClient.CONFIG.autoGap = true);
		context.waitTicks(30);
		check(context.computeOnClient(client -> hotbarSlotOf(client.player.getInventory(), Items.GOLDEN_APPLE) < 0
				&& client.player.getInventory().getItem(18).is(Items.GOLDEN_APPLE)), "A golden apple shouldn't be moved at full health");

		for (int tick = 0; tick < 30; tick++) {
			context.runOnClient(client -> client.player.setDeltaMovement(0.2, client.player.getDeltaMovement().y, 0));
			context.waitTicks(1);

			if (tick == 3) {
				// Hungry enough that health doesn't climb back above the level on its own.
				server.runOnServer(minecraftServer -> {
					var player = minecraftServer.getPlayerList().getPlayers().getFirst();
					player.getFoodData().setFoodLevel(17);
					player.setHealth(6F);
				});
			}
		}

		check(context.computeOnClient(client -> hotbarSlotOf(client.player.getInventory(), Items.GOLDEN_APPLE) < 0
				&& client.player.getInventory().getItem(18).is(Items.GOLDEN_APPLE)), "A golden apple shouldn't be moved while running");
		context.waitFor(client -> hotbarSlotOf(client.player.getInventory(), Items.GOLDEN_APPLE) >= 0, TIMEOUT_TICKS);
		int stocked = context.computeOnClient(client -> hotbarSlotOf(client.player.getInventory(), Items.GOLDEN_APPLE));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == stocked), "The golden apple moved down should be eaten");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> {
			var inventory = minecraftServer.getPlayerList().getPlayers().getFirst().getInventory();
			return inventory.getItem(stocked).is(Items.GOLDEN_APPLE) && inventory.getItem(stocked).getCount() == 2 && inventory.getItem(18).isEmpty()
					&& inventory.getItem(14).is(Items.ENCHANTED_GOLDEN_APPLE) && inventory.getItem(0).is(Items.IRON_SWORD);
		}), "Once standing still, the golden apples should be in the hotbar, one eaten, and the enchanted one left");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should be back after the golden apple");

		// With a full hotbar, the least useful thing makes way and goes where the apple was: the dirt, over the pickaxe,
		// bread and cobwebs. The sword in hand, the axe, pearls, potion and shield are never moved out. Full health while
		// the hotbar fills, so nothing comes down into a slot not yet filled.
		server.runCommand("effect clear @a");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		context.waitTicks(2);
		server.runCommand("clear @a");
		String[] hotbar = {"iron_sword", "diamond_axe", "ender_pearl 4", "bread 5", "stone_pickaxe", "cobweb 4", "dirt 32", "splash_potion", "shield"};

		for (int slot = 0; slot < hotbar.length; slot++) {
			server.runCommand("item replace entity @a hotbar." + slot + " with minecraft:" + hotbar[slot]);
		}

		server.runCommand("item replace entity @a inventory.9 with minecraft:golden_apple 2");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);
		int dirtWay = context.computeOnClient(client -> AutoEat.freeHotbarSlot(client.player.getInventory(), JuiceClient.CONFIG, new net.minecraft.world.item.ItemStack(Items.GOLDEN_APPLE)));
		check(dirtWay == 6, "The dirt should make way for a golden apple, not slot " + dirtWay + ": "
				+ context.computeOnClient(client -> client.player.getInventory().getItem(dirtWay < 0 ? 0 : dirtWay).toString()));
		check(context.computeOnClient(client -> {
			Inventory inventory = client.player.getInventory();
			inventory.setSelectedSlot(6);
			int slot = AutoEat.freeHotbarSlot(inventory, JuiceClient.CONFIG, new net.minecraft.world.item.ItemStack(Items.GOLDEN_APPLE));
			inventory.setSelectedSlot(0);
			return slot == 3 || slot == 4 || slot == 5;
		}), "With the dirt in hand, something else should make way");
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.getFoodData().setFoodLevel(17);
			player.setHealth(6F);
		});
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 6), "The golden apple should be eaten from where the dirt was");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> {
			var inventory = minecraftServer.getPlayerList().getPlayers().getFirst().getInventory();
			return inventory.getItem(6).is(Items.GOLDEN_APPLE) && inventory.getItem(6).getCount() == 1 && inventory.getItem(18).is(Items.DIRT)
					&& inventory.getItem(18).getCount() == 32 && inventory.getItem(0).is(Items.IRON_SWORD) && inventory.getItem(1).is(Items.DIAMOND_AXE)
					&& inventory.getItem(2).is(Items.ENDER_PEARL) && inventory.getItem(3).is(Items.BREAD) && inventory.getItem(4).is(Items.STONE_PICKAXE)
					&& inventory.getItem(5).is(Items.COBWEB) && inventory.getItem(7).is(Items.SPLASH_POTION) && inventory.getItem(8).is(Items.SHIELD);
		}), "The dirt should have gone where the golden apple was, and the rest stayed");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should be back after the golden apple");

		// With nothing worth giving up, no golden apple comes down.
		server.runCommand("effect clear @a");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		context.waitTicks(2);
		server.runCommand("clear @a");
		String[] kept = {"iron_sword", "diamond_axe", "ender_pearl 4", "bow", "crossbow", "trident", "splash_potion", "shield", "water_bucket"};

		for (int slot = 0; slot < kept.length; slot++) {
			server.runCommand("item replace entity @a hotbar." + slot + " with minecraft:" + kept[slot]);
		}

		server.runCommand("item replace entity @a inventory.9 with minecraft:golden_apple 2");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(6F));
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(18).is(Items.GOLDEN_APPLE) && !AutoEat.isEating()),
				"Nothing worth keeping should make way for a golden apple");

		// Auto Gap comes before Auto Eat: health dropping low halfway through bread stops it for a golden apple.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		context.waitTicks(2);
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:bread 8");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:golden_apple 2");
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			JuiceClient.CONFIG.autoEat = true;
		});
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitFor(client -> AutoEat.isEating() && client.player.getInventory().getSelectedSlot() == 3, TIMEOUT_TICKS);
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(6F));
		context.waitFor(client -> AutoEat.isEating() && client.player.getInventory().getSelectedSlot() == 5, 10);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(3).getCount() == 8), "The bread should be stopped for the golden apple");
		context.waitFor(client -> !AutoEat.isEating() && client.player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(5).getCount() == 1), "One golden apple should have been eaten");
		context.runOnClient(client -> JuiceClient.CONFIG.autoEat = false);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(20));
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("fill 9 99 8 30 99 8 minecraft:air");

		// Back on only once health is full again and the apples are gone, so none is eaten on the way out.
		server.runCommand("kill @e[type=minecraft:zombie]");
		server.runCommand("effect clear @a");
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.setHealth(20F);
			player.getFoodData().setFoodLevel(20);
		});
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		context.waitTicks(5);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoGap = true;
			JuiceClient.CONFIG.autoEat = true;
		});
	}

	private static void testItemLabelDistance() {
		String label = com.juiceclient.JuiceClientRenderer.itemLabel("Diamond x3", 12.4);
		check(label.equals("Diamond x3 · 12m"), "Item labels should end with the distance: " + label);
	}

	private static List<Long> targets(List<BaseTracker.ChunkHighlight> highlights) {
		List<Long> targets = new ArrayList<>();

		for (BaseTracker.ChunkHighlight highlight : highlights) {
			for (long target : highlight.targets()) {
				targets.add(target);
			}
		}

		return targets;
	}

	private static void takeScreenshots(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_on");

		// The ESP switch off takes the highlights, tracers and labels of finds with it, but not the rest.
		context.runOnClient(client -> JuiceClient.CONFIG.espEnabled = false);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_esp_off");
		check(context.computeOnClient(client -> com.juiceclient.ModuleSplash.groups(JuiceClient.CONFIG, false).stream()
				.noneMatch(group -> group.title().getString().equals("Block and Entity ESP"))), "The splash shouldn't list ESP while it's off");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.espEnabled = true;
			check(SectionToggle.BASES.toggle(JuiceClient.CONFIG) == false && !JuiceClient.CONFIG.espEnabled, "The ESP key should turn the switch off");
			check(SectionToggle.BASES.toggle(JuiceClient.CONFIG) && JuiceClient.CONFIG.espEnabled && JuiceClient.CONFIG.showChunkHighlights,
					"The ESP key should turn it back on as it was");
			SectionToggle.forgetAll();
		});
		context.waitTicks(5);

		context.runOnClient(client -> JuiceClient.CONFIG.showChunkHighlights = false);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_tracers_only");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.showChunkHighlights = true;
			JuiceClient.CONFIG.showTracers = false;
		});
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_highlights_only");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.showTracers = true;
			JuiceClient.CONFIG.tracerMode = TracerMode.NEAREST_CHUNK;
		});
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_nearest_chunk");

		context.runOnClient(client -> JuiceClient.CONFIG.tracerMode = TracerMode.MOST_SOURCES);
		context.setScreen(() -> new JuiceClientModMenu().getModConfigScreenFactory().create(null));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_settings_most_sources");
		context.setScreen(() -> null);
		context.runOnClient(client -> JuiceClient.CONFIG.tracerMode = TracerMode.NEAREST_PER_CHUNK);

		context.runOnClient(client -> JuiceClient.CONFIG.enabled = false);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_off");
		context.runOnClient(client -> JuiceClient.CONFIG.enabled = true);

		// Inside a highlighted chunk, where box edges pass behind the camera.
		server.runCommand("tp @a 50.5 106 2.5 -60 25");
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_inside_chunk");
	}

	private static void testMobTracers(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.mobTracers && !JuiceClient.CONFIG.hasMobTracers()), "Mob tracers should start on, with no mobs chosen");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode creative @a");
		server.runCommand("summon minecraft:pig 20.5 100 2.5 {NoAI:1b,Tags:[\"traced\"]}");
		server.runCommand("summon minecraft:pig 20.5 100 14.5 {NoAI:1b,Tags:[\"traced\"]}");
		server.runCommand("summon minecraft:creeper 24.5 100 8.5 {NoAI:1b,Tags:[\"traced\"]}");
		connection.waitForChunksRender();
		context.waitTicks(10);
		check(context.computeOnClient(client -> JuiceClient.RENDERER.tracedMobCount()) == 0, "With no mobs chosen, nothing should be traced");

		context.runOnClient(client -> JuiceClient.CONFIG.setMobTraced(EntityTypes.PIG, true));
		context.waitFor(client -> JuiceClient.RENDERER.tracedMobCount() == 2, TIMEOUT_TICKS);
		List<Vec3> traced = context.computeOnClient(client -> JuiceClientRenderer.tracedMobs(client.level, JuiceClient.CONFIG, new Vec3(8.5, 101, 8.5), 1F));
		check(traced.size() == 2 && traced.stream().allMatch(mob -> Math.abs(mob.x - 20.5) < 0.01 && mob.y > 100 && mob.y < 101),
				"The tracers should go to the middle of each pig: " + traced);

		context.runOnClient(client -> JuiceClient.CONFIG.setMobTraced(EntityTypes.CREEPER, true));
		context.waitFor(client -> JuiceClient.RENDERER.tracedMobCount() == 3, TIMEOUT_TICKS);
		context.waitFor(client -> !JuiceClient.SPLASH.isShowing(), 400);
		context.takeScreenshot("juiceclient_mob_tracers");

		context.runOnClient(client -> JuiceClient.CONFIG.mobTracers = false);
		context.waitFor(client -> JuiceClient.RENDERER.tracedMobCount() == 0, TIMEOUT_TICKS);
		context.runOnClient(client -> JuiceClient.CONFIG.mobTracers = true);

		check(context.computeOnClient(client -> {
			JuiceClientConfig loaded = JuiceClientConfig.fromProperties(JuiceClient.CONFIG.toProperties());
			return loaded.isMobTraced(EntityTypes.PIG) && loaded.isMobTraced(EntityTypes.CREEPER) && !loaded.isMobTraced(EntityTypes.ZOMBIE);
		}), "Traced mobs should be saved and loaded");

		// Opened, the search takes typing straight away, without a click.
		context.runOnClient(client -> client.gui.setScreen(new JuiceClientConfigScreen(null)));
		context.waitTicks(5);
		context.getInput().typeChars("tracer");
		context.waitTicks(2);
		check(context.computeOnClient(client -> client.gui.screen() instanceof JuiceClientConfigScreen settings && settings.searchText().equals("tracer")),
				"Typing on opening the settings should go into the search");
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).jumpTo("options.juiceclient.section.bases"));

		// Clicked with the mouse in the settings, as a player would.
		context.runOnClient(client -> client.gui.setScreen(new JuiceClientConfigScreen(null)));
		context.waitTicks(5);
		String tracedMobs = context.computeOnClient(client -> net.minecraft.network.chat.Component.translatable("options.juiceclient.mobTracerMobs").getString());

		context.runOnClient(client -> findListButton(client.gui.screen(), "Mobs").onPress(new net.minecraft.client.input.KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0)));
		context.waitTicks(5);
		double guiScale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos(427 * guiScale / 2, 300 * guiScale / 2);
		context.getInput().scroll(-5);
		context.waitTicks(5);

		double[] at = context.computeOnClient(client -> {
			var button = findListButton(client.gui.screen(), tracedMobs);
			double scale = client.getWindow().getGuiScale();
			return new double[] {(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale};
		});
		context.takeScreenshot("juiceclient_mob_tracer_button");
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.gui.screen() instanceof MobTracerScreen),
				"Clicking Traced Mobs should open its list, not " + context.computeOnClient(client -> String.valueOf(client.gui.screen())));
		context.takeScreenshot("juiceclient_mob_tracer_screen");
		context.runOnClient(client -> client.gui.setScreen(null));

		context.runOnClient(client -> JuiceClient.CONFIG.clearMobTracers());
		server.runCommand("kill @e[tag=traced]");
		context.waitTicks(5);
	}

	private static void testHotbarFill(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.hotbarFill && !JuiceClient.CONFIG.hasHotbarSlots()), "Hotbar Fill should start on, with no slots assigned");
		server.runCommand("fill 8 99 8 30 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		context.runOnClient(client -> {
			JuiceClientConfig config = JuiceClient.CONFIG;
			config.autoEatResupply = false;
			config.autoGap = false;
			config.hotbarFillDelay = 10;
			config.setHotbarSlotKind(0, HotbarSlotKind.SWORD);
			config.setHotbarSlotKind(1, HotbarSlotKind.PICKAXE);
			config.setHotbarSlotItem(6, Items.COOKED_BEEF);
			config.setHotbarSlotKind(7, HotbarSlotKind.BLOCKS);
			config.setHotbarSlotKind(8, HotbarSlotKind.GOLDEN_APPLE);
			HotbarFill.reset();
			client.player.getInventory().setSelectedSlot(2);
		});
		// Cobblestone was last in the blocks slot, but netherrack breaks quicker, so it comes first.
		server.runCommand("item replace entity @a hotbar.7 with minecraft:cobblestone");
		context.waitTicks(5);
		server.runCommand("item replace entity @a hotbar.7 with minecraft:air");
		server.runCommand("item replace entity @a inventory.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a inventory.1 with minecraft:diamond_sword[enchantments={sharpness:1}]");
		server.runCommand("item replace entity @a inventory.2 with minecraft:netherite_sword[damage=2030]");
		server.runCommand("item replace entity @a inventory.3 with minecraft:golden_pickaxe[enchantments={efficiency:5}]");
		server.runCommand("item replace entity @a inventory.4 with minecraft:diamond_pickaxe");
		server.runCommand("item replace entity @a inventory.5 with minecraft:stone_pickaxe");
		server.runCommand("item replace entity @a inventory.6 with minecraft:bread 10");
		server.runCommand("item replace entity @a inventory.7 with minecraft:cooked_beef 5");
		server.runCommand("item replace entity @a inventory.8 with minecraft:obsidian 64");
		server.runCommand("item replace entity @a inventory.12 with minecraft:netherrack 5");
		server.runCommand("item replace entity @a inventory.13 with minecraft:oak_planks 32");
		server.runCommand("item replace entity @a inventory.9 with minecraft:cobblestone 10");
		server.runCommand("item replace entity @a inventory.10 with minecraft:enchanted_golden_apple");
		server.runCommand("item replace entity @a inventory.11 with minecraft:golden_apple 2");

		context.waitFor(client -> !client.player.getInventory().getItem(8).isEmpty(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).is(Items.DIAMOND_SWORD)), "The sharpened diamond sword should fill the sword slot, not the nearly broken netherite one");
		check(context.computeOnClient(client -> client.player.getInventory().getItem(1).is(Items.DIAMOND_PICKAXE)), "The diamond pickaxe should fill the pickaxe slot, not the fast gold one");
		check(context.computeOnClient(client -> client.player.getInventory().getItem(6).is(Items.COOKED_BEEF)), "The steak slot should get steak, not bread");
		check(context.computeOnClient(client -> client.player.getInventory().getItem(7).is(Items.NETHERRACK)),
				"The blocks slot should get netherrack, quickest to break, not " + context.computeOnClient(client -> client.player.getInventory().getItem(7).toString()));
		check(context.computeOnClient(client -> client.player.getInventory().getItem(8).is(Items.GOLDEN_APPLE)), "A plain golden apple should come before an enchanted one");
		check(context.computeOnClient(client -> client.player.getInventory().getItem(2).isEmpty() && client.player.getInventory().getItem(5).isEmpty()),
				"Unassigned slots should be left empty");

		// Cobblestone and planks break as quickly as each other, so the cobblestone that was there comes back ahead of
		// the bigger stack of planks; with neither, the planks, and the obsidian last of all.
		server.runCommand("item replace entity @a hotbar.7 with minecraft:cobblestone");
		context.waitTicks(5);
		server.runCommand("item replace entity @a hotbar.7 with minecraft:air");
		context.waitFor(client -> client.player.getInventory().getItem(7).isEmpty(), TIMEOUT_TICKS);
		context.waitFor(client -> !client.player.getInventory().getItem(7).isEmpty(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(7).is(Items.COBBLESTONE)), "Of equally hard blocks, the same cobblestone should come back");
		// The move reaches the server a tick after the client makes it; clearing before then would come first.
		context.waitTicks(3);
		server.runCommand("item replace entity @a hotbar.7 with minecraft:air");
		context.waitFor(client -> client.player.getInventory().getItem(7).isEmpty(), TIMEOUT_TICKS);
		context.waitFor(client -> !client.player.getInventory().getItem(7).isEmpty(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(7).is(Items.OAK_PLANKS)), "Planks should come before obsidian");
		context.waitTicks(3);
		server.runCommand("item replace entity @a hotbar.7 with minecraft:air");
		context.waitFor(client -> client.player.getInventory().getItem(7).isEmpty(), TIMEOUT_TICKS);
		context.waitFor(client -> !client.player.getInventory().getItem(7).isEmpty(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(7).is(Items.OBSIDIAN)), "Obsidian should be used once there's nothing else");

		// Only after the delay, and the next best: the iron sword, as the netherite one is nearly broken.
		server.runCommand("item replace entity @a hotbar.0 with minecraft:air");
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).isEmpty()), "The slot shouldn't be filled before the delay");
		context.waitTicks(15);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).is(Items.IRON_SWORD)), "The iron sword should fill the slot after the delay");

		// Not while running.
		server.runCommand("item replace entity @a hotbar.0 with minecraft:air");
		server.runCommand("item replace entity @a inventory.0 with minecraft:stone_sword");

		for (int tick = 0; tick < 30; tick++) {
			context.runOnClient(client -> client.player.setDeltaMovement(0.2, client.player.getDeltaMovement().y, 0));
			context.waitTicks(1);
		}

		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).isEmpty()), "Nothing should be moved while running");
		context.waitFor(client -> client.player.getInventory().getItem(0).is(Items.STONE_SWORD), TIMEOUT_TICKS);

		// Other modules leave an assigned empty slot for what it's kept for.
		server.runCommand("item replace entity @a hotbar.0 with minecraft:air");
		server.runCommand("clear @a minecraft:stone_sword");
		context.waitTicks(3);
		check(context.computeOnClient(client -> AutoEat.resupplySlot(client.player.getInventory(), 0, new ItemStack(Items.BREAD))) == 2,
				"Food shouldn't go into the empty sword slot");
		check(context.computeOnClient(client -> AutoEat.resupplySlot(client.player.getInventory(), 0, new ItemStack(Items.IRON_SWORD))) == 0,
				"A sword can go into the sword slot");

		// Taken from the hotbar as it is, and saved.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:stone_sword");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:bread");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:stick");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:oak_planks");
		context.waitTicks(3);
		context.runOnClient(client -> HotbarFillScreen.fromHotbar(client.player.getInventory(), JuiceClient.CONFIG));
		check(context.computeOnClient(client -> {
			JuiceClientConfig config = JuiceClient.CONFIG;
			return config.hotbarSlotKind(0) == HotbarSlotKind.SWORD && config.hotbarSlotKind(1) == HotbarSlotKind.NONE
					&& config.hotbarSlotKind(3) == HotbarSlotKind.FOOD && config.hotbarSlotKind(4) == HotbarSlotKind.ITEM
					&& config.hotbarSlotItem(4) == Items.STICK && config.hotbarSlotKind(5) == HotbarSlotKind.BLOCKS;
		}), "From Hotbar should assign what's in each slot");
		check(context.computeOnClient(client -> {
			JuiceClientConfig loaded = JuiceClientConfig.fromProperties(JuiceClient.CONFIG.toProperties());
			return loaded.hotbarSlotKind(0) == HotbarSlotKind.SWORD && loaded.hotbarSlotKind(4) == HotbarSlotKind.ITEM
					&& loaded.hotbarSlotItem(4) == Items.STICK && loaded.hotbarSlotKind(5) == HotbarSlotKind.BLOCKS
					&& loaded.hotbarSlotKind(8) == HotbarSlotKind.NONE && loaded.hotbarFillDelay == 10;
		}), "Hotbar slots should be saved and loaded");

		context.runOnClient(client -> client.gui.setScreen(new HotbarFillScreen(null)));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_hotbar_slots");
		context.runOnClient(client -> client.gui.setScreen(null));

		// Hotbar Swap: bar B shares the sword slot, wants blocks and a cobweb where A has a pickaxe and food, and the
		// pickaxe where A keeps pearls. Slot 5 is unassigned on both, so the stick stays.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.1 with minecraft:diamond_pickaxe");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:bread 5");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:ender_pearl 4");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:stick");
		server.runCommand("item replace entity @a inventory.0 with minecraft:oak_planks 32");
		server.runCommand("item replace entity @a inventory.1 with minecraft:cobweb 8");
		context.runOnClient(client -> {
			JuiceClientConfig config = JuiceClient.CONFIG;
			config.hotbarFill = false;
			config.hotbarBar = JuiceClientConfig.BAR_A;

			for (int slot = 0; slot < JuiceClientConfig.HOTBAR_SLOTS; slot++) {
				config.setHotbarSlotKind(JuiceClientConfig.BAR_A, slot, HotbarSlotKind.NONE);
				config.setHotbarSlotKind(JuiceClientConfig.BAR_B, slot, HotbarSlotKind.NONE);
			}
		});
		check(context.computeOnClient(client -> {
			com.juiceclient.HotbarSwap.press(client);
			return JuiceClient.CONFIG.hotbarBar == JuiceClientConfig.BAR_A && !com.juiceclient.HotbarSwap.isSwapping();
		}), "With nothing set on bar B, the swap key shouldn't switch to it");
		context.waitTicks(3);
		context.runOnClient(client -> {
			JuiceClientConfig config = JuiceClient.CONFIG;
			HotbarFillScreen.fromHotbar(client.player.getInventory(), config, JuiceClientConfig.BAR_A);
			config.setHotbarSlotKind(JuiceClientConfig.BAR_A, 4, HotbarSlotKind.NONE);
			config.setHotbarSlotKind(JuiceClientConfig.BAR_B, 0, HotbarSlotKind.SWORD);
			config.setHotbarSlotKind(JuiceClientConfig.BAR_B, 1, HotbarSlotKind.BLOCKS);
			config.setHotbarSlotItem(JuiceClientConfig.BAR_B, 2, Items.COBWEB);
			config.setHotbarSlotKind(JuiceClientConfig.BAR_B, 3, HotbarSlotKind.PICKAXE);
			com.juiceclient.HotbarSwap.press(client);
		});
		context.waitFor(client -> !com.juiceclient.HotbarSwap.isSwapping(), TIMEOUT_TICKS);
		context.waitTicks(3);
		check(context.computeOnClient(client -> {
			Inventory inventory = client.player.getInventory();
			return JuiceClient.CONFIG.hotbarBar == JuiceClientConfig.BAR_B && inventory.getItem(0).is(Items.IRON_SWORD) && inventory.getItem(1).is(Items.OAK_PLANKS)
					&& inventory.getItem(2).is(Items.COBWEB) && inventory.getItem(3).is(Items.DIAMOND_PICKAXE) && inventory.getItem(4).is(Items.STICK)
					&& client.player.getInventory().countItem(Items.BREAD) == 5 && client.player.getInventory().countItem(Items.ENDER_PEARL) == 4;
		}), "Swapping to bar B should bring in its items and keep the rest in the inventory");
		check(context.computeOnClient(client -> {
			JuiceClientConfig loaded = JuiceClientConfig.fromProperties(JuiceClient.CONFIG.toProperties());
			return loaded.hotbarBar == JuiceClientConfig.BAR_B && loaded.hotbarSlotKind(JuiceClientConfig.BAR_B, 1) == HotbarSlotKind.BLOCKS
					&& loaded.hotbarSlotItem(JuiceClientConfig.BAR_B, 2) == Items.COBWEB && loaded.hotbarSlotKind(JuiceClientConfig.BAR_A, 3) == HotbarSlotKind.ENDER_PEARL;
		}), "Both bars and the one in use should be saved and loaded");

		context.runOnClient(client -> com.juiceclient.HotbarSwap.press(client));
		context.waitFor(client -> !com.juiceclient.HotbarSwap.isSwapping(), TIMEOUT_TICKS);
		context.waitTicks(3);
		check(context.computeOnClient(client -> {
			Inventory inventory = client.player.getInventory();
			return JuiceClient.CONFIG.hotbarBar == JuiceClientConfig.BAR_A && inventory.getItem(0).is(Items.IRON_SWORD) && inventory.getItem(1).is(Items.DIAMOND_PICKAXE)
					&& inventory.getItem(2).is(Items.BREAD) && inventory.getItem(3).is(Items.ENDER_PEARL) && inventory.getItem(4).is(Items.STICK);
		}), "Swapping back should bring bar A back");
		context.runOnClient(client -> client.gui.setScreen(new HotbarFillScreen(null)));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_hotbar_bars");
		// Switched to bar B on the screen, clicking a slot changes bar B's slot, again and again, and leaves bar A alone.
		context.getInput().setCursorPos(425, 94);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);

		for (int click = 0; click < 2; click++) {
			context.getInput().setCursorPos(265, 143);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
		}

		check(context.computeOnClient(client -> JuiceClient.CONFIG.hotbarSlotKind(JuiceClientConfig.BAR_B, 0) == HotbarSlotKind.PICKAXE
				&& JuiceClient.CONFIG.hotbarSlotKind(JuiceClientConfig.BAR_A, 0) == HotbarSlotKind.SWORD),
				"Editing bar B should change bar B's slots, not bar A's: B " + context.computeOnClient(client -> JuiceClient.CONFIG.hotbarSlotKind(JuiceClientConfig.BAR_B, 0))
						+ ", A " + context.computeOnClient(client -> JuiceClient.CONFIG.hotbarSlotKind(JuiceClientConfig.BAR_A, 0)));
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			JuiceClient.CONFIG.hotbarFill = true;

			for (int slot = 0; slot < JuiceClientConfig.HOTBAR_SLOTS; slot++) {
				JuiceClient.CONFIG.setHotbarSlotKind(JuiceClientConfig.BAR_B, slot, HotbarSlotKind.NONE);
			}
		});

		context.runOnClient(client -> {
			JuiceClientConfig config = JuiceClient.CONFIG;

			for (int slot = 0; slot < JuiceClientConfig.HOTBAR_SLOTS; slot++) {
				config.setHotbarSlotKind(slot, HotbarSlotKind.NONE);
			}

			config.hotbarFillDelay = 20;
			config.autoEatResupply = true;
			config.autoGap = true;
		});
		server.runCommand("clear @a");
		server.runCommand("fill 9 99 8 30 99 8 minecraft:air");
		context.waitTicks(5);
	}

	private static void testLavaGuard(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.lavaGuard), "Lava Guard should start on");
		// A wall of netherrack east of the player, with lava sources shut in it, and lava under the block stood on.
		server.runCommand("fill 31 99 26 34 103 34 minecraft:netherrack");
		server.runCommand("fill 29 97 29 31 98 31 minecraft:barrier");
		server.runCommand("setblock 30 99 30 minecraft:netherrack");
		server.runCommand("setblock 32 101 30 minecraft:lava");
		server.runCommand("setblock 31 101 28 minecraft:lava");
		server.runCommand("setblock 31 100 33 minecraft:lava");
		server.runCommand("setblock 33 99 32 minecraft:lava");
		server.runCommand("setblock 30 98 30 minecraft:lava");
		server.runCommand("tp @a 30.5 100 30.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect give @a minecraft:fire_resistance infinite 0 true");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:diamond_pickaxe[enchantments={efficiency:5}]");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(20);

		java.util.function.BiFunction<BlockPos, net.minecraft.core.Direction, String> lavaNear = (pos, face) ->
				context.computeOnClient(client -> LavaGuard.lavaNear(client.level, client.player, pos, face));
		net.minecraft.core.Direction west = net.minecraft.core.Direction.WEST;
		check("behind".equals(lavaNear.apply(new BlockPos(31, 101, 30), west)), "Lava behind the block should be found");
		check("above".equals(lavaNear.apply(new BlockPos(31, 100, 28), west)), "Lava above the block should be found");
		check("beside".equals(lavaNear.apply(new BlockPos(31, 100, 32), west)), "Lava beside the block should be found");
		check("below".equals(lavaNear.apply(new BlockPos(30, 99, 30), net.minecraft.core.Direction.UP)), "Lava under the block stood on should be found");
		check(lavaNear.apply(new BlockPos(33, 100, 30), west) == null, "Netherrack all round shouldn't be lava");
		check(lavaNear.apply(new BlockPos(33, 100, 32), west) == null, "Lava under a block not stood on can't flow up to the player");

		// Clicked straight at the block with lava behind: held down, it stays; let go and clicked again, it breaks.
		BlockPos target = new BlockPos(31, 101, 30);
		context.getInput().holdKeyFor(options -> options.keyAttack, 15);
		context.waitTicks(2);
		check(server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(target).is(net.minecraft.world.level.block.Blocks.NETHERRACK)),
				"Holding attack on a block with lava behind shouldn't break it");
		context.getInput().holdKeyFor(options -> options.keyAttack, 3);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> !minecraftServer.overworld().getBlockState(target).is(net.minecraft.world.level.block.Blocks.NETHERRACK)),
				"Clicking again should break it");

		// Without lava it breaks on the first click, and stopping waits out the time to click again.
		server.runCommand("fill 31 99 26 34 103 34 minecraft:netherrack");
		context.waitTicks(5);
		check(context.computeOnClient(client -> !LavaGuard.blocks(client, new BlockPos(33, 100, 30), west)), "A block without lava shouldn't be stopped");
		server.runCommand("setblock 32 101 30 minecraft:lava");
		context.waitTicks(5);
		check(context.computeOnClient(client -> LavaGuard.blocks(client, target, west)), "The first click should be stopped");
		context.waitTicks(LavaGuard.CONFIRM_TICKS + 5);
		check(context.computeOnClient(client -> LavaGuard.blocks(client, target, west)), "A click long after the first should be stopped again");
		context.waitTicks(1);
		check(context.computeOnClient(client -> !LavaGuard.blocks(client, target, west)), "A quick second click should go through");

		// Off, or in creative, nothing is stopped.
		context.runOnClient(client -> JuiceClient.CONFIG.lavaGuard = false);
		check(context.computeOnClient(client -> !LavaGuard.blocks(client, target, west)), "Off, nothing should be stopped");
		context.runOnClient(client -> JuiceClient.CONFIG.lavaGuard = true);
		server.runCommand("gamemode creative @a");
		context.waitTicks(5);
		check(context.computeOnClient(client -> !LavaGuard.blocks(client, new BlockPos(31, 100, 28), west)), "In creative, nothing should be stopped");

		server.runCommand("fill 29 97 26 34 103 34 minecraft:air");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		context.waitTicks(5);
	}

	private static void testLogoutSpots() {
		com.juiceclient.LogoutSpots spots = new com.juiceclient.LogoutSpots();
		java.util.UUID steve = java.util.UUID.randomUUID();
		java.util.UUID alex = java.util.UUID.randomUUID();
		java.util.UUID bob = java.util.UUID.randomUUID();
		java.util.UUID hidden = java.util.UUID.randomUUID();
		AABB steveBox = new AABB(0, 64, 0, 0.6, 65.8, 0.6);
		AABB alexBox = new AABB(10, 64, 10, 10.6, 65.8, 10.6);
		java.util.Set<java.util.UUID> listed = new java.util.HashSet<>(List.of(steve, alex, bob));
		java.util.Map<java.util.UUID, com.juiceclient.LogoutSpots.Sighting> all = new java.util.HashMap<>();
		all.put(steve, new com.juiceclient.LogoutSpots.Sighting("Steve", steveBox, true));
		all.put(alex, new com.juiceclient.LogoutSpots.Sighting("Alex", alexBox, true));
		all.put(hidden, new com.juiceclient.LogoutSpots.Sighting("Hidden", steveBox, false));
		spots.update(all, listed::contains, 0);

		// Walking out of range keeps a player on the list: no spot. Nor for one never on it.
		spots.update(java.util.Map.of(alex, all.get(alex)), listed::contains, 1000);
		check(spots.spots().isEmpty(), "Going out of range isn't logging out");

		// Leaving the game: off the list and out of sight.
		listed.remove(alex);
		spots.update(java.util.Map.of(), listed::contains, 2000);
		check(spots.spots().size() == 1 && spots.spots().getFirst().name().equals("Alex") && spots.spots().getFirst().box().equals(alexBox),
				"Alex logging out should leave a spot where Alex was: " + spots.spots());
		check(com.juiceclient.LogoutSpots.label(spots.spots().getFirst(), 2000 + 125_000).equals("Alex logged out 2m ago"), "The label should say who and when");

		// Out of sight first and off the list a little later still counts.
		spots.update(java.util.Map.of(bob, new com.juiceclient.LogoutSpots.Sighting("Bob", steveBox, true)), listed::contains, 3000);
		spots.update(java.util.Map.of(), listed::contains, 3000);
		spots.update(java.util.Map.of(), listed::contains, 3000);
		listed.remove(bob);
		spots.update(java.util.Map.of(), listed::contains, 3000);
		check(spots.spots().stream().anyMatch(spot -> spot.name().equals("Bob")), "Bob dropping off the list just after going out of sight should count");

		// Off the list long after going out of sight is just someone far off leaving.
		spots.update(java.util.Map.of(steve, all.get(steve)), listed::contains, 4000);

		for (int i = 0; i <= com.juiceclient.LogoutSpots.GRACE_TICKS + 1; i++) {
			spots.update(java.util.Map.of(), listed::contains, 4000);
		}

		listed.remove(steve);
		spots.update(java.util.Map.of(), listed::contains, 5000);
		check(spots.spots().stream().noneMatch(spot -> spot.name().equals("Steve")), "Leaving long after going out of range shouldn't leave a spot");

		// Coming back takes the spot away.
		listed.add(alex);
		spots.update(java.util.Map.of(), listed::contains, 6000);
		check(spots.spots().stream().noneMatch(spot -> spot.name().equals("Alex")), "Alex's spot should go once Alex is back");
	}

	private static void testEnemyInfo(ClientGameTestContext context, TestServerContext server) {
		check(com.juiceclient.EnemyInfo.hearts(15).equals("7.5\u2764") && com.juiceclient.EnemyInfo.hearts(20).equals("10\u2764"), "Health should read in hearts");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("summon minecraft:zombie 13.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:10f,"
				+ "equipment:{mainhand:{id:\"minecraft:diamond_sword\",count:1},head:{id:\"minecraft:iron_helmet\",count:1,components:{\"minecraft:damage\":100}}}}");
		server.runCommand("summon minecraft:zombie 40.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		server.runCommand("summon minecraft:cow 12.5 100 10.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(10);
		check(context.computeOnClient(client -> {
			var shown = JuiceClient.RENDERER.enemyInfo();
			return shown.size() == 1 && shown.getFirst().health() == 10F && shown.getFirst().items().size() == 2
					&& shown.getFirst().items().get(0).is(Items.DIAMOND_SWORD) && shown.getFirst().items().get(1).is(Items.IRON_HELMET);
		}), "The near zombie should show its health, sword and helmet; not the far one or the cow");
		context.takeScreenshot("juiceclient_enemy_info");

		context.runOnClient(client -> JuiceClient.CONFIG.enemyInfoMobs = false);
		context.waitTicks(3);
		check(context.computeOnClient(client -> JuiceClient.RENDERER.enemyInfo().isEmpty()), "With mobs off, no zombie should show");
		context.runOnClient(client -> JuiceClient.CONFIG.enemyInfoMobs = true);
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("gamemode spectator @a");
		context.waitTicks(5);
	}

	private static void testAutoSwim(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoSwim), "Auto swim should start on");
		// A deep pool in a glass box, the player jumping in from above.
		server.runCommand("fill 59 79 59 71 90 71 minecraft:glass");
		server.runCommand("fill 60 80 60 70 90 70 minecraft:water");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		server.runCommand("tp @a 65.5 92 61.5 0 30");
		context.waitFor(client -> client.player.isUnderWater(), TIMEOUT_TICKS);

		// Moving forward underwater without sprint: swimming.
		context.runOnClient(client -> client.options.keyUp.setDown(true));
		context.waitFor(client -> client.player.isSwimming(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> !client.options.keySprint.isDown() && client.player.isSprinting()), "Swimming should come without the sprint key");
		context.takeScreenshot("juiceclient_auto_swim");

		// Stopped, it ends as the game ends any swim, and doesn't start again while not moving.
		context.runOnClient(client -> client.options.keyUp.setDown(false));
		context.waitFor(client -> !client.player.isSprinting(), TIMEOUT_TICKS);
		context.waitTicks(10);
		check(context.computeOnClient(client -> !client.player.isSprinting()), "Not moving, swimming shouldn't start again");

		// Off, moving forward underwater is plain moving.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoSwim = false;
			client.options.keyUp.setDown(true);
		});
		context.waitTicks(20);
		boolean swamWhenOff = context.computeOnClient(client -> client.player.isSprinting());
		context.runOnClient(client -> {
			client.options.keyUp.setDown(false);
			JuiceClient.CONFIG.autoSwim = true;
		});
		check(!swamWhenOff, "Turned off, moving underwater shouldn't swim");

		server.runCommand("fill 59 79 59 71 90 71 minecraft:air");
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testAutoClicker(ClientGameTestContext context, TestServerContext server) {
		// Waits are spread from one tick to the longest, never over it.
		java.util.Random random = new java.util.Random(1);
		java.util.Set<Integer> waits = new java.util.HashSet<>();

		for (int i = 0; i < 1000; i++) {
			waits.add(com.juiceclient.AutoClicker.nextWait(random, 20));
		}

		check(waits.size() == 20 && java.util.Collections.min(waits) == 1 && java.util.Collections.max(waits) == 20, "Waits should range from 1 tick to the longest: " + waits);
		check(com.juiceclient.AutoClicker.intervalLabel(15).getString().equals("0.75s") && com.juiceclient.AutoClicker.intervalLabel(20).getString().equals("1s")
				&& com.juiceclient.AutoClicker.intervalLabel(200).getString().equals("10s") && com.juiceclient.AutoClicker.intervalLabel(2400).getString().equals("2m"), "Times should read in seconds and minutes");
		check(com.juiceclient.AutoClicker.interval(com.juiceclient.AutoClicker.step(300)) == 300, "A time should keep its step");
		check(!com.juiceclient.AutoClicker.isRunning() && !JuiceClient.CONFIG.autoClickerRight && JuiceClient.CONFIG.autoClickerInterval == 20, "Auto clicker should start off, on left, within a second");

		// Left: hits the pig in front, again and again.
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 30");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("summon minecraft:pig 10.5 100 8.5 {NoAI:1b,NoGravity:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"clicked\"],attributes:[{id:\"minecraft:max_health\",base:1000},{id:\"minecraft:knockback_resistance\",base:1}],Health:1000f}");
		context.waitTicks(10);
		int before = com.juiceclient.AutoClicker.clicks();
		context.runOnClient(client -> com.juiceclient.AutoClicker.key.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_J)));
		context.runOnClient(client -> KeyMapping.resetMapping());
		context.getInput().pressKey(GLFW.GLFW_KEY_J);
		context.waitTicks(2);
		check(context.computeOnClient(client -> com.juiceclient.AutoClicker.isRunning()), "Its key should start it");
		context.waitTicks(200);
		int clicks = com.juiceclient.AutoClicker.clicks() - before;
		// 200 ticks at about 10.5 a wait: 19 or so.
		check(clicks >= 10 && clicks <= 35, "200 ticks within a second each should be about 19 clicks, not " + clicks);
		check(server.computeOnServer(minecraftServer -> minecraftServer.overworld().getEntities(net.minecraft.world.entity.EntityTypes.PIG, pig -> pig.entityTags().contains("clicked"))
				.getFirst().getHealth()) < 1000F, "The left clicks should hit the pig");

		// Not while a screen is open.
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(2);
		int open = com.juiceclient.AutoClicker.clicks();
		context.waitTicks(40);
		check(com.juiceclient.AutoClicker.clicks() == open, "Nothing should be clicked while a screen is open");
		context.setScreen(() -> null);
		server.runCommand("kill @e[type=minecraft:pig]");

		// Right: uses what's in hand, here throwing snowballs.
		server.runCommand("item replace entity @a hotbar.0 with minecraft:snowball 16");
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			JuiceClient.CONFIG.autoClickerRight = true;
			JuiceClient.CONFIG.autoClickerInterval = 4;
		});
		context.waitFor(client -> client.player.getInventory().countItem(Items.SNOWBALL) <= 10, TIMEOUT_TICKS);

		// The key stops it.
		context.getInput().pressKey(GLFW.GLFW_KEY_J);
		context.waitTicks(3);
		int stopped = com.juiceclient.AutoClicker.clicks();
		context.waitTicks(30);
		check(!com.juiceclient.AutoClicker.isRunning() && com.juiceclient.AutoClicker.clicks() == stopped, "Its key should stop it");

		// So does either mouse button, clicked by hand; the middle one doesn't, nor a click in a screen.
		for (int button : new int[] {GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOUSE_BUTTON_RIGHT}) {
			context.runOnClient(client -> com.juiceclient.AutoClicker.setRunning(true));
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
			context.waitTicks(20);
			check(com.juiceclient.AutoClicker.isRunning(), "Its own clicks and the middle button shouldn't stop it");
			context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(false));
			context.getInput().setCursorPos(5, 5);
			context.getInput().pressMouse(button);
			context.waitTicks(2);
			check(com.juiceclient.AutoClicker.isRunning(), "A click in a screen shouldn't stop it");
			context.setScreen(() -> null);
			context.getInput().pressMouse(button);
			context.waitTicks(2);
			check(!com.juiceclient.AutoClicker.isRunning(), "Clicking by hand should stop it");
		}

		context.setScreen(() -> new JuiceClientConfigScreen(null));
		context.waitTicks(2);
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).applyFilter("click"));
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_auto_clicker");
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			com.juiceclient.AutoClicker.key.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			JuiceClient.CONFIG.autoClickerRight = false;
			JuiceClient.CONFIG.autoClickerInterval = 20;
		});
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		context.waitTicks(5);
	}

	private static void testElytraSwap(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> java.util.Arrays.stream(client.options.keyMappings)
				.anyMatch(key -> key.getName().equals("key.juiceclient.elytraSwap") && KeyMappingHelper.getBoundKeyOf(key).getValue() == GLFW.GLFW_KEY_B)),
				"Elytra Swap should be on B");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:elytra");
		server.runCommand("item replace entity @a inventory.1 with minecraft:diamond_chestplate");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);

		// From the hotbar, put on by using it; the sword stays in hand.
		context.runOnClient(com.juiceclient.ElytraSwap::press);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) && player.getInventory().getItem(3).isEmpty() && player.getInventory().getSelectedSlot() == 0;
		}), "The elytra should go on from the hotbar, with the sword still in hand");

		// Auto Armor leaves the elytra on.
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)), "Auto Armor shouldn't swap the elytra for the chestplate");

		// From the inventory, through clicks: the elytra goes where the chestplate was.
		context.runOnClient(com.juiceclient.ElytraSwap::press);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE) && player.getInventory().getItem(10).is(Items.ELYTRA)
					&& player.containerMenu.getCarried().isEmpty();
		}), "The chestplate should go on, with the elytra where it was");
		context.runOnClient(com.juiceclient.ElytraSwap::press);
		context.waitTicks(10);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) && player.getInventory().getItem(10).is(Items.DIAMOND_CHESTPLATE);
		}), "And back to the elytra");

		// With no chestplate to put on, nothing changes.
		server.runCommand("item replace entity @a inventory.1 with minecraft:air");
		context.waitTicks(5);
		context.runOnClient(com.juiceclient.ElytraSwap::press);
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)), "With no chestplate, the elytra should stay on");

		server.runCommand("clear @a");
		server.runCommand("item replace entity @a armor.chest with minecraft:air");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("gamemode spectator @a");
		context.waitTicks(5);
	}

	private static void testTrapEsp(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.trapEsp), "Trap ESP should start on");
		int ox = 300;
		int oz = 200;
		// There first, so that the area is loaded to build in.
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a " + (ox + 18.5) + " 82 " + (oz + 10.5) + " 0 0");
		context.waitTicks(60);
		// A flat stone floor, its top at 80, with nothing above it, so that only the holes dug here can be traps.
		for (int y = 64; y <= 80; y += 9) {
			server.runCommand("fill " + (ox - 10) + " " + y + " " + (oz - 15) + " " + (ox + 45) + " " + Math.min(y + 8, 80) + " " + (oz + 40) + " minecraft:stone");
		}

		for (int y = 81; y <= 160; y += 10) {
			server.runCommand("fill " + (ox - 10) + " " + y + " " + (oz - 15) + " " + (ox + 45) + " " + (y + 9) + " " + (oz + 40) + " minecraft:air");
		}

		// Traps: 1x1 fifteen deep; 2x3 twelve deep; 1x1 under leaves; 1x1 with lava at the bottom.
		server.runCommand("fill " + (ox + 5) + " 66 " + (oz + 5) + " " + (ox + 5) + " 80 " + (oz + 5) + " minecraft:air");
		server.runCommand("fill " + (ox + 10) + " 69 " + (oz + 5) + " " + (ox + 11) + " 80 " + (oz + 7) + " minecraft:air");
		server.runCommand("fill " + (ox + 32) + " 66 " + (oz + 5) + " " + (ox + 32) + " 79 " + (oz + 5) + " minecraft:air");
		server.runCommand("setblock " + (ox + 32) + " 80 " + (oz + 5) + " minecraft:oak_leaves[persistent=true]");
		server.runCommand("fill " + (ox + 12) + " 67 " + (oz + 15) + " " + (ox + 12) + " 80 " + (oz + 15) + " minecraft:air");
		server.runCommand("setblock " + (ox + 12) + " 66 " + (oz + 15) + " minecraft:lava");
		// Traps too: a 2x1 shaft with one side covered over, leaving a 1x1 entrance; a 1x1 that opens out into a cave below.
		server.runCommand("fill " + ox + " 66 " + (oz + 12) + " " + (ox + 1) + " 80 " + (oz + 12) + " minecraft:air");
		server.runCommand("setblock " + (ox + 1) + " 80 " + (oz + 12) + " minecraft:stone");
		server.runCommand("fill " + (ox + 4) + " 66 " + (oz + 22) + " " + (ox + 8) + " 78 " + (oz + 26) + " minecraft:air");
		server.runCommand("fill " + (ox + 6) + " 79 " + (oz + 24) + " " + (ox + 6) + " 80 " + (oz + 24) + " minecraft:air");
		// And a 1x3 with water at the bottom of only its middle: falling into either end still hurts.
		server.runCommand("fill " + (ox + 36) + " 67 " + (oz + 12) + " " + (ox + 36) + " 80 " + (oz + 14) + " minecraft:air");
		server.runCommand("setblock " + (ox + 36) + " 66 " + (oz + 13) + " minecraft:water");
		// Not traps: 3x3 six deep; a trench four long; water at the bottom; ladders down; a tall log beside flat ground.
		server.runCommand("fill " + (ox + 15) + " 75 " + (oz + 5) + " " + (ox + 17) + " 80 " + (oz + 7) + " minecraft:air");
		server.runCommand("fill " + (ox + 20) + " 66 " + (oz + 5) + " " + (ox + 23) + " 80 " + (oz + 5) + " minecraft:air");
		server.runCommand("fill " + (ox + 26) + " 67 " + (oz + 5) + " " + (ox + 26) + " 80 " + (oz + 5) + " minecraft:air");
		server.runCommand("setblock " + (ox + 26) + " 66 " + (oz + 5) + " minecraft:water");
		server.runCommand("fill " + (ox + 29) + " 66 " + (oz + 5) + " " + (ox + 29) + " 80 " + (oz + 5) + " minecraft:ladder[facing=north]");
		server.runCommand("fill " + (ox + 5) + " 81 " + (oz + 15) + " " + (ox + 5) + " 95 " + (oz + 15) + " minecraft:oak_log");
		// Not a trap either: a hole in a bridge across a wide pit, with nothing round its drop, like the edge of a cliff.
		server.runCommand("fill " + (ox + 25) + " 66 " + (oz + 20) + " " + (ox + 34) + " 80 " + (oz + 29) + " minecraft:air");
		server.runCommand("fill " + (ox + 25) + " 80 " + (oz + 24) + " " + (ox + 34) + " 80 " + (oz + 24) + " minecraft:netherrack");
		server.runCommand("setblock " + (ox + 29) + " 80 " + (oz + 24) + " minecraft:air");
		// A tree between the camera and the holes, for the screenshot.
		server.runCommand("fill " + (ox + 18) + " 81 " + (oz + 21) + " " + (ox + 18) + " 90 " + (oz + 21) + " minecraft:oak_log");
		server.runCommand("fill " + (ox + 14) + " 86 " + (oz + 19) + " " + (ox + 22) + " 92 " + (oz + 23) + " minecraft:oak_leaves[persistent=true] keep");
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a " + (ox + 18.5) + " 82 " + (oz + 10.5) + " 0 0");
		context.waitTicks(60);

		List<String> expected = List.of(
				(ox + 5) + "," + (oz + 5) + "-" + (ox + 5) + "," + (oz + 5) + " 15",
				(ox + 10) + "," + (oz + 5) + "-" + (ox + 11) + "," + (oz + 7) + " 12",
				(ox + 12) + "," + (oz + 15) + "-" + (ox + 12) + "," + (oz + 15) + " 14",
				(ox + 32) + "," + (oz + 5) + "-" + (ox + 32) + "," + (oz + 5) + " 15",
				ox + "," + (oz + 12) + "-" + ox + "," + (oz + 12) + " 15",
				(ox + 6) + "," + (oz + 24) + "-" + (ox + 6) + "," + (oz + 24) + " 15",
				(ox + 36) + "," + (oz + 12) + "-" + (ox + 36) + "," + (oz + 14) + " 14");
		java.util.function.IntFunction<List<String>> findAt = depth -> context.computeOnClient(client -> com.juiceclient.TrapEsp.find(client.level, ox + 18, 81, oz + 10, 20, depth).stream()
				.map(trap -> trap.minX() + "," + trap.minZ() + "-" + trap.maxX() + "," + trap.maxZ() + " " + trap.depth())
				.sorted().toList());
		List<String> found = findAt.apply(10);
		check(found.equals(expected.stream().sorted().toList()), "Trap ESP should find just the traps, but found " + found);

		// A deeper minimum leaves out the twelve deep one.
		int deeper = findAt.apply(13).size();
		check(deeper == 6, "At 13 deep, six traps should be left, not " + deeper);

		// Under a roof, as in the Nether, the heights the game keeps are the roof's; the floor at the player's level is used.
		server.runCommand("fill " + (ox - 10) + " 100 " + (oz - 15) + " " + (ox + 45) + " 100 " + (oz + 40) + " minecraft:netherrack");
		context.waitTicks(10);
		List<String> roofed = findAt.apply(10);
		// The hole under leaves can be walked over, so it's only marked from the open sky.
		List<String> underRoof = expected.stream().filter(trap -> !trap.startsWith((ox + 32) + ",")).sorted().toList();
		check(roofed.equals(underRoof), "Under a roof, Trap ESP should find just the traps you can walk into, but found " + roofed);
		long nanos = context.computeOnClient(client -> {
			long start = System.nanoTime();

			for (int i = 0; i < 10; i++) {
				com.juiceclient.TrapEsp.find(client.level, ox + 18, 81, oz + 10, 64, 10);
			}

			return (System.nanoTime() - start) / 10;
		});
		System.out.println("Trap ESP scan at range 64 under a roof took " + nanos / 1000 + " us");
		server.runCommand("fill " + (ox - 10) + " 100 " + (oz - 15) + " " + (ox + 45) + " 100 " + (oz + 40) + " minecraft:air");
		context.waitTicks(10);

		// Filling the 1x1 in takes it away, and the renderer shows the rest.
		server.runCommand("fill " + (ox + 5) + " 66 " + (oz + 5) + " " + (ox + 5) + " 80 " + (oz + 5) + " minecraft:stone");
		context.waitTicks(5);
		context.runOnClient(client -> JuiceClient.TRAP_ESP.rescan());
		// Read a few rows a tick, a scan takes about half a second.
		context.waitTicks(15);
		int shown = context.computeOnClient(client -> JuiceClient.TRAP_ESP.traps().size());
		check(shown == 6, "With the 1x1 filled in, six traps should be shown, not " + shown);

		// From behind the tree: the holes should show through it.
		server.runCommand("tp @a " + (ox + 18.5) + " 87 " + (oz + 30.5) + " 180 25");
		context.waitTicks(20);
		int drawn = context.computeOnClient(client -> JuiceClient.RENDERER.traps().size());
		check(drawn == 6, "The renderer should draw the six traps from further off, not " + drawn);
		context.takeScreenshot("juiceclient_trap_esp");

		// Put back: no lava, leaves, logs or ladders left for later tests to come across.
		for (int y = 64; y <= 80; y += 9) {
			server.runCommand("fill " + (ox - 10) + " " + y + " " + (oz - 15) + " " + (ox + 45) + " " + Math.min(y + 8, 80) + " " + (oz + 40) + " minecraft:stone");
		}

		server.runCommand("fill " + (ox - 10) + " 81 " + (oz - 15) + " " + (ox + 45) + " 95 " + (oz + 40) + " minecraft:air");
		context.waitTicks(5);
	}

	private static void testAreaSave(ClientGameTestContext context, TestServerContext server) {
		int ox = 600;
		int oz = 600;
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a " + (ox + 0.5) + " 101 " + (oz + 0.5) + " 0 30");
		context.waitTicks(60);
		// A platform with a chest, a double chest, a sign, an item frame with a diamond in it, and a zombie.
		server.runCommand("fill " + (ox - 5) + " 100 " + (oz - 5) + " " + (ox + 5) + " 100 " + (oz + 5) + " minecraft:stone");
		server.runCommand("fill " + (ox - 5) + " 101 " + (oz - 5) + " " + (ox + 5) + " 106 " + (oz + 5) + " minecraft:air");
		server.runCommand("setblock " + ox + " 101 " + (oz + 2) + " minecraft:chest[facing=north]");
		server.runCommand("setblock " + (ox + 2) + " 101 " + (oz + 2) + " minecraft:chest[facing=north,type=left]");
		server.runCommand("setblock " + (ox + 3) + " 101 " + (oz + 2) + " minecraft:chest[facing=north,type=right]");
		server.runCommand("item replace block " + ox + " 101 " + (oz + 2) + " container.4 with minecraft:diamond 7");
		server.runCommand("item replace block " + (ox + 2) + " 101 " + (oz + 2) + " container.0 with minecraft:emerald 3");
		server.runCommand("item replace block " + (ox + 3) + " 101 " + (oz + 2) + " container.0 with minecraft:gold_ingot 5");
		server.runCommand("setblock " + (ox - 2) + " 101 " + (oz + 2) + " minecraft:oak_sign{front_text:{messages:[\"Juice\",\"\",\"\",\"\"]}}");
		server.runCommand("setblock " + (ox - 3) + " 102 " + (oz + 3) + " minecraft:stone");
		server.runCommand("summon minecraft:item_frame " + (ox - 3) + " 102 " + (oz + 2) + " {Facing:2,Item:{id:\"minecraft:diamond\",count:1}}");
		server.runCommand("summon minecraft:zombie " + (ox + 3) + " 101 " + (oz - 3) + " {NoAI:1b}");
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a " + (ox + 0.5) + " 101 " + (oz + 0.5) + " 0 30");
		context.waitTicks(20);

		// Opening each chest by clicking it remembers what's in it; the double chest's halves each get theirs.
		for (int[] chest : new int[][] {{ox, oz + 2}, {ox + 2, oz + 2}}) {
			context.runOnClient(client -> client.gameMode.useItemOn(client.player, net.minecraft.world.InteractionHand.MAIN_HAND,
					new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(chest[0] + 0.5, 101.5, chest[1]), net.minecraft.core.Direction.NORTH,
							new BlockPos(chest[0], 101, chest[1]), false)));
			context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, TIMEOUT_TICKS);
			context.waitTicks(3);
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(2);
		}

		check(context.computeOnClient(client -> {
			var single = com.juiceclient.AreaSave.remembered(new BlockPos(ox, 101, oz + 2));
			var left = com.juiceclient.AreaSave.remembered(new BlockPos(ox + 2, 101, oz + 2));
			var right = com.juiceclient.AreaSave.remembered(new BlockPos(ox + 3, 101, oz + 2));
			return single != null && single.get(4).is(Items.DIAMOND) && left != null && left.getFirst().is(Items.EMERALD) && right != null && right.getFirst().is(Items.GOLD_INGOT);
		}), "Opening the chests should remember what's in them, each half of the double chest its own");

		// Saved: blocks, the sign's text, the item frame and the chests' contents, but not the zombie.
		// In pieces of 8, so that the area is split in four, read over ticks and written away from the game.
		context.runOnClient(client -> {
			com.juiceclient.AreaSave.pieceSize = 8;
			com.juiceclient.AreaSave.start(client, 6, 1, 6, false);
		});
		context.waitFor(client -> !com.juiceclient.AreaSave.isSaving(), TIMEOUT_TICKS);
		com.juiceclient.AreaSave.Saved saved = context.computeOnClient(client -> com.juiceclient.AreaSave.lastSaved());
		check(saved != null && saved.blocks() == 13 * 13 * 8 && saved.pieces() == 4 && saved.entities() == 1 && saved.containers() == 3,
				"The area should have 13x13x8 blocks in four pieces, the item frame and three chests' contents: " + saved);
		StringBuilder allPieces = new StringBuilder();

		try (var files = java.nio.file.Files.list(saved.folder())) {
			for (java.nio.file.Path file : files.toList()) {
				allPieces.append(net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()));
			}
		} catch (java.io.IOException e) {
			throw new RuntimeException(e);
		}

		String text = allPieces.toString();
		check(text.contains("minecraft:item_frame") && !text.contains("minecraft:zombie") && text.contains("Juice") && text.contains("minecraft:gold_ingot"),
				"The file should have the item frame, the sign's text and the chests' contents, but no zombie");

		// Cleared, then placed back round the player, where they stood.
		server.runCommand("fill " + (ox - 5) + " 101 " + (oz - 5) + " " + (ox + 5) + " 106 " + (oz + 5) + " minecraft:air");
		server.runCommand("kill @e[type=minecraft:item_frame]");
		server.runCommand("kill @e[type=minecraft:zombie]");
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.gui.screen() == null), "No screen should be open");
		context.runOnClient(client -> client.gui.setScreen(new com.juiceclient.JuiceClientConfigScreen(null)));
		context.waitTicks(2);
		context.runOnClient(client -> client.gui.setScreen(new com.juiceclient.AreaListScreen(client.gui.screen())));
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_saved_areas");
		context.runOnClient(client -> client.gui.setScreen(null));
		net.minecraft.network.chat.Component result = context.computeOnClient(client -> com.juiceclient.AreaSave.load(client, saved.folder()));
		context.waitTicks(10);
		String placed = server.computeOnServer(minecraftServer -> {
			var level = minecraftServer.overworld();
			var chest = (net.minecraft.world.Container) level.getBlockEntity(new BlockPos(ox, 101, oz + 2));
			var right = (net.minecraft.world.Container) level.getBlockEntity(new BlockPos(ox + 3, 101, oz + 2));
			var sign = (net.minecraft.world.level.block.entity.SignBlockEntity) level.getBlockEntity(new BlockPos(ox - 2, 101, oz + 2));
			var frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(new BlockPos(ox - 5, 100, oz - 5)).inflate(12));
			var zombies = level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, new net.minecraft.world.phys.AABB(new BlockPos(ox - 5, 100, oz - 5)).inflate(12), net.minecraft.world.entity.Entity::isAlive);
			return (chest == null ? "no chest" : chest.getItem(4).toString()) + ", " + (right == null ? "no right" : right.getItem(0).toString()) + ", "
					+ (sign == null ? "no sign" : sign.getFrontText().getMessage(0, false).getString()) + ", frames " + frames.stream().map(frame -> frame.getItem().toString()).toList()
					+ ", zombies " + zombies.size();
		});
		check(placed.equals("7 minecraft:diamond, 5 minecraft:gold_ingot, Juice, frames [1 minecraft:diamond], zombies 0"),
				"Loading should put back the chests with their contents, the sign and the item frame, and no zombie: " + result.getString() + ": " + placed);

		// The whole height of the world, when chosen.
		context.runOnClient(client -> com.juiceclient.AreaSave.start(client, 2, 0, 0, true));
		context.waitFor(client -> !com.juiceclient.AreaSave.isSaving(), TIMEOUT_TICKS);
		com.juiceclient.AreaSave.Saved tall = context.computeOnClient(client -> com.juiceclient.AreaSave.lastSaved());
		int height = context.computeOnClient(client -> client.level.getHeight());
		check(tall != null && tall.blocks() == 5 * 5 * height && tall.pieces() == (height + 7) / 8, "Full height should save the whole " + height + " blocks: " + tall);
		context.runOnClient(client -> com.juiceclient.AreaSave.pieceSize = com.juiceclient.AreaSave.PIECE);

		// Put back.
		server.runCommand("fill " + (ox - 5) + " 100 " + (oz - 5) + " " + (ox + 5) + " 106 " + (oz + 5) + " minecraft:air");
		server.runCommand("kill @e[type=minecraft:item_frame]");
		server.runCommand("gamemode spectator @a");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testChatKeys(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.chatKeys && JuiceClient.CONFIG.chatKeysCtrl && JuiceClient.CONFIG.chatKeyText[0].equals("/sell")
				&& com.juiceclient.ChatKeys.keys[0].isUnbound()), "Chat keys should start on, needing Ctrl, with /sell on the first and no key bound");
		// S, which walking backwards has too: the game passes it only to one of them.
		InputConstants.Key s = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_S);
		InputConstants.Key ctrl = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_CONTROL);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.chatKeyText[0] = "/me pressed a chat key";
			com.juiceclient.ChatKeys.keys[0].setKey(s);
			net.minecraft.client.KeyMapping.resetMapping();
		});
		java.util.List<String> commands = new java.util.concurrent.CopyOnWriteArrayList<>();
		net.fabricmc.fabric.api.message.v1.ServerMessageEvents.COMMAND_MESSAGE.register((message, source, params) -> commands.add(message.signedContent()));
		context.waitTicks(30);

		// The key alone does nothing.
		context.getInput().holdKeyFor(s, 2);
		context.waitTicks(10);
		check(commands.isEmpty(), "The key without Ctrl shouldn't send the command: " + commands);

		// With Ctrl held, the command is sent.
		context.getInput().holdKey(ctrl);
		context.getInput().holdKeyFor(s, 2);
		context.getInput().releaseKey(ctrl);
		context.waitTicks(10);
		check(commands.equals(List.of("pressed a chat key")), "Ctrl and the key should send /me pressed a chat key: " + commands);

		// Sharing H with Full Bright: Ctrl and H is the chat key's, H alone still Full Bright's.
		InputConstants.Key h = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_H);
		net.minecraft.client.KeyMapping fullBrightKey = context.computeOnClient(client -> java.util.Arrays.stream(client.options.keyMappings)
				.filter(mapping -> mapping.getName().equals("key.juiceclient.fullBright")).findFirst().orElseThrow());
		InputConstants.Key fullBrightDefault = context.computeOnClient(client -> KeyMappingHelper.getBoundKeyOf(fullBrightKey));
		context.runOnClient(client -> {
			fullBrightKey.setKey(h);
			com.juiceclient.ChatKeys.keys[0].setKey(h);
			net.minecraft.client.KeyMapping.resetMapping();
		});
		boolean brightBefore = context.computeOnClient(client -> JuiceClient.CONFIG.fullBright);
		context.waitTicks(25);
		context.getInput().holdKey(ctrl);
		context.getInput().holdKeyFor(h, 2);
		context.getInput().releaseKey(ctrl);
		context.waitTicks(10);
		check(commands.size() == 2 && context.computeOnClient(client -> JuiceClient.CONFIG.fullBright) == brightBefore,
				"Ctrl and H should send the command and leave Full Bright alone: " + commands);
		context.getInput().holdKeyFor(h, 2);
		context.waitTicks(10);
		check(commands.size() == 2 && context.computeOnClient(client -> JuiceClient.CONFIG.fullBright) != brightBefore,
				"H alone should toggle Full Bright and send nothing: " + commands);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.fullBright = brightBefore;
			fullBrightKey.setKey(fullBrightDefault);
			com.juiceclient.ChatKeys.keys[0].setKey(s);
			net.minecraft.client.KeyMapping.resetMapping();
		});

		// Put in the chat box instead, to finish first.
		context.runOnClient(client -> JuiceClient.CONFIG.chatKeySend[0] = false);
		context.getInput().holdKey(ctrl);
		context.getInput().holdKeyFor(s, 2);
		context.getInput().releaseKey(ctrl);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen), "Type in Chat should open the chat box");
		context.takeScreenshot("juiceclient_chat_key");
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			JuiceClient.CONFIG.chatKeySend[0] = true;
			JuiceClient.CONFIG.chatKeyText[0] = "/sell";
			com.juiceclient.ChatKeys.keys[0].setKey(InputConstants.UNKNOWN);
			net.minecraft.client.KeyMapping.resetMapping();
		});
		context.waitTicks(5);
	}

	private static void testZoom(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> KeyMappingHelper.getBoundKeyOf(com.juiceclient.Zoom.key).getValue() == GLFW.GLFW_KEY_Z), "Zoom should be on Z");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(20);
		float normal = context.computeOnClient(client -> client.gameRenderer.mainCamera().getFov());

		context.getInput().holdKey(com.juiceclient.Zoom.key);
		context.waitTicks(15);
		check(context.computeOnClient(client -> com.juiceclient.Zoom.isZooming() && com.juiceclient.Zoom.level() == 4
				&& Math.abs(client.gameRenderer.mainCamera().getFov() - normal / 4) < 0.5 && Math.abs(com.juiceclient.Zoom.sensitivity() - 0.25) < 0.01),
				"Holding the key should zoom 4x, with the mouse slower to match, from " + normal);

		// The wheel zooms in and out, and doesn't change the slot.
		context.getInput().scroll(1);
		context.waitTicks(15);
		check(context.computeOnClient(client -> Math.abs(com.juiceclient.Zoom.level() - 5) < 0.001 && client.player.getInventory().getSelectedSlot() == 0
				&& Math.abs(client.gameRenderer.mainCamera().getFov() - normal / 5) < 0.5), "Scrolling up should zoom in further, not change the slot");
		context.getInput().scroll(-1);
		context.getInput().scroll(-1);
		context.waitTicks(2);
		check(context.computeOnClient(client -> Math.abs(com.juiceclient.Zoom.level() - 3.2) < 0.001 && client.player.getInventory().getSelectedSlot() == 0),
				"Scrolling down should zoom back out");

		context.getInput().releaseKey(com.juiceclient.Zoom.key);
		context.waitTicks(15);
		String after = context.computeOnClient(client -> com.juiceclient.Zoom.isZooming() + ", factor " + com.juiceclient.Zoom.fovFactor(1F)
				+ ", fov " + client.gameRenderer.mainCamera().getFov() + " of " + normal);
		check(context.computeOnClient(client -> !com.juiceclient.Zoom.isZooming() && com.juiceclient.Zoom.fovFactor(1F) == 1F
				&& Math.abs(client.gameRenderer.mainCamera().getFov() - normal) < 0.5), "Letting go should zoom back out: " + after);
		context.getInput().scroll(-1);
		context.waitTicks(2);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 1), "Not zooming, the wheel should change the slot");

		// Each press starts from the chosen zoom again.
		context.getInput().holdKey(com.juiceclient.Zoom.key);
		context.waitTicks(3);
		check(context.computeOnClient(client -> com.juiceclient.Zoom.level() == 4), "A new press should start at the chosen zoom");
		context.getInput().releaseKey(com.juiceclient.Zoom.key);
		context.waitTicks(15);
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("gamemode spectator @a");
		context.waitTicks(5);
	}

	private static void testSettingsKeys(ClientGameTestContext context) {
		check(context.computeOnClient(client -> com.juiceclient.JuiceClientConfigScreen.modKeys(client.options).size() >= 8
				&& com.juiceclient.JuiceClientConfigScreen.keyName(com.juiceclient.Zoom.key).equals("Zoom (hold)")), "The settings should list the mod's keys by name");
		context.setScreen(() -> new JuiceClientConfigScreen(null));
		context.waitTicks(3);
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).jumpTo("options.juiceclient.section.keys"));
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_settings_keys");

		// The next key pressed is bound.
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).startBinding(com.juiceclient.Zoom.key));
		context.getInput().pressKey(GLFW.GLFW_KEY_J);
		context.waitTicks(2);
		check(context.computeOnClient(client -> KeyMappingHelper.getBoundKeyOf(com.juiceclient.Zoom.key).getValue() == GLFW.GLFW_KEY_J
				&& ((JuiceClientConfigScreen) client.gui.screen()).bindingKey() == null), "Pressing J should bind Zoom to J");

		// Escape unbinds it, without closing the settings.
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).startBinding(com.juiceclient.Zoom.key));
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitTicks(2);
		check(context.computeOnClient(client -> com.juiceclient.Zoom.key.isUnbound() && client.gui.screen() instanceof JuiceClientConfigScreen),
				"Escape should unbind the key and leave the settings open");

		// A mouse button works too.
		context.runOnClient(client -> ((JuiceClientConfigScreen) client.gui.screen()).startBinding(com.juiceclient.Zoom.key));
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_4);
		context.waitTicks(2);
		check(context.computeOnClient(client -> KeyMappingHelper.getBoundKeyOf(com.juiceclient.Zoom.key).getType() == InputConstants.Type.MOUSE
				&& KeyMappingHelper.getBoundKeyOf(com.juiceclient.Zoom.key).getValue() == GLFW.GLFW_MOUSE_BUTTON_4), "A mouse button should bind too");

		// It's saved with the game's keys, and searching finds it.
		check(context.computeOnClient(client -> {
			try {
				return java.nio.file.Files.readString(client.gameDirectory.toPath().resolve("options.txt")).contains("key_key.juiceclient.zoom:key.mouse.4");
			} catch (java.io.IOException e) {
				return false;
			}
		}), "The new key should be saved to options.txt");
		check(context.computeOnClient(client -> {
			JuiceClientConfigScreen screen = (JuiceClientConfigScreen) client.gui.screen();
			screen.applyFilter("elytra");
			int rows = screen.shownRows();
			screen.applyFilter("");
			return rows >= 3;
		}), "Searching should find the key rows too");

		context.runOnClient(client -> {
			com.juiceclient.Zoom.key.setKey(com.juiceclient.Zoom.key.getDefaultKey());
			KeyMapping.resetMapping();
			client.options.save();
		});
		context.setScreen(() -> null);
	}

	private static void testSoundMute(ClientGameTestContext context, TestServerContext server) {
		net.minecraft.resources.Identifier bell = net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value().location();
		net.minecraft.resources.Identifier bigFall = net.minecraft.sounds.SoundEvents.PLAYER_BIG_FALL.location();
		check(context.computeOnClient(client -> {
			int before = com.juiceclient.SoundMute.mutedCount();
			client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 1F));
			return com.juiceclient.SoundMute.mutedCount() == before && com.juiceclient.SoundMute.lastHeard(bell) > 0;
		}), "An unmuted sound should play, and be remembered as heard");

		context.runOnClient(client -> JuiceClient.CONFIG.setSoundMuted(bell, true));
		check(context.computeOnClient(client -> {
			int before = com.juiceclient.SoundMute.mutedCount();
			client.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 1F));
			return com.juiceclient.SoundMute.mutedCount() == before + 1;
		}), "A muted sound shouldn't play");
		context.runOnClient(client -> JuiceClient.CONFIG.setSoundMuted(bell, false));

		// The thud of a big fall.
		context.runOnClient(client -> JuiceClient.CONFIG.setSoundMuted(bigFall, true));
		server.runCommand("setblock 8 99 8 minecraft:stone");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 10 4 true");
		boolean clutch = context.computeOnClient(client -> JuiceClient.CONFIG.autoClutch);
		boolean totemFalls = context.computeOnClient(client -> JuiceClient.CONFIG.autoTotemFalls);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoClutch = false;
			JuiceClient.CONFIG.autoTotemFalls = false;
		});
		int mutedBefore = context.computeOnClient(client -> com.juiceclient.SoundMute.mutedCount());
		server.runCommand("tp @a 8.5 112 8.5");
		context.waitFor(client -> client.player.onGround() && client.player.getY() < 101, TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> com.juiceclient.SoundMute.lastHeard(bigFall) > 0 && com.juiceclient.SoundMute.mutedCount() > mutedBefore),
				"The big fall sound should have been muted");

		context.setScreen(() -> new com.juiceclient.SoundMuteScreen(null));
		context.waitTicks(3);
		context.takeScreenshot("juiceclient_muted_sounds");
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setSoundMuted(bigFall, false);
			JuiceClient.CONFIG.autoClutch = clutch;
			JuiceClient.CONFIG.autoTotemFalls = totemFalls;
		});
		server.runCommand("effect clear @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("gamemode spectator @a");
		context.waitTicks(5);
	}

	private static void testChatFilter(ClientGameTestContext context) {
		context.runOnClient(client -> {
			JuiceClient.CONFIG.chatFilterWords = "[ad], buy now";
			JuiceClient.CONFIG.chatTimestamps = false;
		});
		check(context.computeOnClient(client -> {
			var chat = client.gui.hud.getChat();
			int hidden = com.juiceclient.ChatFilter.hidden();
			chat.addClientSystemMessage(Component.literal("Hello"));
			chat.addClientSystemMessage(Component.literal("[AD] Cheap stuff at spawn"));
			chat.addClientSystemMessage(Component.literal("BUY NOW!"));
			var messages = ((com.juiceclient.mixin.ChatComponentAccessor) chat).juiceclient$allMessages();
			return com.juiceclient.ChatFilter.hidden() == hidden + 2 && messages.getFirst().content().getString().equals("Hello");
		}), "Messages with a filtered word should be hidden, in any case");

		check(context.computeOnClient(client -> {
			var chat = client.gui.hud.getChat();
			var messages = ((com.juiceclient.mixin.ChatComponentAccessor) chat).juiceclient$allMessages();
			int before = messages.size();

			for (int i = 0; i < 3; i++) {
				chat.addClientSystemMessage(Component.literal("Spam"));
			}

			return messages.size() == before + 1 && messages.getFirst().content().getString().equals("Spam (x3)") && messages.get(1).content().getString().equals("Hello");
		}), "A message repeated should show once, with a count");

		check(context.computeOnClient(client -> {
			var chat = client.gui.hud.getChat();
			chat.addClientSystemMessage(Component.literal("Other"));
			chat.addClientSystemMessage(Component.literal("Spam"));
			var messages = ((com.juiceclient.mixin.ChatComponentAccessor) chat).juiceclient$allMessages();
			return messages.getFirst().content().getString().equals("Spam") && messages.get(2).content().getString().equals("Spam (x3)");
		}), "A repeat after something else starts a new count");

		check(context.computeOnClient(client -> {
			JuiceClient.CONFIG.chatTimestamps = true;
			client.gui.hud.getChat().addClientSystemMessage(Component.literal("Timed"));
			return com.juiceclient.ChatFilter.lastShown().getString().matches("\\[\\d\\d:\\d\\d\\] Timed");
		}), "Timestamps should go before the message");

		check(context.computeOnClient(client -> {
			JuiceClient.CONFIG.chatTimestamps = false;
			JuiceClient.CONFIG.chatFilter = false;
			client.gui.hud.getChat().addClientSystemMessage(Component.literal("[AD] Shown now"));
			var messages = ((com.juiceclient.mixin.ChatComponentAccessor) client.gui.hud.getChat()).juiceclient$allMessages();
			return messages.getFirst().content().getString().equals("[AD] Shown now");
		}), "With the filter off, nothing should be hidden");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.chatFilter = true;
			JuiceClient.CONFIG.chatFilterWords = "";
		});
	}

	private static void testFallGuard(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.fallGuard), "Fall Guard should start on");
		// A block to stand on high over a stone floor, with twelve blocks of air under it.
		server.runCommand("fill 36 85 36 44 101 44 minecraft:air");
		server.runCommand("fill 36 87 36 44 87 44 minecraft:stone");
		server.runCommand("setblock 40 100 40 minecraft:netherrack");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect give @a minecraft:resistance infinite 4 true");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:diamond_pickaxe[enchantments={efficiency:5}]");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		server.runCommand("tp @a 40.5 101 40.5 0 90");
		context.waitTicks(20);
		BlockPos under = new BlockPos(40, 100, 40);
		net.minecraft.core.Direction up = net.minecraft.core.Direction.UP;
		check(context.computeOnClient(client -> LavaGuard.fallBelow(client.level, client.player, under)), "Twelve blocks of air under the block stood on should be a fall");
		check(context.computeOnClient(client -> !LavaGuard.fallBelow(client.level, client.player, new BlockPos(41, 100, 40))), "A block not stood on isn't a fall");

		// The floor a few blocks ahead, facing south, is watched too; behind, to the side, too far or lower down isn't.
		server.runCommand("fill 39 100 37 43 100 45 minecraft:netherrack");
		server.runCommand("setblock 41 99 42 minecraft:netherrack");
		context.waitTicks(5);
		check(context.computeOnClient(client -> LavaGuard.fallAhead(client.level, client.player, new BlockPos(40, 100, 42))), "The floor two blocks ahead should be watched");
		check(context.computeOnClient(client -> LavaGuard.fallAhead(client.level, client.player, new BlockPos(41, 100, 43))), "The floor ahead and a little to the side should be watched");
		check(context.computeOnClient(client -> !LavaGuard.fallAhead(client.level, client.player, new BlockPos(40, 100, 38))), "The floor behind shouldn't be watched");
		check(context.computeOnClient(client -> !LavaGuard.fallAhead(client.level, client.player, new BlockPos(42, 100, 40))), "The floor to the side shouldn't be watched");
		check(context.computeOnClient(client -> !LavaGuard.fallAhead(client.level, client.player, new BlockPos(40, 100, 45))), "The floor far ahead shouldn't be watched");
		check(context.computeOnClient(client -> !LavaGuard.fallAhead(client.level, client.player, new BlockPos(41, 99, 42))), "A block under the floor isn't the floor");
		check(context.computeOnClient(client -> !LavaGuard.fallAhead(client.level, client.player, under)), "The block stood on is left to the check below");
		check(context.computeOnClient(client -> LavaGuard.blocks(client, new BlockPos(40, 100, 42), up)), "Breaking the floor ahead over a drop should be stopped");
		context.waitTicks(LavaGuard.CONFIRM_TICKS + 5);
		server.runCommand("fill 39 99 37 43 100 45 minecraft:air");
		server.runCommand("setblock 40 100 40 minecraft:netherrack");
		server.runCommand("tp @a 40.5 101 40.5 0 90");
		context.waitTicks(10);

		// Held down, it stays; let go and clicked again, it breaks.
		context.getInput().holdKeyFor(options -> options.keyAttack, 15);
		context.waitTicks(2);
		check(server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(under).is(net.minecraft.world.level.block.Blocks.NETHERRACK)),
				"Holding attack on the block over a drop shouldn't break it");
		context.getInput().holdKeyFor(options -> options.keyAttack, 3);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> !minecraftServer.overworld().getBlockState(under).is(net.minecraft.world.level.block.Blocks.NETHERRACK)),
				"Clicking again should break it");
		context.waitTicks(40);

		// A shorter drop, water in it, or standing over the edge of another block isn't stopped.
		server.runCommand("setblock 40 100 40 minecraft:netherrack");
		server.runCommand("setblock 40 92 40 minecraft:stone");
		server.runCommand("tp @a 40.5 101 40.5 0 90");
		context.waitTicks(10);
		check(context.computeOnClient(client -> !LavaGuard.fallBelow(client.level, client.player, under)), "Seven blocks down isn't a long fall");
		server.runCommand("setblock 40 92 40 minecraft:water");
		context.waitTicks(5);
		check(context.computeOnClient(client -> !LavaGuard.fallBelow(client.level, client.player, under)), "Water in the drop breaks the fall");
		server.runCommand("setblock 40 92 40 minecraft:air");
		server.runCommand("setblock 41 100 40 minecraft:stone");
		server.runCommand("tp @a 40.9 101 40.5 0 90");
		context.waitTicks(10);
		check(context.computeOnClient(client -> !LavaGuard.fallBelow(client.level, client.player, under)), "Standing over the edge of another block isn't a fall");
		server.runCommand("setblock 41 100 40 minecraft:air");
		server.runCommand("tp @a 40.5 101 40.5 0 90");
		context.waitTicks(10);
		check(context.computeOnClient(client -> LavaGuard.blocks(client, under, up)), "The first click should be stopped");

		// With Lava Guard off, Fall Guard still works; off itself, nothing is stopped.
		context.runOnClient(client -> JuiceClient.CONFIG.lavaGuard = false);
		context.waitTicks(LavaGuard.CONFIRM_TICKS + 5);
		check(context.computeOnClient(client -> LavaGuard.blocks(client, under, up)), "Fall Guard should work with Lava Guard off");
		context.runOnClient(client -> JuiceClient.CONFIG.lavaGuard = true);
		context.runOnClient(client -> JuiceClient.CONFIG.fallGuard = false);
		context.waitTicks(LavaGuard.CONFIRM_TICKS + 5);
		check(context.computeOnClient(client -> !LavaGuard.blocks(client, under, up)), "Off, nothing should be stopped");
		context.runOnClient(client -> JuiceClient.CONFIG.fallGuard = true);

		server.runCommand("gamemode creative @a");
		server.runCommand("fill 36 85 36 44 101 44 minecraft:air");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("tp @a 8.5 100 8.5");
		context.waitTicks(5);
	}

	private static void testSmartTool(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.smartTool), "Smart tool should start on");
		// Something to stand on, or a survival player falls out of the world during the test.
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:torch");
		server.runCommand("item replace entity @a hotbar.1 with minecraft:stone_shovel");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:golden_pickaxe[enchantments={efficiency:5}]");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:iron_pickaxe");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:iron_shovel");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:iron_pickaxe[enchantments={efficiency:3}]");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:stone_axe");
		server.runCommand("item replace entity @a hotbar.7 with minecraft:diamond_axe[damage=1560]");
		server.runCommand("item replace entity @a hotbar.8 with minecraft:iron_hoe");
		server.runCommand("setblock 9 100 8 minecraft:stone");
		server.runCommand("setblock 9 100 9 minecraft:dirt");
		server.runCommand("setblock 9 100 7 minecraft:oak_log");
		server.runCommand("setblock 9 101 8 minecraft:diamond_ore");
		server.runCommand("setblock 9 101 9 minecraft:glass");
		server.runCommand("setblock 9 101 7 minecraft:sculk_catalyst");
		server.runCommand("setblock 9 102 8 minecraft:oak_leaves");
		// The torch stands in for a sword, gone back to after each block.
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(10);

		// Stone takes the fastest pickaxe, the gold one with Efficiency V. Diamond ore takes the best that gets its
		// drops, the iron one with Efficiency III over the plain one. The nearly broken axe is skipped.
		check(mineWith(context, server, new BlockPos(9, 100, 8)) == 2, "Stone should select the fastest pickaxe");
		check(mineWith(context, server, new BlockPos(9, 101, 8)) == 5, "Diamond ore should select the best pickaxe that can mine it");
		check(context.computeOnClient(client -> client.level.getBlockState(new BlockPos(9, 101, 8)).is(net.minecraft.world.level.block.Blocks.DIAMOND_ORE)), "The gold pickaxe shouldn't break diamond ore before the switch");
		check(mineWith(context, server, new BlockPos(9, 100, 9)) == 4, "Dirt should select the best shovel");
		check(mineWith(context, server, new BlockPos(9, 100, 7)) == 6, "Wood should select an axe that won't break");
		check(mineWith(context, server, new BlockPos(9, 101, 9)) == 0, "Glass needs no tool, so the slot shouldn't change");
		check(mineWith(context, server, new BlockPos(9, 102, 8)) == 0, "Leaves shouldn't select the hoe");
		check(mineWith(context, server, new BlockPos(9, 101, 7)) == 8, "A sculk catalyst should select the hoe");

		// Without Silk Touch anywhere, glass keeps what's in hand. With it, ender chests and glass take the Silk Touch
		// pickaxe over faster ones, though stone still takes the fastest.
		check(mineWith(context, server, new BlockPos(9, 101, 9)) == 0, "Glass without a Silk Touch tool shouldn't change the slot");

		// Wool: with no shears, a tool in hand goes for a hand, here the torch as the hotbar is full; something that
		// doesn't wear stays. Shears come first whenever there are some.
		BlockState wool = Blocks.WOOL.white().defaultBlockState();
		SmartTool.Enchants noEnchants = (enchantment, stack) -> 0;
		check(context.computeOnClient(client -> {
			Inventory inventory = client.player.getInventory();
			inventory.setSelectedSlot(1);
			int fromShovel = SmartTool.pick(inventory, wool, noEnchants);
			inventory.setSelectedSlot(0);
			return fromShovel == 0 && SmartTool.pick(inventory, wool, noEnchants) == -1;
		}), "Wool without shears should switch a tool for a hand, and keep a hand");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:air");
		context.waitTicks(5);
		check(context.computeOnClient(client -> {
			Inventory inventory = client.player.getInventory();
			inventory.setSelectedSlot(1);
			int empty = SmartTool.pick(inventory, wool, noEnchants);
			inventory.setSelectedSlot(0);
			return empty == 6;
		}), "Wool without shears should switch a tool for an empty slot first");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:shears");
		server.runCommand("setblock 9 102 9 minecraft:white_wool");
		context.waitTicks(5);
		check(mineWith(context, server, new BlockPos(9, 102, 9)) == 6, "Wool should select the shears");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:stone_axe");
		context.waitTicks(5);

		// Mining on from one block to another switches again, and goes back to the first slot at the end.
		context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(9, 100, 8), net.minecraft.core.Direction.WEST));
		holdMining(context, new BlockPos(9, 100, 8));
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "Stone should select the pickaxe");
		context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(9, 100, 9), net.minecraft.core.Direction.WEST));
		holdMining(context, new BlockPos(9, 100, 9));
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 4), "Dirt next should select the shovel");
		context.runOnClient(client -> client.gameMode.stopDestroyBlock());
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "Letting go should go back to the first slot");

		// From a pickaxe, the shovel stays in hand after letting go: only a block needing the pickaxe goes back to it.
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(3));
		context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(9, 100, 9), net.minecraft.core.Direction.WEST));
		holdMining(context, new BlockPos(9, 100, 9));
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 4), "Dirt should select the shovel from the pickaxe");
		context.runOnClient(client -> client.gameMode.stopDestroyBlock());
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 4), "Letting go shouldn't go back to a pickaxe");
		context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(9, 100, 8), net.minecraft.core.Direction.WEST));
		holdMining(context, new BlockPos(9, 100, 8));
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "Stone should select the pickaxe again");
		context.runOnClient(client -> client.gameMode.stopDestroyBlock());
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "Letting go should keep the pickaxe");

		// From an empty hand too, the pickaxe stays.
		server.runCommand("item replace entity @a hotbar.0 with minecraft:air");
		context.waitTicks(5);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(9, 100, 8), net.minecraft.core.Direction.WEST));
		holdMining(context, new BlockPos(9, 100, 8));
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "Stone should select the pickaxe from an empty hand");
		context.runOnClient(client -> client.gameMode.stopDestroyBlock());
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "Letting go shouldn't go back to an empty hand");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:torch");
		context.waitTicks(5);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));

		// The stone shovel in hand from here.
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(1));
		server.runCommand("item replace entity @a hotbar.0 with minecraft:stone_pickaxe[enchantments={silk_touch:1}]");
		server.runCommand("setblock 9 102 9 minecraft:ender_chest");
		// Without Silk Touch the glass was just broken by hand, as it would be in play.
		server.runCommand("setblock 9 101 9 minecraft:glass");
		context.waitTicks(5);
		// A click shorter than the delay is a misclick, and switches nothing.
		int before = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(9, 101, 9), net.minecraft.core.Direction.WEST));
		for (int tick = 0; tick < 3; tick++) {
			context.waitTicks(1);
			context.runOnClient(client -> client.gameMode.continueDestroyBlock(new BlockPos(9, 101, 9), net.minecraft.core.Direction.WEST));
		}

		check(context.computeOnClient(client -> SmartTool.isPending()), "A switch should wait for the delay");
		context.runOnClient(client -> client.gameMode.stopDestroyBlock());
		context.waitTicks(20);
		check(context.computeOnClient(client -> !SmartTool.isPending() && client.player.getInventory().getSelectedSlot() == before), "A misclick shouldn't switch the tool");

		// Glass breaks by hand before the delay is up, so it waits for the switch instead.
		check(mineWith(context, server, new BlockPos(9, 101, 9)) == 0, "Glass should select the Silk Touch tool");
		check(context.computeOnClient(client -> client.level.getBlockState(new BlockPos(9, 101, 9)).is(net.minecraft.world.level.block.Blocks.GLASS)), "Glass shouldn't break before the switch");
		check(mineWith(context, server, new BlockPos(9, 100, 8)) == 2, "Stone should still select the fastest pickaxe");
		check(mineWith(context, server, new BlockPos(9, 102, 9)) == 0, "An ender chest should select the Silk Touch pickaxe");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:torch");
		context.waitTicks(2);
		check(mineWith(context, server, new BlockPos(9, 100, 7)) == 6, "Wood should select the axe again");

		// Cobwebs take shears, or without them a sword.
		server.runCommand("item replace entity @a hotbar.1 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:shears");
		server.runCommand("setblock 9 103 8 minecraft:cobweb");
		context.waitTicks(5);
		// From the torch: a sword already in hand cuts the web before the switch's delay is up.
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(2);
		check(mineWith(context, server, new BlockPos(9, 103, 8)) == 4, "A cobweb should select the shears");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:iron_shovel");
		server.runCommand("setblock 9 103 8 minecraft:cobweb");
		context.waitTicks(5);
		check(mineWith(context, server, new BlockPos(9, 103, 8)) == 1, "Without shears a cobweb should select the sword");

		// A worse tool of the right kind in hand is swapped for the best.
		server.runCommand("setblock 9 102 7 minecraft:deepslate");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(3));
		context.waitTicks(5);
		check(mineWith(context, server, new BlockPos(9, 102, 7)) == 2, "A plain iron pickaxe in hand should be swapped for the faster gold one");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(2));
		context.waitTicks(5);
		check(mineWith(context, server, new BlockPos(9, 102, 7)) == 2, "The best pickaxe should stay selected");

		// Off, the selection is left alone.
		context.runOnClient(client -> JuiceClient.CONFIG.smartTool = false);
		check(mineWith(context, server, new BlockPos(9, 100, 9)) == 2, "Smart tool off shouldn't change the slot");
		context.runOnClient(client -> JuiceClient.CONFIG.smartTool = true);

		// A boat is hit with the axe, kept for a moment after for the next hit, and stays after, as it was switched to from the pickaxe, another tool.
		server.runCommand("summon minecraft:oak_boat 10.5 100 8.5 {NoGravity:1b}");
		context.waitTicks(10);
		int axeSlot = context.computeOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat) {
					client.gameMode.attack(client.player, entity);
					return client.player.getInventory().getSelectedSlot();
				}
			}

			return -1;
		});
		check(axeSlot == 6, "Hitting a boat should select the axe, not " + axeSlot);
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 6), "The axe should stay for the next hit");
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 6), "The axe should stay after hitting the boat, from a pickaxe");
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().getSelectedSlot()) == 6, "The server should stay on the axe");
		server.runCommand("kill @e[type=minecraft:oak_boat]");
		server.runCommand("kill @e[type=minecraft:item]");

		// A minecart is hit with the fastest pickaxe, which stays after, as it was switched to from the shovel, another tool.
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(4));
		server.runCommand("summon minecraft:minecart 10.5 100 8.5 {NoGravity:1b}");
		context.waitTicks(10);
		int pickSlot = context.computeOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity instanceof net.minecraft.world.entity.vehicle.minecart.AbstractMinecart) {
					client.gameMode.attack(client.player, entity);
					return client.player.getInventory().getSelectedSlot();
				}
			}

			return -1;
		});
		check(pickSlot == 2, "Hitting a minecart should select the fastest pickaxe, not " + pickSlot);
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "The pickaxe should stay after hitting the minecart, from a shovel");
		server.runCommand("kill @e[type=minecraft:minecart]");
		server.runCommand("kill @e[type=minecraft:item]");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(2));
		context.waitTicks(5);

		// Right-clicking TNT lights it: the flint and steel comes down from the inventory, then the pickaxe is back.
		server.runCommand("item replace entity @a inventory.0 with minecraft:flint_and_steel");
		BlockPos tnt = new BlockPos(10, 100, 8);
		server.runCommand("setblock 10 100 8 minecraft:tnt");
		context.waitTicks(5);
		int flintSlot = useOnBlock(context, server, tnt);
		check(flintSlot >= 0 && flintSlot != 2 && context.computeOnClient(client -> client.player.getInventory().getItem(flintSlot).is(Items.FLINT_AND_STEEL)),
				"Right-clicking TNT should bring down and select the flint and steel, not slot " + flintSlot);
		check(server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(tnt).isAir()), "The TNT should be lit");
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "The pickaxe should be back after lighting TNT");

		// From the hotbar, straight away; turned off, nothing.
		server.runCommand("setblock 10 100 8 minecraft:tnt");
		context.waitTicks(5);
		check(useOnBlock(context, server, tnt) == flintSlot, "The flint and steel in the hotbar should be selected");
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		context.runOnClient(client -> JuiceClient.CONFIG.rightClickActivate = false);
		server.runCommand("setblock 10 100 8 minecraft:tnt");
		context.waitTicks(5);
		check(useOnBlock(context, server, tnt) == 2, "With Right Click Activate off, the slot shouldn't change");
		context.runOnClient(client -> JuiceClient.CONFIG.rightClickActivate = true);

		// An end portal frame gets an eye of ender, brought down from the inventory, but not once it has one.
		server.runCommand("item replace entity @a inventory.1 with minecraft:ender_eye 3");
		server.runCommand("setblock 10 100 8 minecraft:end_portal_frame");
		context.waitTicks(5);
		int eyeSlot = useOnBlock(context, server, tnt);
		check(eyeSlot != 2 && context.computeOnClient(client -> client.player.getInventory().getItem(eyeSlot).is(Items.ENDER_EYE)),
				"Right-clicking an end portal frame should select the eye of ender, not slot " + eyeSlot);
		check(server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(tnt)
				.getValue(net.minecraft.world.level.block.EndPortalFrameBlock.HAS_EYE)), "The eye should be in the frame");
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "The pickaxe should be back after placing the eye");
		check(useOnBlock(context, server, tnt) == 2, "A frame that has an eye shouldn't change the slot");
		server.runCommand("setblock 10 100 8 minecraft:air");

		// A finished nether portal frame, 4 wide and 5 high, facing the player: clicking the inside of its bottom lights
		// it with the flint and steel. Obsidian that isn't a frame leaves the slot alone.
		server.runCommand("fill 11 99 7 11 103 10 minecraft:obsidian");
		server.runCommand("fill 11 100 8 11 102 9 minecraft:air");
		context.waitTicks(5);
		check(useOnBlock(context, server, new BlockPos(11, 99, 8), net.minecraft.core.Direction.UP) == flintSlot, "Clicking inside a nether portal frame should select the flint and steel");
		check(server.computeOnServer(minecraftServer -> minecraftServer.overworld().getBlockState(new BlockPos(11, 100, 8)).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)),
				"The nether portal should be lit");
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "The pickaxe should be back after lighting the portal");
		check(useOnBlock(context, server, new BlockPos(11, 99, 7), net.minecraft.core.Direction.WEST) == 2, "Clicking the outside of the frame shouldn't change the slot");
		server.runCommand("setblock 10 99 8 minecraft:obsidian");
		context.waitTicks(5);
		check(useOnBlock(context, server, new BlockPos(10, 99, 8), net.minecraft.core.Direction.UP) == 2, "Obsidian that isn't a portal frame shouldn't change the slot");
		server.runCommand("fill 10 99 7 11 103 10 minecraft:air");
		server.runCommand("setblock 8 99 8 minecraft:barrier");

		// Right-clicking water places a boat, brought down from the inventory, then the pickaxe is back.
		server.runCommand("fill 9 96 6 13 96 11 minecraft:stone");
		server.runCommand("fill 9 97 6 13 99 11 minecraft:water");
		server.runCommand("fill 9 100 6 13 103 11 minecraft:air");
		server.runCommand("item replace entity @a inventory.2 with minecraft:oak_chest_boat");
		server.runCommand("item replace entity @a inventory.3 with minecraft:birch_boat");
		server.runCommand("tp @a 8.5 100 8.5 -90 50");
		context.waitTicks(10);
		check(context.computeOnClient(client -> SmartTool.aimsAtWater(client.player)), "Looking down at the pool should aim at water");
		context.getInput().holdKeyFor(options -> options.keyUse, 1);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedItem().isEmpty()
				|| client.player.getInventory().getSelectedItem().is(Items.BIRCH_BOAT)), "Right-clicking water should select the plain boat over the chest boat");
		check(server.computeOnServer(minecraftServer -> !minecraftServer.overworld().getEntities(net.minecraft.world.entity.EntityTypes.BIRCH_BOAT, entity -> true).isEmpty()),
				"The boat should be placed on the water");
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "The pickaxe should be back after placing the boat");
		server.runCommand("kill @e[type=minecraft:birch_boat]");

		// Holding a bucket, it's left to the bucket; looking at a block, nothing changes.
		server.runCommand("item replace entity @a hotbar.2 with minecraft:bucket");
		context.waitTicks(5);
		context.getInput().holdKeyFor(options -> options.keyUse, 1);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2 && client.player.getInventory().getItem(2).is(Items.WATER_BUCKET)),
				"Holding a bucket, right-clicking water should fill it");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:diamond_pickaxe");
		server.runCommand("fill 9 97 6 13 99 11 minecraft:stone");
		server.runCommand("item replace entity @a inventory.3 with minecraft:birch_boat");
		context.waitTicks(5);
		check(context.computeOnClient(client -> !SmartTool.aimsAtWater(client.player)), "Looking at stone shouldn't aim at water");
		context.getInput().holdKeyFor(options -> options.keyUse, 1);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "Right-clicking stone shouldn't bring out a boat");

		// The top of ice takes a boat as water does, unless a block is in hand to be placed there.
		server.runCommand("fill 9 99 6 13 99 11 minecraft:packed_ice");
		context.waitTicks(5);
		check(context.computeOnClient(client -> SmartTool.aimsAtIce(client.player) && !SmartTool.aimsAtWater(client.player)), "Looking down at ice should aim at ice");
		context.getInput().holdKeyFor(options -> options.keyUse, 1);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> !minecraftServer.overworld().getEntities(net.minecraft.world.entity.EntityTypes.BIRCH_BOAT, entity -> true).isEmpty()),
				"Right-clicking ice should place the boat");
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS + 5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2), "The pickaxe should be back after placing the boat on ice");
		server.runCommand("kill @e[type=minecraft:birch_boat]");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("item replace entity @a inventory.3 with minecraft:birch_boat");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:cobblestone 2");
		context.waitTicks(5);
		context.getInput().holdKeyFor(options -> options.keyUse, 1);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 2 && client.player.getInventory().getItem(2).is(Items.COBBLESTONE)),
				"Holding a block, right-clicking ice should place the block");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:diamond_pickaxe");
		server.runCommand("fill 9 96 6 13 103 11 minecraft:air");
		server.runCommand("kill @e[type=minecraft:birch_boat]");
		server.runCommand("kill @e[type=minecraft:item]");

		server.runCommand("fill 9 100 7 9 102 9 minecraft:air");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testAutoEat(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoEat && JuiceClient.CONFIG.autoEatHunger == 14), "Auto eat should start on, at 14");
		// Auto Gap would eat golden apples before the food these checks are about.
		context.runOnClient(client -> JuiceClient.CONFIG.autoGap = false);
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:rotten_flesh 8");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:bread 8");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:cooked_beef 8");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:golden_apple 8");
		server.runCommand("item replace entity @a hotbar.7 with minecraft:golden_carrot 8");
		server.runCommand("item replace entity @a hotbar.8 with minecraft:enchanted_golden_apple 8");
		// Something to right-click by mistake: eating mustn't open it.
		server.runCommand("setblock 10 100 8 minecraft:crafting_table");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);

		// Above the threshold, nothing is eaten.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(15));
		context.waitTicks(20);
		check(context.computeOnClient(client -> !AutoEat.isEating() && client.player.getInventory().getItem(5).getCount() == 8), "Shouldn't eat above the threshold");

		// At it, the steak is eaten over everything else, then the sword is back in hand.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 5 && client.player.isUsingItem()), "Should be eating the steak");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should be back in hand");
		check(context.computeOnClient(client -> client.gui.screen() == null), "Eating shouldn't use the crafting table");
		// One steak, and the use key let go of, so the player isn't left eating and slowed down.
		check(context.computeOnClient(client -> client.player.getInventory().getItem(5).getCount() == 7), "Only one steak should be eaten");
		check(context.computeOnClient(client -> !client.options.keyUse.isDown() && !client.player.isUsingItem()), "The use key should be let go of after eating");
		int food = server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().getFoodLevel());
		check(food == 18, "One steak should have been eaten: food is " + food);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(5).getCount() == 7
				&& client.player.getInventory().getItem(4).getCount() == 8
				&& client.player.getInventory().getItem(3).getCount() == 8
				&& client.player.getInventory().getItem(6).getCount() == 8
				&& client.player.getInventory().getItem(7).getCount() == 8), "Only the steak should have been eaten");

		// Without steak and bread, the golden carrot comes next, then the golden apple.
		server.runCommand("item replace entity @a hotbar.4 with minecraft:air");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:air");
		check(eatsFrom(context, server) == 7, "The golden carrot should be eaten next");
		server.runCommand("item replace entity @a hotbar.7 with minecraft:air");
		check(eatsFrom(context, server) == 6, "The golden apple should be eaten next");

		// With only rotten flesh and an enchanted golden apple, nothing is eaten.
		server.runCommand("item replace entity @a hotbar.6 with minecraft:air");
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(10));
		context.waitTicks(40);
		check(context.computeOnClient(client -> !AutoEat.isEating() && client.player.getInventory().getItem(3).getCount() == 8
				&& client.player.getInventory().getItem(8).getCount() == 8), "Rotten flesh and enchanted golden apples shouldn't be eaten");

		// Hurt, with a full hunger bar, only a golden apple can be eaten, and is. Once it's healing, no more. Full before the
		// bread is back, or it would be eaten for hunger.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(20));
		server.runCommand("item replace entity @a hotbar.4 with minecraft:bread 8");
		server.runCommand("item replace entity @a hotbar.6 with minecraft:golden_apple 8");
		// Still healing from the golden apple eaten above.
		server.runCommand("effect clear @a");
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.getFoodData().setFoodLevel(20);
			player.getFoodData().setSaturation(0F);
			player.setHealth(8F);
		});
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 6), "Hurt, the golden apple should be eaten");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(6).getCount() == 7
				&& client.player.getInventory().getItem(4).getCount() == 8), "Only one golden apple should be eaten while healing");

		// Hurt and a little hungry, without golden apples, the bread is eaten.
		server.runCommand("item replace entity @a hotbar.6 with minecraft:air");
		server.runCommand("effect clear @a");
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.getFoodData().setFoodLevel(19);
			player.setHealth(8F);
		});
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 4), "Hurt, the bread should be eaten");
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().setHealth(20F));
		context.waitTicks(10);

		server.runCommand("setblock 10 100 8 minecraft:air");
		// Later tests need a full hunger bar to heal.
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(20));
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.runOnClient(client -> JuiceClient.CONFIG.autoGap = true);
		context.waitTicks(5);
	}

	private static void testTakeAll(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.takeAll && JuiceClient.CONFIG.takeAllDelay == 1), "Take all should start on, a slot a tick");

		// Waits vary, from none up to the delay, and are none with no delay.
		java.util.Random random = new java.util.Random(1);
		java.util.Set<Integer> waits = new java.util.HashSet<>();

		for (int i = 0; i < 200; i++) {
			waits.add(TakeAll.nextWait(random, 4));
		}

		check(waits.equals(java.util.Set.of(0, 1, 2, 3, 4)), "Waits should range from none to the delay: " + waits);
		check(TakeAll.nextWait(random, 0) == 0, "No delay should mean no wait");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("setblock 10 100 8 minecraft:chest");
		server.runCommand("item replace block 10 100 8 container.0 with minecraft:diamond 64");
		server.runCommand("item replace block 10 100 8 container.5 with minecraft:iron_ingot 32");
		server.runCommand("item replace block 10 100 8 container.13 with minecraft:oak_log 64");
		server.runCommand("item replace block 10 100 8 container.26 with minecraft:bread 10");
		context.waitTicks(5);

		// The button is on the chest's screen.
		openChest(context, server);
		check(context.computeOnClient(client -> Screens.getWidgets(client.gui.screen()).stream()
				.anyMatch(widget -> widget.getMessage().getString().equals("Take All"))), "The chest should have a Take All button");
		check(context.computeOnClient(client -> Screens.getWidgets(client.gui.screen()).stream()
				.anyMatch(widget -> widget.getMessage().getString().equals("Put All"))), "The chest should have a Put All button");
		context.takeScreenshot("juiceclient_take_all");

		// Taking all, a slot a tick, empties the chest into the inventory, on the server too.
		context.runOnClient(client -> TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen()));
		check(context.computeOnClient(client -> TakeAll.isTaking()), "Take all should have slots queued");
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.DIAMOND) == 64
				&& client.player.getInventory().countItem(Items.IRON_INGOT) == 32
				&& client.player.getInventory().countItem(Items.OAK_LOG) == 64
				&& client.player.getInventory().countItem(Items.BREAD) == 10), "Everything should be in the inventory");
		check(server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			return chest.isEmpty();
		}), "The chest should be empty on the server");

		// With only diamonds listed, Put All moves just the diamonds.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.putAllHotbar = true;
			JuiceClient.CONFIG.putAllFilter = PutAllFilter.ONLY_LISTED;
			JuiceClient.CONFIG.setPutAllItem(Items.DIAMOND, true);
			TakeAll.startPut((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen());
		});
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.DIAMOND) == 0
				&& client.player.getInventory().countItem(Items.IRON_INGOT) == 32
				&& client.player.getInventory().countItem(Items.OAK_LOG) == 64
				&& client.player.getInventory().countItem(Items.BREAD) == 10), "Only listed should move only the diamonds");

		// With oak logs listed to leave, everything else goes.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.putAllFilter = PutAllFilter.EXCEPT_LISTED;
			JuiceClient.CONFIG.clearPutAllItems();
			JuiceClient.CONFIG.setPutAllItem(Items.OAK_LOG, true);
			TakeAll.startPut((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen());
		});
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.IRON_INGOT) == 0
				&& client.player.getInventory().countItem(Items.OAK_LOG) == 64
				&& client.player.getInventory().countItem(Items.BREAD) == 0), "All but listed should leave only the oak logs");
		check(server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			return chest.countItem(Items.DIAMOND) == 64 && chest.countItem(Items.IRON_INGOT) == 32 && chest.countItem(Items.BREAD) == 10
					&& chest.countItem(Items.OAK_LOG) == 0;
		}), "The filtered items should be in the chest, on the server");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.putAllHotbar = false;
			JuiceClient.CONFIG.putAllFilter = PutAllFilter.OFF;
			JuiceClient.CONFIG.clearPutAllItems();
		});
		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("setblock 10 100 8 minecraft:chest");

		// Put All puts the inventory's things in the chest, but the hotbar's bread stays unless chosen.
		context.runOnClient(client -> client.player.closeContainer());
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a inventory.0 with minecraft:diamond 64");
		server.runCommand("item replace entity @a inventory.20 with minecraft:oak_log 64");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:bread 10");
		context.waitTicks(5);
		openChest(context, server);
		context.runOnClient(client -> TakeAll.startPut((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen()));
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.BREAD) == 10
				&& client.player.getInventory().countItem(Items.DIAMOND) == 0), "Put All should leave only the hotbar's bread");
		check(server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			return chest.countItem(Items.DIAMOND) == 64 && chest.countItem(Items.OAK_LOG) == 64 && chest.countItem(Items.BREAD) == 0;
		}), "The chest should have the items back, on the server");
		context.runOnClient(client -> JuiceClient.CONFIG.putAllHotbar = true);
		context.runOnClient(client -> TakeAll.startPut((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen()));
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().isEmpty()), "Put All with the hotbar should empty the inventory");
		context.runOnClient(client -> JuiceClient.CONFIG.putAllHotbar = false);
		context.runOnClient(client -> client.player.closeContainer());
		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("setblock 10 100 8 minecraft:chest");

		// Partial stacks of the same thing are gathered with a double-click and moved as one stack.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		for (int slot : new int[] {1, 4, 9, 20, 22}) {
			server.runCommand("item replace block 10 100 8 container." + slot + " with minecraft:cobblestone 5");
		}
		server.runCommand("item replace block 10 100 8 container.2 with minecraft:string 3");
		context.waitTicks(5);
		openChest(context, server);
		int gathersBefore = context.computeOnClient(client -> TakeAll.gathers());
		context.runOnClient(client -> TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen()));
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> TakeAll.gathers()) == gathersBefore + 1, "The cobblestone should be gathered once, the lone string not");
		check(context.computeOnClient(client -> {
			var inventory = client.player.getInventory();
			int stacks = 0;

			for (int slot = 0; slot < 36; slot++) {
				stacks += inventory.getItem(slot).is(Items.COBBLESTONE) ? 1 : 0;
			}

			return stacks == 1 && inventory.countItem(Items.COBBLESTONE) == 25 && inventory.countItem(Items.STRING) == 3 && inventory.getItem(0).is(Items.IRON_SWORD)
					&& client.player.containerMenu.getCarried().isEmpty();
		}), "The cobblestone should arrive as one stack of 25, with the string and nothing left on the cursor");
		check(server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return chest.isEmpty() && player.getInventory().countItem(Items.COBBLESTONE) == 25;
		}), "The chest should be empty and the cobblestone in the inventory, on the server");

		// With some already in the inventory, a double-click would take from there too, so each stack is shift-clicked.
		for (int slot : new int[] {1, 4}) {
			server.runCommand("item replace block 10 100 8 container." + slot + " with minecraft:cobblestone 5");
		}
		context.waitTicks(5);
		check(context.computeOnClient(client -> {
			TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen());
			return !TakeAll.canGather(client.player.containerMenu, 1);
		}), "With cobblestone in the inventory, the chest's shouldn't be gathered");
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> TakeAll.gathers() == gathersBefore + 1 && client.player.getInventory().countItem(Items.COBBLESTONE) == 35),
				"The cobblestone should be shift-clicked over without gathering");
		context.runOnClient(client -> client.player.closeContainer());
		server.runCommand("clear @a");
		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("setblock 10 100 8 minecraft:chest");

		// With Auto Drop on, Take All leaves the things on its list; with it off, they come too.
		server.runCommand("item replace block 10 100 8 container.0 with minecraft:diamond 64");
		server.runCommand("item replace block 10 100 8 container.3 with minecraft:rotten_flesh 20");
		server.runCommand("item replace block 10 100 8 container.7 with minecraft:rotten_flesh 12");
		context.waitTicks(5);
		openChest(context, server);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoDrop = true;
			JuiceClient.CONFIG.setAutoDropMode(Items.ROTTEN_FLESH, AutoDropMode.DROP);
			TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen());
		});
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.DIAMOND) == 64
				&& client.player.getInventory().countItem(Items.ROTTEN_FLESH) == 0), "Take All should leave the auto-dropped rotten flesh");
		check(server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			return chest.countItem(Items.ROTTEN_FLESH) == 32 && chest.countItem(Items.DIAMOND) == 0;
		}), "The rotten flesh should still be in the chest, on the server");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoDrop = false;
			TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen());
		});
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.ROTTEN_FLESH) == 32),
				"With Auto Drop off, Take All should take the rotten flesh too");
		context.runOnClient(client -> {
			client.player.closeContainer();
			JuiceClient.CONFIG.autoDrop = true;
			JuiceClient.CONFIG.clearAutoDropItems();
		});
		server.runCommand("clear @a");
		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("setblock 10 100 8 minecraft:chest");

		// With a full inventory, nothing moves and it stops.
		for (int slot = 0; slot < 36; slot++) {
			server.runCommand("item replace entity @a " + (slot < 9 ? "hotbar." + slot : "inventory." + (slot - 9)) + " with minecraft:cobblestone 64");
		}

		server.runCommand("item replace block 10 100 8 container.0 with minecraft:diamond 64");
		context.waitTicks(5);
		openChest(context, server);
		context.runOnClient(client -> TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen()));
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			return chest.getItem(0).getCount() == 64;
		}), "A full inventory should leave the diamonds in the chest");
		context.runOnClient(client -> client.player.closeContainer());

		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	/** The chest's slot contents on the server, as "item count" with empty slots left out, in slot order. */
	private static List<String> chestContents(TestServerContext server) {
		return server.computeOnServer(minecraftServer -> {
			var chest = (net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8));
			List<String> contents = new java.util.ArrayList<>();

			for (int slot = 0; slot < chest.getContainerSize(); slot++) {
				net.minecraft.world.item.ItemStack stack = chest.getItem(slot);
				contents.add(stack.isEmpty() ? "-" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + " " + stack.getCount());
			}

			return contents;
		});
	}

	/** How many more clicks the server undoes while a stack is on the cursor, for the sort test. */
	private static final java.util.concurrent.atomic.AtomicInteger SORT_UNDOS = new java.util.concurrent.atomic.AtomicInteger();

	static {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(minecraftServer -> {
			if (SORT_UNDOS.get() <= 0 || minecraftServer.getPlayerList().getPlayers().isEmpty()) {
				return;
			}
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			ItemStack carried = player.containerMenu.getCarried();
			if (carried.isEmpty()) {
				return;
			}
			player.containerMenu.setCarried(ItemStack.EMPTY);
			// Back in the first empty slot of the inventory, where a full inventory's one gap is.
			for (int slot = 9; slot < 36; slot++) {
				if (player.getInventory().getItem(slot).isEmpty()) {
					player.getInventory().setItem(slot, carried);
					break;
				}
			}
			player.containerMenu.sendAllDataToRemote();
			SORT_UNDOS.decrementAndGet();
		});
	}

	private static void sortChest(ClientGameTestContext context, SortMode mode, boolean inventory) {
		context.runOnClient(client -> {
			JuiceClient.CONFIG.sortMode = mode;
			Sorter.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen(), inventory);
		});
		context.waitFor(client -> !Sorter.isSorting(), TIMEOUT_TICKS * 4);
		context.waitTicks(5);
	}

	private static void testSort(ClientGameTestContext context, TestServerContext server) {
		// Each group gets its own things, going by the game's tags once in a world.
		java.util.Map<net.minecraft.world.item.Item, ItemGroup> groups = new java.util.LinkedHashMap<>();
		groups.put(Items.IRON_CHESTPLATE, ItemGroup.ARMOR);
		groups.put(Items.SHIELD, ItemGroup.ARMOR);
		groups.put(Items.DIAMOND_SWORD, ItemGroup.WEAPONS);
		groups.put(Items.ARROW, ItemGroup.WEAPONS);
		groups.put(Items.IRON_PICKAXE, ItemGroup.TOOLS);
		groups.put(Items.WATER_BUCKET, ItemGroup.TOOLS);
		groups.put(Items.OAK_LOG, ItemGroup.WOOD);
		groups.put(Items.SPRUCE_PLANKS, ItemGroup.WOOD);
		groups.put(Items.STICK, ItemGroup.WOOD);
		groups.put(Items.COBBLESTONE, ItemGroup.STONE);
		groups.put(Items.DEEPSLATE, ItemGroup.STONE);
		groups.put(Items.STONE_BRICKS, ItemGroup.STONE);
		groups.put(Items.NETHERRACK, ItemGroup.STONE);
		groups.put(Items.BREAD, ItemGroup.FOOD);
		groups.put(Items.COOKED_BEEF, ItemGroup.FOOD);
		groups.put(Items.WHEAT_SEEDS, ItemGroup.FARMING);
		groups.put(Items.OAK_SAPLING, ItemGroup.FARMING);
		groups.put(Items.BONE_MEAL, ItemGroup.FARMING);
		groups.put(Items.SUGAR_CANE, ItemGroup.FARMING);
		groups.put(Items.DIAMOND, ItemGroup.MINERALS);
		groups.put(Items.IRON_INGOT, ItemGroup.MINERALS);
		groups.put(Items.RAW_GOLD, ItemGroup.MINERALS);
		groups.put(Items.DEEPSLATE_IRON_ORE, ItemGroup.MINERALS);
		groups.put(Items.DIRT, ItemGroup.NATURE);
		groups.put(Items.SAND, ItemGroup.NATURE);
		groups.put(Items.OAK_LEAVES, ItemGroup.NATURE);
		groups.put(Items.POPPY, ItemGroup.NATURE);
		groups.put(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("white_wool")), ItemGroup.COLORED);
		groups.put(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("red_concrete")), ItemGroup.COLORED);
		groups.put(Items.GLASS, ItemGroup.COLORED);
		groups.put(Items.REDSTONE, ItemGroup.REDSTONE);
		groups.put(Items.REPEATER, ItemGroup.REDSTONE);
		groups.put(Items.RAIL, ItemGroup.REDSTONE);
		groups.put(Items.CHEST, ItemGroup.UTILITY);
		groups.put(Items.CRAFTING_TABLE, ItemGroup.UTILITY);
		groups.put(Items.TORCH, ItemGroup.UTILITY);
		groups.put(Items.SHULKER_BOX, ItemGroup.UTILITY);
		groups.put(Items.POTION, ItemGroup.POTIONS);
		groups.put(Items.BONE, ItemGroup.MOB_DROPS);
		groups.put(Items.ROTTEN_FLESH, ItemGroup.MOB_DROPS);
		groups.put(Items.GUNPOWDER, ItemGroup.MOB_DROPS);
		List<String> wrong = context.computeOnClient(client -> groups.entrySet().stream()
				.filter(entry -> ItemGroup.of(new net.minecraft.world.item.ItemStack(entry.getKey())) != entry.getValue())
				.map(entry -> entry.getKey() + " is " + ItemGroup.of(new net.minecraft.world.item.ItemStack(entry.getKey())))
				.toList());
		check(wrong.isEmpty(), "Items in the wrong sort group: " + wrong);

		check(context.computeOnClient(client -> JuiceClient.CONFIG.sortButtons && JuiceClient.CONFIG.sortMode == SortMode.TYPE
				&& JuiceClient.CONFIG.sortDelay == 3), "Sort should start on, by type");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("setblock 10 100 8 minecraft:chest");
		server.runCommand("item replace block 10 100 8 container.0 with minecraft:cobblestone 20");
		server.runCommand("item replace block 10 100 8 container.3 with minecraft:diamond 5");
		server.runCommand("item replace block 10 100 8 container.4 with minecraft:bread 3");
		server.runCommand("item replace block 10 100 8 container.7 with minecraft:cobblestone 50");
		server.runCommand("item replace block 10 100 8 container.9 with minecraft:iron_sword");
		server.runCommand("item replace block 10 100 8 container.12 with minecraft:cobblestone 30");
		server.runCommand("item replace block 10 100 8 container.20 with minecraft:diamond 2");
		server.runCommand("item replace block 10 100 8 container.26 with minecraft:netherite_ingot 1");
		context.waitTicks(5);
		openChest(context, server);
		check(context.computeOnClient(client -> Screens.getWidgets(client.gui.screen()).stream()
				.filter(widget -> widget.getMessage().getString().equals("Sort")).count() == 2), "The chest should have two Sort buttons");

		// Watching it go: a stack is carried on the cursor between clicks.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.sortMode = SortMode.TYPE;
			Sorter.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen(), false);
		});
		context.waitFor(client -> !client.player.containerMenu.getCarried().isEmpty(), TIMEOUT_TICKS);
		context.takeScreenshot("juiceclient_sort_carrying");
		context.waitFor(client -> !Sorter.isSorting(), TIMEOUT_TICKS * 4);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.containerMenu.getCarried().isEmpty()), "Nothing should be left on the cursor");
		// By type: the sword, the stone, the bread, then the minerals; the cobblestone joined into full stacks first.
		List<String> byType = chestContents(server);
		check(byType.subList(0, 7).equals(List.of("iron_sword 1", "cobblestone 64", "cobblestone 36", "bread 3", "diamond 7", "netherite_ingot 1", "-"))
				&& byType.stream().skip(7).allMatch("-"::equals), "Sorting by type gave " + byType);
		context.takeScreenshot("juiceclient_sort_type");

		sortChest(context, SortMode.VALUE, false);
		List<String> byValue = chestContents(server);
		check(byValue.subList(0, 6).equals(List.of("netherite_ingot 1", "diamond 7", "iron_sword 1", "cobblestone 64", "cobblestone 36", "bread 3")),
				"Sorting by value gave " + byValue);

		sortChest(context, SortMode.COUNT, false);
		List<String> byCount = chestContents(server);
		check(byCount.subList(0, 6).equals(List.of("cobblestone 64", "cobblestone 36", "diamond 7", "bread 3", "iron_sword 1", "netherite_ingot 1")),
				"Sorting by count gave " + byCount);

		// The server opening the chest again partway, under a new id, as a plugin may: sorting goes on in it.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.sortMode = SortMode.VALUE;
			Sorter.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen(), false);
		});
		int firstId = context.computeOnClient(client -> client.player.containerMenu.containerId);
		context.waitTicks(4);
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.openMenu((net.minecraft.world.MenuProvider) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8)));
		});
		context.waitFor(client -> client.player.containerMenu.containerId != firstId, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> Sorter.isSorting()), "Sorting should go on in the chest opened again");
		context.waitFor(client -> !Sorter.isSorting(), TIMEOUT_TICKS * 4);
		context.waitTicks(5);
		// What was on the cursor as the chest opened again goes to the inventory, as the game does with any screen closed.
		List<String> reopened = chestContents(server);
		boolean ingotMoved = server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().countItem(Items.NETHERITE_INGOT) == 1);
		List<String> expected = new ArrayList<>(byValue);
		if (ingotMoved) {
			expected.remove("netherite_ingot 1");
			expected.add("-");
		}
		check(reopened.equals(expected), "Sorting by value in the chest opened again gave " + reopened);
		if (ingotMoved) {
			server.runCommand("clear @a minecraft:netherite_ingot");
			server.runCommand("item replace block 10 100 8 container.26 with minecraft:netherite_ingot 1");
		}

		// With food moved to the front of the groups, the bread goes first.
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.setScreen(new SortGroupsScreen(null)));
		context.waitTicks(5);
		pressListButton(context, "6. Food");
		context.takeScreenshot("juiceclient_sort_groups_picked");
		pressListButton(context, "1. Armor");
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_sort_groups");
		check(context.computeOnClient(client -> JuiceClient.CONFIG.sortGroupOrder().getFirst() == ItemGroup.FOOD
				&& JuiceClient.CONFIG.sortGroupOrder().get(1) == ItemGroup.ARMOR
				&& JuiceClient.CONFIG.sortGroupOrder().size() == ItemGroup.values().length), "Food should have moved to the front");
		context.runOnClient(client -> client.gui.setScreen(null));
		openChest(context, server);
		sortChest(context, SortMode.TYPE, false);
		List<String> foodFirst = chestContents(server);
		check(foodFirst.subList(0, 6).equals(List.of("bread 3", "iron_sword 1", "cobblestone 64", "cobblestone 36", "diamond 7", "netherite_ingot 1")),
				"Sorting with food first gave " + foodFirst);
		context.runOnClient(client -> JuiceClient.CONFIG.resetSortGroupOrder());

		// Chosen items go first and last, whatever the order says about them.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setSortPriority(Items.NETHERITE_INGOT, SortPriority.FRONT);
			JuiceClient.CONFIG.setSortPriority(Items.COBBLESTONE, SortPriority.BACK);
		});
		sortChest(context, SortMode.COUNT, false);
		List<String> byPriority = chestContents(server);
		check(byPriority.subList(0, 7).equals(List.of("netherite_ingot 1", "diamond 7", "bread 3", "iron_sword 1", "cobblestone 64", "cobblestone 36", "-")),
				"Sorting with priorities gave " + byPriority);
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.setScreen(new SortPriorityScreen(null)));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_sort_priorities");
		context.runOnClient(client -> {
			client.gui.setScreen(null);
			JuiceClient.CONFIG.clearSortPriorities();
		});
		check(context.computeOnClient(client -> JuiceClient.CONFIG.sortPriority(Items.NETHERITE_INGOT) == SortPriority.NORMAL), "Clearing should put every item back to normal");

		// The inventory's sort leaves the hotbar alone.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:torch 5");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:dirt 5");
		server.runCommand("item replace entity @a inventory.5 with minecraft:dirt 10");
		server.runCommand("item replace entity @a inventory.20 with minecraft:diamond_sword");
		server.runCommand("item replace entity @a inventory.26 with minecraft:dirt 7");
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(5);
		check(context.computeOnClient(client -> Screens.getWidgets(client.gui.screen()).stream()
				.filter(widget -> widget.getMessage().getString().equals("Sort")).count() == 1), "The inventory should have a Sort button");
		context.takeScreenshot("juiceclient_sort_inventory");
		sortChest(context, SortMode.TYPE, true);
		check(context.computeOnClient(client -> {
			net.minecraft.world.entity.player.Inventory inventory = client.player.getInventory();
			return inventory.getItem(0).is(Items.TORCH) && inventory.getItem(4).is(Items.DIRT) && inventory.getItem(4).getCount() == 5
					&& inventory.getItem(9).is(Items.DIAMOND_SWORD) && inventory.getItem(10).is(Items.DIRT) && inventory.getItem(10).getCount() == 17
					&& inventory.getItem(11).isEmpty() && inventory.getItem(35).isEmpty();
		}), "The inventory should be sorted with the hotbar untouched");
		check(server.computeOnServer(minecraftServer -> {
			net.minecraft.world.entity.player.Inventory inventory = minecraftServer.getPlayerList().getPlayers().getFirst().getInventory();
			return inventory.getItem(9).is(Items.DIAMOND_SWORD) && inventory.getItem(10).getCount() == 17 && inventory.getItem(4).getCount() == 5;
		}), "The inventory should be sorted on the server");

		// A full inventory of gear: trimmed, enchanted, damaged or plain, which all sort through to the end.
		server.runCommand("clear @a");
		String[] gear = {
				"diamond_chestplate[trim={material:\"minecraft:gold\",pattern:\"minecraft:coast\"}]", "iron_pickaxe[damage=40]", "netherite_sword[enchantments={\"minecraft:sharpness\":5}]",
				"iron_helmet", "diamond_pickaxe[enchantments={\"minecraft:efficiency\":5,\"minecraft:unbreaking\":3}]", "golden_boots", "diamond_chestplate",
				"iron_leggings[trim={material:\"minecraft:redstone\",pattern:\"minecraft:wild\"}]", "stone_axe", "diamond_sword", "iron_chestplate[damage=100]",
				"netherite_helmet[enchantments={\"minecraft:protection\":4},trim={material:\"minecraft:diamond\",pattern:\"minecraft:eye\"}]", "wooden_shovel",
				"iron_boots[enchantments={\"minecraft:feather_falling\":4}]", "diamond_leggings[trim={material:\"minecraft:gold\",pattern:\"minecraft:coast\"}]",
				"iron_sword[enchantments={\"minecraft:sharpness\":2}]", "iron_pickaxe", "diamond_helmet[damage=10]", "shears", "iron_axe[enchantments={\"minecraft:efficiency\":3}]",
				"leather_chestplate", "iron_helmet[trim={material:\"minecraft:iron\",pattern:\"minecraft:sentry\"}]", "netherite_pickaxe", "diamond_boots",
				"iron_chestplate", "bow[enchantments={\"minecraft:power\":5}]", "golden_sword"};
		for (int i = 0; i < gear.length; i++) {
			server.runCommand("item replace entity @a inventory." + i + " with minecraft:" + gear[i]);
		}
		context.waitFor(client -> !client.player.getInventory().getItem(35).isEmpty(), TIMEOUT_TICKS);
		for (SortMode mode : List.of(SortMode.TYPE, SortMode.VALUE, SortMode.COUNT)) {
			if (mode == SortMode.VALUE) {
				// A server undoing clicks while a stack is on the cursor: sorting puts it down and goes on to the end.
				context.runOnClient(client -> {
					JuiceClient.CONFIG.sortMode = mode;
					Sorter.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen(), true);
				});
				// At the end of a server tick with a stack on the cursor, the server puts it back and tells the client.
				SORT_UNDOS.set(1);
				while (SORT_UNDOS.get() > 0 && context.computeOnClient(client -> Sorter.isSorting())) {
					context.waitTicks(1);
				}
				check(SORT_UNDOS.get() == 0, "The server should have undone a click");
				context.waitFor(client -> !Sorter.isSorting(), TIMEOUT_TICKS * 4);
				context.waitTicks(5);
				check(context.computeOnClient(client -> client.player.containerMenu.getCarried().isEmpty()
						&& java.util.stream.IntStream.range(9, 36).noneMatch(slot -> client.player.getInventory().getItem(slot).isEmpty())),
						"After undone clicks, every piece of gear should be back in the inventory");
			} else {
				sortChest(context, mode, true);
			}
			String unsorted = context.computeOnClient(client -> {
				List<ItemStack> now = new ArrayList<>();
				for (int slot = 9; slot < 36; slot++) {
					now.add(client.player.getInventory().getItem(slot));
				}
				List<ItemStack> wanted = new ArrayList<>(now);
				wanted.sort(Sorter.order(mode, now));
				for (int i = 0; i < now.size(); i++) {
					if (!ItemStack.matches(now.get(i), wanted.get(i))) {
						return "slot " + (i + 9) + " has " + now.get(i) + " " + now.get(i).getComponentsPatch() + ", wanted " + wanted.get(i) + " " + wanted.get(i).getComponentsPatch();
					}
				}
				return null;
			});
			check(unsorted == null, "A full inventory of gear should sort right through by " + mode + ": " + unsorted);
		}

		context.runOnClient(client -> {
			JuiceClient.CONFIG.sortMode = SortMode.TYPE;
			client.player.closeContainer();
		});
		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	/** Settings can be opened before any world, when items have no data components to make stacks from yet. */
	private static void testPutAllItemsFromTitleScreen(ClientGameTestContext context) {
		context.setScreen(() -> new PutAllItemsScreen(null));
		context.setScreen(() -> new com.juiceclient.NameTagEntitiesScreen(null));
		context.setScreen(() -> new com.juiceclient.NameTagBlocksScreen(null));
		// Before any world has loaded, as when opened through Mod Menu: these lists used to fail on mobs' spawn eggs.
		context.setScreen(() -> new JuiceClientMobsScreen(null));
		check(context.computeOnClient(client -> client.gui.screen() instanceof JuiceClientMobsScreen), "Mobs to Highlight should open from the title screen");
		context.setScreen(() -> new MobTracerScreen(null));
		check(context.computeOnClient(client -> client.gui.screen() instanceof MobTracerScreen), "Traced Mobs should open from the title screen");
		check(context.computeOnClient(client -> JuiceClientMobsScreen.mobTypes().contains(EntityTypes.VILLAGER)
				&& JuiceClientMobsScreen.mobTypes().contains(EntityTypes.IRON_GOLEM) && !JuiceClientMobsScreen.mobTypes().contains(EntityTypes.ARROW)),
				"Mobs with spawn eggs in the misc category should be listed, and other entities not");
		context.setScreen(() -> new HotbarFillScreen(null));
		check(context.computeOnClient(client -> client.gui.screen() instanceof HotbarFillScreen), "Hotbar Slots should open from the title screen");
		context.setScreen(() -> new PutAllItemsScreen(null));
		check(context.computeOnClient(client -> client.gui.screen() instanceof PutAllItemsScreen), "The Put All item list should open from the title screen");
		context.setScreen(() -> null);
	}

	/** The buttons beside the search box set every row it found, and nothing else. */
	private static void testSetAllFound(ClientGameTestContext context) {
		List<net.minecraft.world.item.Item> stairs = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream()
				.filter(item -> Component.translatable(item.getDescriptionId()).getString().toLowerCase(java.util.Locale.ROOT).contains("stairs")).toList();
		check(stairs.size() > 20, "There should be many stairs, not " + stairs.size());
		context.runOnClient(client -> {
			JuiceClient.CONFIG.clearAutoDropItems();
			JuiceClient.CONFIG.setAutoDropMode(Items.DIRT, AutoDropMode.DROP);
		});
		context.setScreen(() -> com.juiceclient.ItemListScreen.autoDrop(null));
		context.waitTicks(2);
		check(context.computeOnClient(client -> setAllButtons(client).size() == 4 && setAllButtons(client).stream().noneMatch(button -> button.active)),
				"Before a search, the All buttons should be there but not clickable");
		context.getInput().typeChars("stairs");
		context.waitTicks(2);
		clickSetAll(context, 3);
		context.takeScreenshot("juiceclient_set_all");
		check(stairs.stream().allMatch(item -> JuiceClient.CONFIG.autoDropMode(item) == AutoDropMode.DROP), "All: Drop should list every kind of stairs");
		check((JuiceClient.CONFIG.autoDropMode(Items.DIRT) == AutoDropMode.DROP) && !(JuiceClient.CONFIG.autoDropMode(Items.STONE) == AutoDropMode.DROP), "All: Drop should leave items the search didn't find");
		clickSetAll(context, 1);
		check(stairs.stream().allMatch(item -> JuiceClient.CONFIG.autoDropMode(item) == AutoDropMode.KEEP_1_STACK), "All: Keep 1 Stack should set every kind of stairs");
		context.takeScreenshot("juiceclient_set_all_keep_stack");
		clickSetAll(context, 2);
		check(stairs.stream().allMatch(item -> JuiceClient.CONFIG.autoDropMode(item) == AutoDropMode.KEEP_2_STACKS), "All: Keep 2 Stacks should set every kind of stairs");
		clickSetAll(context, 0);
		check(stairs.stream().allMatch(item -> JuiceClient.CONFIG.autoDropMode(item) == AutoDropMode.KEEP), "All: Keep should take every kind of stairs off the list");
		check((JuiceClient.CONFIG.autoDropMode(Items.DIRT) == AutoDropMode.DROP), "All: Keep should leave items the search didn't find");
		context.getInput().typeChars("zzz");
		context.waitTicks(2);
		check(context.computeOnClient(client -> setAllButtons(client).stream().noneMatch(button -> button.active)), "With nothing found, the All buttons shouldn't be clickable");

		// The list with three choices, and one with long labels, which have to fit.
		context.setScreen(() -> new com.juiceclient.SortPriorityScreen(null));
		context.getInput().typeChars("stairs");
		context.waitTicks(2);
		check(context.computeOnClient(client -> setAllButtons(client).size() == com.juiceclient.SortPriority.values().length), "Sort priorities should have an All button each");
		context.takeScreenshot("juiceclient_set_all_sort");
		context.setScreen(() -> new JuiceClientMobsScreen(null));
		context.getInput().typeChars("zombie");
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_set_all_mobs");
		check(context.computeOnClient(client -> setAllButtons(client).stream().allMatch(button -> button.getX() >= 0 && button.getRight() <= client.gui.screen().width)),
				"The All buttons should fit on the screen");
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.clearAutoDropItems();
			JuiceClient.CONFIG.save();
		});
	}

	private static List<net.minecraft.client.gui.components.Button> setAllButtons(net.minecraft.client.Minecraft client) {
		return client.gui.screen().children().stream()
				.filter(child -> child instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().startsWith("All: "))
				.map(child -> (net.minecraft.client.gui.components.Button) child).toList();
	}

	private static void clickSetAll(ClientGameTestContext context, int index) {
		double[] at = context.computeOnClient(client -> {
			var button = setAllButtons(client).get(index);
			double scale = client.getWindow().getGuiScale();
			return new double[] {(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		// Back in the search box, for typing more.
		context.runOnClient(client -> client.gui.screen().children().stream()
				.filter(child -> child instanceof net.minecraft.client.gui.components.EditBox).findFirst().ifPresent(client.gui.screen()::setFocused));
	}

	private static void openChest(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.openMenu((net.minecraft.world.MenuProvider) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8)));
		});
		context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, TIMEOUT_TICKS);
		context.waitTicks(2);
	}

	private static void testNameTags(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.nameTags && JuiceClient.CONFIG.nameTagEntities().isEmpty()
				&& JuiceClient.CONFIG.nameTagBlocks().isEmpty()), "Name tags should start on, with nothing chosen");
		server.runCommand("tp @a 8.5 100 8.5 -90 10");
		server.runCommand("setblock 12 99 8 minecraft:barrier");
		server.runCommand("setblock 12 99 11 minecraft:barrier");
		server.runCommand("summon minecraft:acacia_boat 12.5 100 8.5");
		server.runCommand("setblock 12 100 11 minecraft:chest");
		context.waitTicks(10);

		// Nothing chosen, nothing tagged.
		check(context.computeOnClient(client -> JuiceClient.NAME_TAGS.tags(client.level, JuiceClient.CONFIG, client.player.getEyePosition(), 1F).isEmpty()),
				"Nothing should be tagged before anything is chosen");

		// The acacia boat and the chest get tags with their names.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setNameTagged(net.minecraft.world.entity.EntityTypes.ACACIA_BOAT, true);
			JuiceClient.CONFIG.setNameTagBlock(Blocks.CHEST, true);
			JuiceClient.NAME_TAGS.rescanSoon();
		});
		context.waitTicks(5);
		List<String> labels = context.computeOnClient(client -> JuiceClient.NAME_TAGS.tags(client.level, JuiceClient.CONFIG, client.player.getEyePosition(), 1F)
				.stream().map(tag -> tag.label()).toList());
		check(labels.contains("Acacia Boat") && labels.contains("Chest") && labels.size() == 2, "The boat and the chest should be tagged, not: " + labels);
		context.takeScreenshot("juiceclient_name_tags");

		// Out of range, no tags.
		context.runOnClient(client -> JuiceClient.CONFIG.nameTagRange = JuiceClientConfig.MIN_NAME_TAG_RANGE);
		server.runCommand("tp @a 30.5 100 8.5 -90 10");
		context.waitTicks(15);
		check(context.computeOnClient(client -> JuiceClient.NAME_TAGS.tags(client.level, JuiceClient.CONFIG, client.player.getEyePosition(), 1F).isEmpty()),
				"Nothing should be tagged out of range");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.nameTagRange = 32;
			JuiceClient.CONFIG.clearNameTagEntities();
			JuiceClient.CONFIG.clearNameTagBlocks();
		});
		server.runCommand("kill @e[type=minecraft:acacia_boat]");
		server.runCommand("setblock 12 100 11 minecraft:air");
		server.runCommand("setblock 12 99 8 minecraft:air");
		server.runCommand("setblock 12 99 11 minecraft:air");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testAutoTotem(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoTotem && JuiceClient.CONFIG.autoTotemDelay == 5), "Auto totem should start on, after a quarter second");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		// The inventory way, as before: no spare totem is brought into the hotbar here, so the totems stay where they are.
		context.runOnClient(client -> { JuiceClient.CONFIG.autoTotemDelay = 20; JuiceClient.CONFIG.autoTotemHotbar = false; });

		// A shield in the offhand stays there, with two totems waiting in the main inventory.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a inventory.5 with minecraft:totem_of_undying");
		server.runCommand("item replace entity @a inventory.20 with minecraft:totem_of_undying");
		context.waitTicks(40);
		check(context.computeOnClient(client -> client.player.getOffhandItem().is(Items.SHIELD)), "A shield in the offhand shouldn't be swapped for a totem");

		// Taking the shield out: after the wait, a totem goes in, and the inventory is closed after.
		int totemCloses = context.computeOnClient(client -> com.juiceclient.InventoryClicks.closesSent());
		server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getOffhandItem().isEmpty()), "The totem shouldn't go in before the wait");
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			var inventory = player.getInventory();
			return player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && inventory.getItem(14).isEmpty()
					&& inventory.getItem(29).is(Items.TOTEM_OF_UNDYING) && inventory.getItem(0).is(Items.IRON_SWORD);
		}), "On the server, the totem should be in the offhand and the sword kept");
		check(context.computeOnClient(client -> com.juiceclient.InventoryClicks.closesSent()) == totemCloses + 1, "The inventory should be closed after a totem goes in");

		// It pops, and after the wait the second one goes in.
		server.runCommand("damage @p 100 minecraft:generic");
		context.waitFor(client -> !client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.isAlive()), "The totem should have saved the player");
		context.waitTicks(10);
		check(context.computeOnClient(client -> !client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)), "The next totem shouldn't go in before the wait");
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getOffhandItem().is(Items.TOTEM_OF_UNDYING)),
				"The server should have the second totem in the offhand");

		// The last one pops, and with none left it says so.
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5");
		context.waitTicks(5);
		server.runCommand("damage @p 100 minecraft:generic");
		context.waitFor(client -> !client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), TIMEOUT_TICKS);
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.getOffhandItem().isEmpty() && client.player.isAlive()), "With no totems left, the offhand should stay empty");

		// Low on health, a totem replaces even a shield, without the wait.
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5");
		context.waitTicks(5);
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoTotemHealth == 4), "Low health swap should start at 4 hearts");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		server.runCommand("item replace entity @a inventory.5 with minecraft:totem_of_undying");
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.getOffhandItem().is(Items.SHIELD)), "At full health the shield should stay");
		server.runCommand("damage @p 14 minecraft:generic");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)), "Low on health, a totem should replace the shield at once");
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && player.getInventory().getItem(14).is(Items.SHIELD);
		}), "On the server, the totem should be in the offhand and the shield where the totem was");
		check(context.computeOnClient(client -> AutoTotem.isShieldOut()), "The shield should be waiting to go back");

		// The server undoing the swap, as one turned down mid-meal shows once the meal ends: the totem goes back in.
		// Healed above the low mark first, so only the undoing brings the totem back.
		server.runCommand("effect give @a minecraft:instant_health 1 0");
		context.waitFor(client -> !AutoTotem.isLowHealth(client.player, JuiceClient.CONFIG), TIMEOUT_TICKS);
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		server.runCommand("item replace entity @a inventory.5 with minecraft:totem_of_undying");
		context.waitFor(client -> client.player.getOffhandItem().is(Items.SHIELD), TIMEOUT_TICKS);
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> AutoTotem.isShieldOut() && !AutoTotem.isLowHealth(client.player, JuiceClient.CONFIG)),
				"After the server undid the swap, the totem should be back in with the shield still waiting");
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && player.getInventory().getItem(14).is(Items.SHIELD);
		}), "On the server, the totem should be back in the offhand");

		// Healed, but not yet full on food: the totem stays, even past the 15 seconds.
		server.runOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			player.getFoodData().setFoodLevel(15);
			player.getFoodData().setSaturation(0F);
		});
		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5");
		context.waitTicks(AutoTotem.SHIELD_BACK_TICKS + 20);
		check(context.computeOnClient(client -> client.player.getHealth() >= client.player.getMaxHealth()
				&& client.player.getFoodData().getFoodLevel() < 20 && client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)),
				"Without full hunger the totem should stay");

		// Full on food too: the shield goes back, and the totem where the shield was.
		server.runCommand("effect give @a minecraft:saturation 1 20");
		context.waitFor(client -> client.player.getOffhandItem().is(Items.SHIELD), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> !AutoTotem.isShieldOut()), "Nothing should be waiting once the shield is back");
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getOffhandItem().is(Items.SHIELD) && player.getInventory().getItem(14).is(Items.TOTEM_OF_UNDYING);
		}), "On the server, the shield should be back in the offhand");

		// The server undoing putting the shield back: it's put back again.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		server.runCommand("item replace entity @a inventory.5 with minecraft:shield");
		context.waitFor(client -> client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), TIMEOUT_TICKS);
		context.waitFor(client -> client.player.getOffhandItem().is(Items.SHIELD), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			return player.getOffhandItem().is(Items.SHIELD) && player.getInventory().getItem(14).is(Items.TOTEM_OF_UNDYING);
		}), "On the server, the shield should be back in the offhand after the server undid it");
		context.waitTicks(AutoTotem.BACK_CHECK_TICKS + 5);

		// A totem put in by hand, with a shield in the inventory, isn't waiting to be swapped back.
		server.runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
		server.runCommand("item replace entity @a inventory.5 with minecraft:shield");
		context.waitTicks(10);
		check(context.computeOnClient(client -> !AutoTotem.isShieldOut() && client.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)),
				"A totem put in by hand should stay");

		server.runCommand("effect clear @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5");
		// Back to full food too, so that later tests can count on natural healing.
		server.runCommand("effect give @a minecraft:saturation 1 20");
		context.runOnClient(client -> { JuiceClient.CONFIG.autoTotemDelay = 5; JuiceClient.CONFIG.autoTotemHotbar = true; });
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	/** A button with this label anywhere in the screen, such as in its list. */
	private static net.minecraft.client.gui.components.Button findListButton(net.minecraft.client.gui.screens.Screen screen, String label) {
		java.util.ArrayDeque<net.minecraft.client.gui.components.events.GuiEventListener> queue = new java.util.ArrayDeque<>(screen.children());

		while (!queue.isEmpty()) {
			var child = queue.poll();

			if (child instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().equals(label)) {
				return button;
			}

			if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container) {
				queue.addAll(container.children());
			}
		}

		throw new AssertionError("No button " + label);
	}

	/** Presses a button inside the open screen's list, which the test context's own clicking doesn't reach. */
	private static void pressListButton(ClientGameTestContext context, String label) {
		boolean pressed = context.computeOnClient(client -> {
			java.util.ArrayDeque<net.minecraft.client.gui.components.events.GuiEventListener> queue = new java.util.ArrayDeque<>(client.gui.screen().children());

			while (!queue.isEmpty()) {
				var child = queue.poll();

				if (child instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().equals(label)) {
					button.onPress(new net.minecraft.client.input.KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
					return true;
				}

				if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container) {
					queue.addAll(container.children());
				}
			}

			return false;
		});
		check(pressed, "No button labelled " + label);
	}

	private static int hotbarSlotOf(net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.item.Item item) {
		for (int slot = 0; slot < 9; slot++) {
			if (inventory.getItem(slot).is(item)) {
				return slot;
			}
		}

		return -1;
	}

	private static void testFoodResupply(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoEatResupply), "Food resupply should start on");
		// Auto Gap would bring golden apples down ahead of time; this is about food.
		context.runOnClient(client -> JuiceClient.CONFIG.autoGap = false);
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");

		// Food in the hotbar: nothing moves.
		server.runCommand("item replace entity @a hotbar.3 with minecraft:bread");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:stone");
		server.runCommand("item replace entity @a inventory.10 with minecraft:cooked_beef 5");
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(19).is(Items.COOKED_BEEF)), "Nothing should move while the hotbar has food");

		int closes = context.computeOnClient(client -> com.juiceclient.InventoryClicks.closesSent());
		// Out of food in the hotbar: the best food, ahead of the golden apple, goes into an empty hotbar slot (the one last
		// eaten from if that's empty, which an earlier test may have set).
		server.runCommand("item replace entity @a hotbar.3 with minecraft:air");
		server.runCommand("item replace entity @a inventory.2 with minecraft:golden_apple");
		server.runCommand("item replace entity @a inventory.20 with minecraft:bread 3");
		context.waitFor(client -> hotbarSlotOf(client.player.getInventory(), Items.COOKED_BEEF) >= 0, TIMEOUT_TICKS);
		int beefSlot = context.computeOnClient(client -> hotbarSlotOf(client.player.getInventory(), Items.COOKED_BEEF));
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> {
			var inventory = minecraftServer.getPlayerList().getPlayers().getFirst().getInventory();
			return inventory.getItem(beefSlot).is(Items.COOKED_BEEF) && inventory.getItem(beefSlot).getCount() == 5 && inventory.getItem(19).isEmpty()
					&& inventory.getItem(0).is(Items.STONE) && inventory.getItem(11).is(Items.GOLDEN_APPLE) && inventory.getItem(29).is(Items.BREAD);
		}), "On the server, the steak should be in the hotbar and the rest left alone");
		// The move is followed by closing the inventory, as anticheats expect.
		check(context.computeOnClient(client -> com.juiceclient.InventoryClicks.closesSent()) == closes + 1, "The inventory should be closed after moving food");

		// Turned off, nothing moves.
		context.runOnClient(client -> JuiceClient.CONFIG.autoEatResupply = false);
		server.runCommand("item replace entity @a hotbar." + beefSlot + " with minecraft:air");
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(29).is(Items.BREAD)), "Food shouldn't move while resupply is off");
		context.runOnClient(client -> JuiceClient.CONFIG.autoEatResupply = true);

		// With only golden apples left, the plain one comes down first, and the enchanted one stays put.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a inventory.4 with minecraft:enchanted_golden_apple");
		server.runCommand("item replace entity @a inventory.8 with minecraft:golden_apple 2");
		context.waitFor(client -> hotbarSlotOf(client.player.getInventory(), Items.GOLDEN_APPLE) >= 0, TIMEOUT_TICKS);
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(13).is(Items.ENCHANTED_GOLDEN_APPLE)
				&& hotbarSlotOf(client.player.getInventory(), Items.ENCHANTED_GOLDEN_APPLE) < 0), "The enchanted golden apple should wait while there's other food");

		// Once nothing else is left, the enchanted one comes down too, and only once.
		int appleSlot = context.computeOnClient(client -> hotbarSlotOf(client.player.getInventory(), Items.GOLDEN_APPLE));
		server.runCommand("item replace entity @a hotbar." + appleSlot + " with minecraft:air");
		server.runCommand("item replace entity @a inventory.20 with minecraft:enchanted_golden_apple");
		context.waitFor(client -> hotbarSlotOf(client.player.getInventory(), Items.ENCHANTED_GOLDEN_APPLE) >= 0, TIMEOUT_TICKS);
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.ENCHANTED_GOLDEN_APPLE) == 2
				&& (client.player.getInventory().getItem(13).is(Items.ENCHANTED_GOLDEN_APPLE) || client.player.getInventory().getItem(29).is(Items.ENCHANTED_GOLDEN_APPLE))),
				"Only one enchanted golden apple should come down");

		// A golden apple in the hotbar, as Auto Gap keeps one, doesn't stop other food coming down, but not while running.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:golden_apple");
		server.runCommand("fill 8 99 8 30 99 8 minecraft:barrier");
		context.waitTicks(5);

		// Already running when the bread turns up.
		for (int tick = 0; tick < 30; tick++) {
			context.runOnClient(client -> client.player.setDeltaMovement(0.2, client.player.getDeltaMovement().y, 0));
			context.waitTicks(1);

			if (tick == 3) {
				server.runCommand("item replace entity @a inventory.6 with minecraft:bread 4");
			}
		}

		check(context.computeOnClient(client -> client.player.getInventory().getItem(15).is(Items.BREAD)), "Food shouldn't be moved while running");
		context.waitFor(client -> hotbarSlotOf(client.player.getInventory(), Items.BREAD) >= 0, TIMEOUT_TICKS);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(2).is(Items.GOLDEN_APPLE)), "The golden apple should stay");
		server.runCommand("fill 9 99 8 30 99 8 minecraft:air");
		context.runOnClient(client -> JuiceClient.CONFIG.autoGap = true);

		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testSettingsTransfer(ClientGameTestContext context) {
		// Exported as they are now, then changed, then imported back.
		int oldPriority = context.computeOnClient(client -> JuiceClient.CONFIG.rules.getFirst().priority);
		java.nio.file.Path file = context.computeOnClient(client -> {
			JuiceClient.CONFIG.autoTotemHealth = 6;
			JuiceClient.CONFIG.nameTagRange = 40;
			JuiceClient.CONFIG.rules.getFirst().priority = 9;
			JuiceClient.CONFIG.markRulesChanged();
			com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.tools").setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_K));
			KeyMapping.resetMapping();

			try {
				return SettingsTransfer.export();
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
		});
		check(context.computeOnClient(client -> SettingsTransfer.exports().contains(file)), "The export should be listed");
		String firstRule = context.computeOnClient(client -> JuiceClient.CONFIG.rules.getFirst().name);
		int ruleCount = context.computeOnClient(client -> JuiceClient.CONFIG.rules.size());

		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoTotemHealth = 2;
			JuiceClient.CONFIG.nameTagRange = 16;
			JuiceClient.CONFIG.rules.clear();
			JuiceClient.CONFIG.markRulesChanged();
			com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.tools").setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
		});

		// Through the screen, as a player would.
		context.setScreen(() -> new JuiceClientModMenu().getModConfigScreenFactory().create(null));
		context.waitTicks(2);
		pressListButton(context, "Import Settings...");
		context.waitTicks(2);
		context.takeScreenshot("juiceclient_import");
		pressListButton(context, file.getFileName().toString().replace(".properties", ""));
		context.waitFor(client -> client.gui.screen() instanceof com.juiceclient.JuiceClientConfigScreen, TIMEOUT_TICKS);
		context.setScreen(() -> null);

		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoTotemHealth == 6 && JuiceClient.CONFIG.nameTagRange == 40),
				"Imported settings should be back");
		check(context.computeOnClient(client -> JuiceClient.CONFIG.rules.size() == ruleCount
				&& JuiceClient.CONFIG.rules.getFirst().name.equals(firstRule) && JuiceClient.CONFIG.rules.getFirst().priority == 9),
				"Imported rules should be back");
		check(context.computeOnClient(client -> com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.tools").saveString().equals("key.keyboard.k")),
				"Imported keys should be back");
		// The settings before the import were kept too, and the saved file has the imported ones.
		check(context.computeOnClient(client -> SettingsTransfer.exports().stream().anyMatch(path -> path.getFileName().toString().startsWith("before-import_"))),
				"Settings before an import should be saved");
		check(context.computeOnClient(client -> JuiceClientConfig.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()).autoTotemHealth == 6),
				"The imported settings should be saved");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoTotemHealth = 4;
			JuiceClient.CONFIG.nameTagRange = 32;
			JuiceClient.CONFIG.rules.getFirst().priority = oldPriority;
			JuiceClient.CONFIG.markRulesChanged();
			JuiceClient.applyRuleChanges();
			com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.tools").setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
		});
	}

	/** Hits an entity of this type as the player would, and returns the slot selected for the hit. */
	private static int hitTagged(ClientGameTestContext context, net.minecraft.world.entity.EntityType<?> type) {
		return context.computeOnClient(client -> {
			Entity target = java.util.stream.StreamSupport.stream(client.level.entitiesForRendering().spliterator(), false)
					.filter(entity -> entity.getType() == type)
					.findFirst()
					.orElseThrow();
			client.gameMode.attack(client.player, target);
			client.player.resetAttackStrengthTicker();
			return client.player.getInventory().getSelectedSlot();
		});
	}

	private static void testAutoWeapon(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoWeapon && JuiceClient.CONFIG.autoWeaponReturn == 60), "Auto weapon should start on, switching back after 3 seconds");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:torch");
		server.runCommand("item replace entity @a hotbar.1 with minecraft:netherite_axe");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:diamond_sword");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:iron_sword[enchantments={\"minecraft:sharpness\":5}]");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:golden_sword[enchantments={\"minecraft:smite\":5}]");
		server.runCommand("item replace entity @a hotbar.5 with minecraft:mace");
		server.runCommand("summon minecraft:cow 10.5 100 8.5 {NoAI:1b,NoGravity:1b,Invulnerable:1b,Tags:[\"weapon_cow\"]}");
		server.runCommand("summon minecraft:zombie 10.5 100 9.5 {NoAI:1b,NoGravity:1b,Invulnerable:1b,Tags:[\"weapon_zombie\"]}");
		server.runCommand("summon minecraft:armor_stand 10.5 100 7.5 {NoGravity:1b,Tags:[\"weapon_stand\"]}");
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			JuiceClient.CONFIG.autoWeaponReturn = 20;
		});
		context.waitTicks(10);

		// The best sword: Sharpness V iron beats plain diamond, and the netherite axe loses to any sword.
		check(hitTagged(context, net.minecraft.world.entity.EntityTypes.COW) == 3, "A cow should be hit with the Sharpness sword");
		// Against the undead, Smite counts.
		check(hitTagged(context, net.minecraft.world.entity.EntityTypes.ZOMBIE) == 4, "A zombie should be hit with the Smite sword");
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().getSelectedSlot() == 4),
				"The server should have the sword selected");

		// After a second without hitting, the torch is back.
		context.waitFor(client -> client.player.getInventory().getSelectedSlot() == 0, TIMEOUT_TICKS);

		// An armor stand isn't a fight, and a mace in hand is kept.
		check(hitTagged(context, net.minecraft.world.entity.EntityTypes.ARMOR_STAND) == 0, "Hitting an armor stand shouldn't switch");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(5));
		check(hitTagged(context, net.minecraft.world.entity.EntityTypes.COW) == 5, "A mace in hand should be kept");

		// With no sword, the axe.
		server.runCommand("item replace entity @a hotbar.2 with minecraft:air");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:air");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:air");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);
		check(hitTagged(context, net.minecraft.world.entity.EntityTypes.COW) == 1, "With no sword the axe should be used");

		// Turned off, nothing switches.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoWeapon = false;
			client.player.getInventory().setSelectedSlot(0);
		});
		check(hitTagged(context, net.minecraft.world.entity.EntityTypes.COW) == 0, "Auto weapon shouldn't switch while off");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoWeapon = true;
			JuiceClient.CONFIG.autoWeaponReturn = 60;
		});
		server.runCommand("kill @e[tag=weapon_cow]");
		server.runCommand("kill @e[tag=weapon_zombie]");
		server.runCommand("kill @e[tag=weapon_stand]");
		// Their drops would be picked up later, and raw beef counts as food in the hotbar.
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testAutoArmor(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoArmor), "Auto armor should start on");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");

		// Head: Protection IV diamond beats bare netherite, which beats the leather being worn and the iron.
		server.runCommand("item replace entity @a armor.head with minecraft:leather_helmet");
		server.runCommand("item replace entity @a inventory.0 with minecraft:iron_helmet");
		server.runCommand("item replace entity @a inventory.1 with minecraft:netherite_helmet");
		server.runCommand("item replace entity @a inventory.2 with minecraft:diamond_helmet[enchantments={\"minecraft:protection\":4}]");
		// Chest: while an elytra is worn, no chestplate goes on.
		server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
		server.runCommand("item replace entity @a inventory.3 with minecraft:diamond_chestplate");
		// Legs: from the hotbar into an empty slot.
		server.runCommand("item replace entity @a hotbar.4 with minecraft:iron_leggings");
		// Feet: Curse of Binding is never put on, so the worse leather boots are.
		server.runCommand("item replace entity @a inventory.5 with minecraft:diamond_boots[enchantments={\"minecraft:binding_curse\":1}]");
		server.runCommand("item replace entity @a inventory.6 with minecraft:leather_boots");

		int armorCloses = context.computeOnClient(client -> com.juiceclient.InventoryClicks.closesSent());
		// Not instant: the first piece waits half a second, and each after it another half second.
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET)), "The first piece shouldn't go on straight away");
		context.waitFor(client -> client.player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()), "The next piece shouldn't follow straight away");
		context.waitFor(client -> client.player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET)
				&& client.player.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS)
				&& client.player.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS), TIMEOUT_TICKS);
		context.waitTicks(20);
		check(server.computeOnServer(minecraftServer -> {
			var player = minecraftServer.getPlayerList().getPlayers().getFirst();
			var inventory = player.getInventory();
			return player.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET)
					&& player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)
					&& player.getItemBySlot(EquipmentSlot.LEGS).is(Items.IRON_LEGGINGS)
					&& player.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS)
					&& inventory.countItem(Items.LEATHER_HELMET) == 1 && inventory.countItem(Items.NETHERITE_HELMET) == 1
					&& inventory.countItem(Items.IRON_HELMET) == 1 && inventory.countItem(Items.DIAMOND_CHESTPLATE) == 1
					&& inventory.countItem(Items.DIAMOND_BOOTS) == 1 && inventory.getItem(4).isEmpty();
		}), "On the server, the best armor should be worn, the elytra kept and everything else still in the inventory");
		check(context.computeOnClient(client -> com.juiceclient.InventoryClicks.closesSent()) == armorCloses + 3, "The inventory should be closed after each piece");

		// Taking the elytra off lets the chestplate go on.
		server.runCommand("item replace entity @a armor.chest with minecraft:air");
		context.waitFor(client -> client.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), TIMEOUT_TICKS);

		// Turned off, nothing changes.
		context.runOnClient(client -> JuiceClient.CONFIG.autoArmor = false);
		server.runCommand("item replace entity @a armor.legs with minecraft:air");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:iron_leggings");
		context.waitTicks(20);
		check(context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()), "Auto armor shouldn't act while off");
		context.runOnClient(client -> JuiceClient.CONFIG.autoArmor = true);

		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testAutoDrop(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.autoDrop && !JuiceClient.CONFIG.hasAutoDropItems()), "Auto drop should start on with nothing listed");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a armor.head with minecraft:leather_helmet");
		context.waitTicks(5);

		// Nothing listed, nothing dropped.
		server.runCommand("give @a minecraft:cobblestone 20");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 20), "Nothing should be dropped with an empty list");

		// Listed items go, in the hotbar, the inventory and the offhand, and as soon as more are picked up.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setAutoDropMode(Items.COBBLESTONE, AutoDropMode.DROP);
			JuiceClient.CONFIG.setAutoDropMode(Items.LEATHER_HELMET, AutoDropMode.DROP);
		});
		server.runCommand("give @a minecraft:dirt 5");
		server.runCommand("item replace entity @a inventory.10 with minecraft:cobblestone 64");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:cobblestone 3");
		// Half a second before each stack goes.
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 20 + 64 + 3), "Nothing should be dropped straight away");
		context.waitFor(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 0 && client.player.getOffhandItem().isEmpty(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().countItem(Items.COBBLESTONE)) == 0,
				"The server should have the cobblestone dropped");
		int dropped = server.computeOnServer(minecraftServer -> minecraftServer.overworld()
				.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, new net.minecraft.world.phys.AABB(-8, 90, -8, 30, 110, 30), item -> item.getItem().is(Items.COBBLESTONE))
				.stream().mapToInt(item -> item.getItem().getCount()).sum());
		check(dropped == 20 + 64 + 3, "All the cobblestone should be on the ground: " + dropped);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.DIRT) == 5 && client.player.getInventory().getItem(0).is(Items.IRON_SWORD)),
				"Items not listed should stay");
		check(context.computeOnClient(client -> client.player.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET)), "Worn armor should stay, even when listed");

		// Not while a screen is open.
		context.runOnClient(client -> client.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		server.runCommand("give @a minecraft:cobblestone 4");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 4), "Nothing should be dropped while a screen is open");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitFor(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 0, TIMEOUT_TICKS);
		// The server too, so that more given next doesn't join a stack it's still about to drop.
		context.waitTicks(5);
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().countItem(Items.COBBLESTONE)) == 0,
				"The server should have dropped the cobblestone after the screen closed");

		// Not while moving: only once standing still for half a second.
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("give @a minecraft:cobblestone 4");
		context.waitFor(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 4, TIMEOUT_TICKS);

		for (int i = 0; i < 15; i++) {
			context.runOnClient(client -> client.player.setDeltaMovement(0.03, 0, 0));
			context.waitTicks(1);
		}

		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 4), "Nothing should be dropped while moving");
		context.waitFor(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 0, TIMEOUT_TICKS);
		context.waitTicks(5);
		server.runCommand("tp @a 8.5 100 8.5 -90 0");

		// Turned off, listed items stay.
		context.runOnClient(client -> JuiceClient.CONFIG.autoDrop = false);
		server.runCommand("give @a minecraft:cobblestone 4");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.player.getInventory().countItem(Items.COBBLESTONE) == 4), "Auto drop shouldn't act while off");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.autoDrop = true;
			JuiceClient.CONFIG.clearAutoDropItems();
		});
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		context.waitTicks(5);
	}

	/** Items set to Keep 1 Stack: only what's over a full stack goes, and Take All takes no more than the stack. */
	private static void testAutoDropKeepStack(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		context.waitTicks(5);
		context.runOnClient(client -> {
			JuiceClient.CONFIG.clearAutoDropItems();

			for (var item : List.of(Items.DEEPSLATE, Items.OAK_BOAT, Items.IRON_PICKAXE, Items.SHULKER_BOX, Items.POTION)) {
				JuiceClient.CONFIG.setAutoDropMode(item, AutoDropMode.KEEP_1_STACK);
			}
		});
		int wait = AutoDrop.DROP_DELAY_TICKS * 4 + 10;

		// No full stack yet, so nothing goes.
		server.runCommand("item replace entity @a inventory.0 with minecraft:deepslate 40");
		server.runCommand("item replace entity @a inventory.5 with minecraft:deepslate 30");
		context.waitTicks(wait);
		check(serverCount(server, Items.DEEPSLATE) == 70, "Nothing should go without a full stack: " + serverCount(server, Items.DEEPSLATE));

		// One full: the rest goes, and so does more that's picked up.
		server.runCommand("item replace entity @a inventory.5 with minecraft:deepslate 64");
		context.waitTicks(wait);
		check(serverCount(server, Items.DEEPSLATE) == 64, "Only the full stack should stay: " + serverCount(server, Items.DEEPSLATE));
		server.runCommand("give @a minecraft:deepslate 5");
		context.waitTicks(wait);
		check(serverCount(server, Items.DEEPSLATE) == 64, "Extra deepslate should go: " + serverCount(server, Items.DEEPSLATE));
		check(context.computeOnClient(client -> client.player.getInventory().getItem(14).getCount() == 64), "The full stack should be the one that stays");

		// Boats don't stack, so one stays: the hotbar's. Another wood is another item.
		server.runCommand("item replace entity @a inventory.10 with minecraft:oak_boat");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:oak_boat");
		server.runCommand("item replace entity @a inventory.11 with minecraft:oak_boat");
		server.runCommand("item replace entity @a inventory.12 with minecraft:birch_boat");
		// The least worn pickaxe stays, and the enchanted and renamed ones always do.
		server.runCommand("item replace entity @a hotbar.4 with minecraft:iron_pickaxe[damage=100]");
		server.runCommand("item replace entity @a inventory.13 with minecraft:iron_pickaxe[damage=5]");
		server.runCommand("item replace entity @a inventory.14 with minecraft:iron_pickaxe[enchantments={efficiency:1}]");
		server.runCommand("item replace entity @a inventory.15 with minecraft:iron_pickaxe[custom_name='Mine']");
		server.runCommand("item replace entity @a inventory.16 with minecraft:shulker_box");
		server.runCommand("item replace entity @a inventory.17 with minecraft:shulker_box");
		server.runCommand("item replace entity @a inventory.18 with minecraft:potion[potion_contents={potion:healing}]");
		server.runCommand("item replace entity @a inventory.19 with minecraft:potion[potion_contents={potion:fire_resistance}]");
		server.runCommand("item replace entity @a inventory.20 with minecraft:potion[potion_contents={potion:healing},lore=['Worth 5']]");
		context.waitTicks(wait + AutoDrop.DROP_DELAY_TICKS * 2);
		check(serverCount(server, Items.OAK_BOAT) == 1 && serverCount(server, Items.BIRCH_BOAT) == 1, "One boat should stay");
		check(context.computeOnClient(client -> client.player.getInventory().getItem(3).is(Items.OAK_BOAT)), "The boat in the hotbar should be the one that stays");
		check(serverCount(server, Items.IRON_PICKAXE) == 3, "Only the worn pickaxe should go: " + serverCount(server, Items.IRON_PICKAXE));
		check(context.computeOnClient(client -> client.player.getInventory().getItem(4).isEmpty()), "The most worn pickaxe should be the one that goes");
		check(serverCount(server, Items.SHULKER_BOX) == 2, "Shulker boxes should never go as extras");
		check(serverCount(server, Items.POTION) == 2, "One potion of each kind should stay: " + serverCount(server, Items.POTION));

		// Take All fills the stack up and leaves the rest in the chest.
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a inventory.0 with minecraft:deepslate 40");
		server.runCommand("setblock 10 100 8 minecraft:chest");
		server.runCommand("item replace block 10 100 8 container.0 with minecraft:deepslate 64");
		server.runCommand("item replace block 10 100 8 container.1 with minecraft:deepslate 64");
		server.runCommand("item replace block 10 100 8 container.2 with minecraft:oak_boat");
		server.runCommand("item replace block 10 100 8 container.3 with minecraft:oak_boat");
		server.runCommand("item replace block 10 100 8 container.4 with minecraft:diamond 7");
		context.waitTicks(5);
		openChest(context, server);
		context.runOnClient(client -> TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen()));
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(serverCount(server, Items.DEEPSLATE) == 64, "Take All should take up to a stack: " + serverCount(server, Items.DEEPSLATE));
		check(serverCount(server, Items.OAK_BOAT) == 1 && serverCount(server, Items.DIAMOND) == 7, "Take All should take one boat and all the diamonds");
		check(server.computeOnServer(minecraftServer -> ((net.minecraft.world.Container) minecraftServer.overworld().getBlockEntity(new BlockPos(10, 100, 8))).countItem(Items.DEEPSLATE)) == 104,
				"The rest of the deepslate should be in the chest");

		// With two stacks to keep, Take All fills up the second, and only what's over both goes.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setAutoDropMode(Items.DEEPSLATE, AutoDropMode.KEEP_2_STACKS);
			JuiceClient.CONFIG.setAutoDropMode(Items.OAK_BOAT, AutoDropMode.KEEP_2_STACKS);
			TakeAll.start((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen());
		});
		context.waitFor(client -> !TakeAll.isTaking(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(serverCount(server, Items.DEEPSLATE) == 128 && serverCount(server, Items.OAK_BOAT) == 2, "Take All should take up to two stacks: " + serverCount(server, Items.DEEPSLATE));
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(wait);
		check(serverCount(server, Items.DEEPSLATE) == 128 && serverCount(server, Items.OAK_BOAT) == 2, "Two full stacks should stay");
		server.runCommand("give @a minecraft:deepslate 70");
		server.runCommand("give @a minecraft:oak_boat");
		context.waitTicks(wait);
		check(serverCount(server, Items.DEEPSLATE) == 128 && serverCount(server, Items.OAK_BOAT) == 2, "What's over two stacks should go: " + serverCount(server, Items.DEEPSLATE));
		context.runOnClient(client -> JuiceClient.CONFIG.clearAutoDropItems());
		server.runCommand("setblock 10 100 8 minecraft:air");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		context.waitTicks(5);
	}

	private static int serverCount(TestServerContext server, net.minecraft.world.item.Item item) {
		return server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().countItem(item));
	}

	private static void testAntiDrop(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.antiDrop && !JuiceClient.CONFIG.hasAntiDropItems()), "Anti drop should start on with nothing listed");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword");
		server.runCommand("item replace entity @a hotbar.1 with minecraft:dirt 5");
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			JuiceClient.CONFIG.setAntiDropItem(Items.DIAMOND_SWORD, true);
		});
		context.waitTicks(5);

		// The drop key, outside a screen.
		check(!context.computeOnClient(client -> client.player.drop(true)), "The drop key shouldn't throw a protected item");
		// The drop key over the slot in the inventory.
		context.runOnClient(client -> client.gameMode.handleContainerInput(client.player.inventoryMenu.containerId, 36, 1, net.minecraft.world.inventory.ContainerInput.THROW, client.player));
		// Clicking outside the inventory with it on the cursor: it stays on the cursor and goes back.
		check(context.computeOnClient(client -> {
			int id = client.player.inventoryMenu.containerId;
			client.gameMode.handleContainerInput(id, 36, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, client.player);
			client.gameMode.handleContainerInput(id, net.minecraft.world.inventory.AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, client.player);
			boolean kept = client.player.inventoryMenu.getCarried().is(Items.DIAMOND_SWORD);
			client.gameMode.handleContainerInput(id, 36, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, client.player);
			return kept;
		}), "A protected item should stay on the cursor when clicked outside");
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).is(Items.DIAMOND_SWORD)), "The protected sword should still be in the hotbar");
		check(serverCount(server, Items.DIAMOND_SWORD) == 1, "The server should still have the sword");

		// Moving it around the inventory is fine.
		context.runOnClient(client -> client.gameMode.handleContainerInput(client.player.inventoryMenu.containerId, 36, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, client.player));
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(0).isEmpty() && client.player.getInventory().countItem(Items.DIAMOND_SWORD) == 1),
				"A protected item should still move around the inventory");

		// Items not listed still drop.
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(1));
		context.waitTicks(2);
		context.runOnClient(client -> client.player.drop(true));
		context.waitTicks(5);
		check(serverCount(server, Items.DIRT) == 0, "Dirt isn't protected and should drop");

		// Anti drop wins over auto drop.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setAntiDropItem(Items.COBBLESTONE, true);
			JuiceClient.CONFIG.setAutoDropMode(Items.COBBLESTONE, AutoDropMode.DROP);
		});
		server.runCommand("give @a minecraft:cobblestone 8");
		context.waitTicks(AutoDrop.DROP_DELAY_TICKS * 2 + 5);
		check(serverCount(server, Items.COBBLESTONE) == 8, "Auto drop shouldn't throw protected items");

		// Turned off, it drops.
		context.runOnClient(client -> {
			JuiceClient.CONFIG.antiDrop = false;
			JuiceClient.CONFIG.clearAutoDropItems();
		});
		server.runCommand("item replace entity @a hotbar.1 with minecraft:diamond_sword");
		context.waitTicks(5);
		context.runOnClient(client -> client.player.drop(true));
		context.waitTicks(5);
		check(serverCount(server, Items.DIAMOND_SWORD) == 1, "Anti drop shouldn't act while off");

		context.runOnClient(client -> {
			JuiceClient.CONFIG.antiDrop = true;
			JuiceClient.CONFIG.clearAntiDropItems();
		});
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		context.waitTicks(5);
	}

	private static void testQuickUse(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.quickUseAction == QuickUseAction.ENDER_PEARL), "Quick use should start on ender pearls");
		server.runCommand("setblock 8 99 8 minecraft:barrier");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runCommand("item replace entity @a hotbar.0 with minecraft:iron_sword");
		server.runCommand("item replace entity @a hotbar.2 with minecraft:ender_pearl 16");
		server.runCommand("item replace entity @a hotbar.3 with minecraft:potion[potion_contents={potion:\"minecraft:night_vision\"}]");
		server.runCommand("item replace entity @a hotbar.4 with minecraft:enchanted_golden_apple 4");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);

		// The middle mouse button throws a pearl, and the sword is back in hand straight after. Thrown at the feet, so that it
		// can't land somewhere and take the player off their platform.
		server.runCommand("tp @a 8.5 100 8.5 -90 90");
		context.waitTicks(5);
		context.getInput().pressKey(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(2).getCount() == 15), "The middle mouse button should throw an ender pearl");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should be back after the pearl");
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().getSelectedSlot()) == 0, "The server should be back on the sword");

		// Pearls cool down, so a second right after isn't thrown.
		context.getInput().pressKey(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(2).getCount() == 15), "A pearl shouldn't be thrown while cooling down");

		// Some servers put the pearl back in hand right after it's thrown: the sword comes back again.
		context.runOnClient(client -> {
			HeldUse.use(client, 2);
			client.player.getInventory().setSelectedSlot(2);
		});
		context.waitTicks(3);
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should come back when the server puts the pearl back");
		check(server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().getSelectedSlot()) == 0, "The server should end up on the sword");
		context.waitTicks(25);

		// The middle mouse button is Pick Block too: outside creative, Quick Use has it alone, as picking a block would
		// make the server reset the slot in hand mid-drink.
		check(context.computeOnClient(client -> com.juiceclient.QuickUse.takesPickKey(client)), "Quick Use should take the Pick Block key in survival");

		// A potion is drunk through, then the sword is back.
		context.runOnClient(client -> JuiceClient.CONFIG.quickUseAction = QuickUseAction.POTION);
		context.getInput().pressKey(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
		context.waitFor(client -> client.player.getInventory().getItem(3).is(Items.GLASS_BOTTLE), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)), "The potion should have been drunk");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should be back after the potion");

		// An enchanted golden apple is eaten, though auto eat never would.
		context.runOnClient(client -> JuiceClient.CONFIG.quickUseAction = QuickUseAction.ENCHANTED_APPLE);
		context.getInput().pressKey(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
		context.waitFor(client -> client.player.getInventory().getItem(4).getCount() == 3, TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getAbsorptionAmount() > 0F), "The apple should have been eaten");
		check(context.computeOnClient(client -> client.player.getInventory().getSelectedSlot() == 0), "The sword should be back after the apple");

		// With none in the hotbar, nothing happens.
		context.runOnClient(client -> JuiceClient.CONFIG.quickUseAction = QuickUseAction.POTION);
		context.getInput().pressKey(InputConstants.Type.MOUSE.getOrCreate(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
		context.waitTicks(5);
		check(context.computeOnClient(client -> !HeldUse.isActive() && client.player.getInventory().getSelectedSlot() == 0), "Nothing should be used without a potion");

		context.runOnClient(client -> JuiceClient.CONFIG.quickUseAction = QuickUseAction.ENDER_PEARL);
		server.runCommand("kill @e[type=minecraft:ender_pearl]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("setblock 8 99 8 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	/** Makes the player hungry, and returns the slot of the food then eaten, after checking one was eaten. */
	private static int eatsFrom(ClientGameTestContext context, TestServerContext server) {
		context.waitTicks(5);
		server.runOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getFoodData().setFoodLevel(4));
		context.waitFor(client -> AutoEat.isEating(), TIMEOUT_TICKS);
		int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		context.waitFor(client -> !AutoEat.isEating(), TIMEOUT_TICKS);
		context.waitTicks(5);
		check(context.computeOnClient(client -> client.player.getInventory().getItem(slot).getCount() == 7), "Food in slot " + slot + " wasn't eaten");
		return slot;
	}

	/**
	 * Mines a block for as long as the delay, and returns the slot then selected. Then lets go, and checks the slot
	 * from before is back, on the server too.
	 */
	private static int mineWith(ClientGameTestContext context, TestServerContext server, BlockPos pos) {
		int before = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		context.runOnClient(client -> client.gameMode.startDestroyBlock(pos, net.minecraft.core.Direction.WEST));
		holdMining(context, pos);
		int slot = context.computeOnClient(client -> {
			client.gameMode.stopDestroyBlock();
			return client.player.getInventory().getSelectedSlot();
		});
		// The tool stays in hand for a moment after letting go.
		context.waitTicks(5);
		int during = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		check(during == slot, "The tool should stay in hand just after letting go, on slot " + slot + ", not " + during);
		context.waitTicks(SmartTool.RETURN_DELAY_TICKS);
		int after = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
		int serverSlot = server.computeOnServer(minecraftServer -> minecraftServer.getPlayerList().getPlayers().getFirst().getInventory().getSelectedSlot());
		// Back to what was held before, unless one mining tool was switched for another, which stays.
		boolean fromTool = context.computeOnClient(client -> (SmartTool.isMiningTool(client.player.getInventory().getItem(before)) || client.player.getInventory().getItem(before).isEmpty())
				&& SmartTool.isMiningTool(client.player.getInventory().getItem(slot)));
		int expected = fromTool ? slot : before;
		check(after == expected, "Letting go should end on slot " + expected + ", not " + after);
		check(serverSlot == expected, "The server should end on slot " + expected + ", not " + serverSlot);
		if (fromTool) {
			// Back to where the test had it, for the next block.
			context.runOnClient(client -> client.player.getInventory().setSelectedSlot(before));
			context.waitTicks(2);
		}
		return slot;
	}

	/** Right-clicks the block and returns the slot selected, with any lit TNT removed before it goes off. */
	private static int useOnBlock(ClientGameTestContext context, TestServerContext server, BlockPos pos) {
		return useOnBlock(context, server, pos, net.minecraft.core.Direction.WEST);
	}

	private static int useOnBlock(ClientGameTestContext context, TestServerContext server, BlockPos pos, net.minecraft.core.Direction face) {
		int slot = context.computeOnClient(client -> {
			client.gameMode.useItemOn(client.player, net.minecraft.world.InteractionHand.MAIN_HAND,
					new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), face, pos, false));
			return client.player.getInventory().getSelectedSlot();
		});
		context.waitTicks(5);
		server.runCommand("kill @e[type=minecraft:tnt]");
		return slot;
	}

	/** Goes on mining a block, as holding the attack key would, for as long as the delay. */
	private static void holdMining(ClientGameTestContext context, BlockPos pos) {
		int delay = context.computeOnClient(client -> JuiceClient.CONFIG.smartToolDelay);

		for (int tick = 0; tick < delay; tick++) {
			context.waitTicks(1);
			context.runOnClient(client -> client.gameMode.continueDestroyBlock(pos, net.minecraft.core.Direction.WEST));
		}

		context.waitTicks(1);
	}

	private static void testDroppedItems(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> !JuiceClient.CONFIG.showItems), "Item highlights should start off");
		context.runOnClient(client -> JuiceClient.CONFIG.mobWarning = false);

		// A zombie dies with diamonds next to it, and a stick lies further off on its own.
		server.runCommand("summon minecraft:zombie 13.5 100 7.5 {NoAI:1b,NoGravity:1b,Tags:[\"drop\"]}");
		context.waitTicks(10);
		server.runCommand("kill @e[tag=drop]");
		server.runCommand("summon minecraft:item 13.5 100 7.5 {NoGravity:1b,PickupDelay:32767,Item:{id:\"minecraft:diamond\",count:3}}");
		server.runCommand("summon minecraft:item 12.5 100 13.5 {NoGravity:1b,PickupDelay:32767,Item:{id:\"minecraft:stick\",count:1}}");
		context.waitTicks(40);

		context.runOnClient(client -> {
			ItemEntity diamonds = findItem(client, Items.DIAMOND);
			ItemEntity stick = findItem(client, Items.STICK);
			check(diamonds != null && stick != null, "Items should be on the ground");
			check(JuiceClient.DROPPED_ITEMS.isMobDrop(diamonds), "Diamonds by a dead zombie should count as its drop");
			check(!JuiceClient.DROPPED_ITEMS.isMobDrop(stick), "A stick far from any death shouldn't");

			Vec3 camera = new Vec3(8.5, 101.6, 8.5);
			List<String> all = JuiceClient.DROPPED_ITEMS.marks(client.level, ItemMode.ALL, camera, 0F, 100).stream().map(DroppedItems.ItemMark::label).toList();
			List<String> drops = JuiceClient.DROPPED_ITEMS.marks(client.level, ItemMode.MOB_DROPS, camera, 0F, 100).stream().map(DroppedItems.ItemMark::label).toList();
			check(all.contains("Diamond x3") && all.contains("Stick"), "All items should be shown, with counts: " + all);
			check(drops.contains("Diamond x3") && !drops.contains("Stick"), "Only mob drops should be shown: " + drops);
			JuiceClient.CONFIG.showItems = true;
		});
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_items_all");
		// Shown items are outlined along their shape, like glowing, rather than boxed.
		context.runOnClient(client -> check(JuiceClientRenderer.outlineColor(findItem(client, Items.STICK)) == (JuiceClient.CONFIG.itemArgb() & 0xFFFFFF),
				"A shown item should be outlined in the item color"));
		context.runOnClient(client -> JuiceClient.CONFIG.itemMode = ItemMode.MOB_DROPS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_items_mob_drops");
		context.runOnClient(client -> check(!JuiceClientRenderer.isOutlined(findItem(client, Items.STICK))
				&& JuiceClientRenderer.isOutlined(findItem(client, Items.DIAMOND)), "Only mob drops should be outlined"));

		check(context.computeOnClient(client -> splashText(ModuleSplash.groups(JuiceClient.CONFIG, false)).stream().anyMatch(line -> line.startsWith("Items & Tags: Item Highlights (Mob Drops)"))), "Splash should list item highlights");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.showItems = false;
			JuiceClient.CONFIG.itemMode = ItemMode.ALL;
			JuiceClient.CONFIG.mobWarning = true;
		});
		server.runCommand("kill @e[type=minecraft:item]");
		context.waitTicks(5);
	}

	private static ItemEntity findItem(Minecraft client, net.minecraft.world.item.Item type) {
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof ItemEntity item && item.getItem().is(type)) {
				return item;
			}
		}

		return null;
	}

	private static void testPiglinWarning(ClientGameTestContext context, TestServerContext server) {
		// Past the cooldown from the last ding.
		context.waitTicks(70);
		int dings = context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings());
		server.runCommand("summon minecraft:zombified_piglin 18.5 100 8.5 {NoAI:1b,NoGravity:1b,Tags:[\"warn\"]}");
		server.runCommand("summon minecraft:piglin 8.5 100 18.5 {NoAI:1b,NoGravity:1b,IsImmuneToZombification:1b,Tags:[\"warn\"]}");
		context.waitTicks(40);

		// Passive, they come closer without a warning.
		server.runCommand("tp @e[type=minecraft:zombified_piglin,tag=warn] 15.5 100 8.5");
		server.runCommand("tp @e[type=minecraft:piglin,tag=warn] 8.5 100 15.5");
		context.waitTicks(20);
		check(context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings()) == dings, "Passive piglins shouldn't warn");

		// Angry, as one attacking shows, the zombified piglin does.
		context.runOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity instanceof net.minecraft.world.entity.monster.zombie.ZombifiedPiglin piglin) {
					check(MobWarning.isPassive(piglin), "A zombified piglin should start passive");
					piglin.setAggressive(true);
					check(!MobWarning.isPassive(piglin), "An attacking zombified piglin isn't passive");
				}
			}
		});
		server.runCommand("tp @e[type=minecraft:zombified_piglin,tag=warn] 13.5 100 8.5");
		context.waitFor(client -> JuiceClient.MOB_WARNING.dings() == dings + 1, TIMEOUT_TICKS);
		String message = context.computeOnClient(client -> JuiceClient.MOB_WARNING.lastMessage().getString());
		check(message.startsWith("\u26a0 Zombified Piglin approaching"), "Wrong warning: " + message);

		server.runCommand("kill @e[tag=warn]");
		context.waitTicks(5);
	}

	private static void testMobWarning(ClientGameTestContext context, TestServerContext server) {
		check(context.computeOnClient(client -> JuiceClient.CONFIG.mobWarning && JuiceClient.CONFIG.mobWarningDistance == 10), "Mob warning should start on, at 10 blocks");
		check(MobWarning.isApproaching(8, 7.5) && !MobWarning.isApproaching(8, 8) && !MobWarning.isApproaching(Double.NaN, 5), "Wrong idea of approaching");
		server.runCommand("difficulty normal");
		int dings = context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings());

		// A zombie and a cow appear nearby while the player stands still. Appearing isn't approaching.
		server.runCommand("summon minecraft:zombie 16.5 100 8.5 {NoAI:1b,NoGravity:1b,Tags:[\"warn\"]}");
		server.runCommand("summon minecraft:cow 8.5 100 16.5 {NoAI:1b,NoGravity:1b,Tags:[\"warn\"]}");
		context.waitTicks(40);
		check(context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings()) == dings, "A mob just appearing shouldn't warn");

		// The cow coming closer is fine; the zombie isn't.
		server.runCommand("tp @e[type=minecraft:cow,tag=warn] 8.5 100 13.5");
		context.waitTicks(20);
		check(context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings()) == dings, "A cow shouldn't warn");
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 14.5 100 8.5");
		context.waitFor(client -> JuiceClient.MOB_WARNING.dings() == dings + 1, TIMEOUT_TICKS);
		String message = context.computeOnClient(client -> JuiceClient.MOB_WARNING.lastMessage().getString());
		// The zombie slides over to where it was teleported, so the warning can come as it passes 7m.
		check(message.equals("\u26a0 Zombie approaching (6m)") || message.equals("\u26a0 Zombie approaching (7m)"), "Wrong warning: " + message);
		context.takeScreenshot("juiceclient_mob_warning");

		// Coming closer still doesn't ding again for the same zombie.
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 12.5 100 8.5");
		context.waitTicks(20);
		check(context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings()) == dings + 1, "The same zombie shouldn't ding twice");

		// Gone out of range and back, it warns again once the ding has cooled down.
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 30.5 100 8.5");
		context.waitTicks(80);
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 17.5 100 8.5");
		context.waitTicks(10);
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 15.5 100 8.5");
		context.waitFor(client -> JuiceClient.MOB_WARNING.dings() == dings + 2, TIMEOUT_TICKS);

		// Not while moving.
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 30.5 100 8.5");
		context.waitTicks(80);
		server.runCommand("tp @e[type=minecraft:zombie,tag=warn] 17.5 100 8.5");
		context.waitTicks(10);
		for (int i = 0; i < 6; i++) {
			server.runCommand("tp @a " + (8.5 + (i % 2)) + " 100 8.5 -90 0");
			server.runCommand("tp @e[type=minecraft:zombie,tag=warn] " + (16.5 - i) + " 100 8.5");
			context.waitTicks(3);
		}
		check(context.computeOnClient(client -> JuiceClient.MOB_WARNING.dings()) == dings + 2, "Shouldn't warn while moving");

		server.runCommand("kill @e[tag=warn]");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	private static void testFullBright(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		check(context.computeOnClient(client -> !JuiceClient.CONFIG.fullBright), "Full Bright should start off");

		// At midnight, in a stone room with no light, under Blindness.
		server.runCommand("time set midnight");
		server.runCommand("gamerule advance_time false");
		server.runCommand("fill -8 92 -48 8 108 -36 minecraft:stone");
		server.runCommand("fill -7 93 -47 7 107 -37 minecraft:air");
		server.runCommand("setblock 0 93 -46 minecraft:diamond_ore");
		server.runCommand("tp @a 0.5 98 -38.5 180 20");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:blindness infinite 0 true");
		connection.waitForChunksRender();
		context.waitTicks(20);
		check(context.computeOnClient(client -> lightmap(client).ambientColor != LightmapRenderStateExtractor.WHITE
				&& new BlindnessFogEnvironment().isApplicable(FogType.NONE, client.player)), "Without Full Bright, the dark and Blindness's fog should stay");
		context.takeScreenshot("juiceclient_full_bright_off");

		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = true);
		context.waitTicks(5);
		check(context.computeOnClient(client -> {
			LightmapRenderState state = lightmap(client);
			return state.ambientColor == LightmapRenderStateExtractor.WHITE && state.darknessEffectScale == 0F
					&& !new BlindnessFogEnvironment().isApplicable(FogType.NONE, client.player)
					&& !new DarknessFogEnvironment().isApplicable(FogType.NONE, client.player);
		}), "Full Bright should light everything fully, with no fog from Blindness or Darkness");
		context.takeScreenshot("juiceclient_full_bright_on");

		// Outside at midnight, the fog and sky toward the horizon are brightened as Night Vision would.
		server.runCommand("effect clear @a");
		server.runCommand("tp @a 0.5 104 40.5 0 0");
		connection.waitForChunksRender();
		context.waitTicks(10);
		context.takeScreenshot("juiceclient_full_bright_horizon_on");
		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = false);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_full_bright_horizon_off");
		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = true);
		context.waitTicks(5);

		// For shader packs, a hidden Night Vision effect of the player's own, given back when the server clears effects
		// and taken away when off. A real one from a potion stays.
		check(context.computeOnClient(client -> FullBright.givesNightVision(client.player)
				&& !client.player.getEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION).showIcon()), "Full Bright should give a hidden Night Vision effect");
		server.runCommand("effect clear @a");
		context.waitTicks(5);
		check(context.computeOnClient(client -> FullBright.givesNightVision(client.player)), "Night Vision should be given back after effects are cleared");
		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = false);
		context.waitTicks(2);
		check(context.computeOnClient(client -> !client.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)), "Night Vision should go with Full Bright off");
		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = true);
		context.waitTicks(2);
		server.runCommand("effect give @a minecraft:night_vision 60 0");
		context.waitTicks(5);
		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = false);
		context.waitTicks(2);
		check(context.computeOnClient(client -> client.player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION) && !FullBright.givesNightVision(client.player)),
				"A real Night Vision effect should stay with Full Bright off");
		server.runCommand("effect clear @a");
		context.runOnClient(client -> JuiceClient.CONFIG.fullBright = true);
		context.waitTicks(5);

		// Not while the mod is off.
		context.runOnClient(client -> JuiceClient.CONFIG.enabled = false);
		check(context.computeOnClient(client -> lightmap(client).ambientColor != LightmapRenderStateExtractor.WHITE), "Full Bright shouldn't act with the mod off");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.enabled = true;
			JuiceClient.CONFIG.fullBright = false;
		});

		server.runCommand("effect clear @a");
		server.runCommand("gamemode spectator @a");
		server.runCommand("fill -8 92 -48 8 108 -36 minecraft:air");
		server.runCommand("time set noon");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		context.waitTicks(5);
	}

	/** The lightmap as it would be drawn now. */
	private static LightmapRenderState lightmap(Minecraft client) {
		LightmapRenderStateExtractor extractor = new LightmapRenderStateExtractor(client.gameRenderer, client);
		LightmapRenderState state = new LightmapRenderState();
		extractor.tick();
		extractor.extract(state, 1F);
		return state;
	}

	private static void testXRay(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		check(context.computeOnClient(client -> !JuiceClient.CONFIG.xrayEnabled), "X-Ray should start off");

		// Every default id has to exist, since unknown ids are ignored quietly.
		check(context.computeOnClient(client -> JuiceClient.CONFIG.xrayBlocks().size() == JuiceClient.CONFIG.xrayBlockIds().size()), "Unknown block in X-Ray's defaults");

		// Ores and a chest buried in a solid block of stone, in front of the camera.
		server.runCommand("fill -8 92 -48 8 108 -36 minecraft:stone");
		server.runCommand("setblock 0 100 -38 minecraft:diamond_ore");
		server.runCommand("setblock -3 97 -40 minecraft:gold_ore");
		server.runCommand("setblock 3 103 -42 minecraft:iron_ore");
		server.runCommand("fill -4 104 -44 -2 104 -44 minecraft:deepslate_diamond_ore");
		server.runCommand("setblock 4 96 -38 minecraft:chest");
		server.runCommand("tp @a 0.5 100.5 -24.5 180 0");
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_xray_off");

		BlockPos diamond = new BlockPos(0, 100, -38);
		BlockPos stone = new BlockPos(0, 100, -37);
		BlockPos chest = new BlockPos(4, 96, -38);
		check(context.computeOnClient(client -> regionState(client, stone).is(Blocks.STONE)), "Meshes should see the stone with X-Ray off");

		// X turns it on even though vanilla's Load Hotbar Activator is on X too, and chunk meshes then only see the
		// chosen blocks.
		check(context.computeOnClient(client -> client.options.keyLoadHotbarActivator.saveString().equals("key.keyboard.x")), "Vanilla should still have X bound");
		context.getInput().holdKeyFor(GLFW.GLFW_KEY_X, 3);
		context.waitFor(client -> JuiceClient.CONFIG.xrayEnabled && XRay.isActive(), TIMEOUT_TICKS);
		context.runOnClient(client -> {
			check(regionState(client, stone).isAir(), "Stone should be hidden from meshes");
			check(regionState(client, chest).isAir(), "A chest that isn't chosen should be hidden");
			check(regionState(client, diamond).is(Blocks.DIAMOND_ORE), "Diamond ore should stay");
			// Only meshes: the world itself is untouched.
			check(client.level.getBlockState(stone).is(Blocks.STONE), "X-Ray shouldn't change the world");
		});
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_xray_on");

		// The splash lists it, and turning the mod off turns it off too.
		check(context.computeOnClient(client -> splashText(ModuleSplash.groups(JuiceClient.CONFIG, false)).stream().anyMatch(line -> line.startsWith("View: X-Ray"))), "Splash should list X-Ray");
		context.runOnClient(client -> JuiceClient.CONFIG.enabled = false);
		context.waitFor(client -> !XRay.isActive(), TIMEOUT_TICKS);
		check(context.computeOnClient(client -> regionState(client, stone).is(Blocks.STONE)), "X-Ray should be off with the mod");
		context.runOnClient(client -> JuiceClient.CONFIG.enabled = true);
		context.waitFor(client -> XRay.isActive(), TIMEOUT_TICKS);

		// Choosing a block through the screen shows it straight away.
		context.setScreen(() -> new JuiceClientXRayBlocksScreen(null));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_xray_blocks");
		context.getInput().typeChars("Chest");
		context.waitTicks(5);
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> JuiceClient.CONFIG.xrayBlocks().contains(Blocks.CHEST), TIMEOUT_TICKS);
		context.setScreen(() -> null);
		context.waitFor(client -> regionState(client, chest).is(Blocks.CHEST), TIMEOUT_TICKS);
		connection.waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot("juiceclient_xray_chest");

		// Kept on reload.
		context.runOnClient(client -> {
			JuiceClientConfig reloaded = JuiceClientConfig.load(FabricLoader.getInstance().getConfigDir());
			check(reloaded.xrayEnabled && reloaded.xrayBlocks().contains(Blocks.CHEST), "X-Ray settings lost on reload");
			JuiceClient.CONFIG.resetXrayBlocks();
			check(!JuiceClient.CONFIG.xrayBlocks().contains(Blocks.CHEST), "Reset should drop the chest");
		});

		// Held down, it only toggles once.
		context.getInput().holdKeyFor(GLFW.GLFW_KEY_X, 20);
		context.waitTicks(5);
		check(context.computeOnClient(client -> !JuiceClient.CONFIG.xrayEnabled && !XRay.isActive()), "Holding X should turn X-Ray off once");
		server.runCommand("fill -8 92 -48 8 108 -36 minecraft:air");
		server.runCommand("tp @a 8.5 100 8.5 -90 0");
		connection.waitForChunksDownload();
	}

	/** A block as chunk meshes see it. */
	private static BlockState regionState(Minecraft client, BlockPos pos) {
		return new RenderRegionCache().createRegion(client.level, net.minecraft.core.SectionPos.asLong(pos)).getBlockState(pos);
	}

	private static void testToggleKey(ClientGameTestContext context) {
		// = turns the mod off and on.
		context.getInput().pressKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_EQUAL));
		context.waitFor(client -> !JuiceClient.CONFIG.enabled, TIMEOUT_TICKS);
		context.getInput().pressKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_EQUAL));
		context.waitFor(client -> JuiceClient.CONFIG.enabled, TIMEOUT_TICKS);

		// L opens the settings, even though the game's Advancements key is L too: the settings come first.
		check(context.computeOnClient(client -> KeyMappingHelper.getBoundKeyOf(settingsKey(client)).getValue() == GLFW.GLFW_KEY_L
				&& KeyMappingHelper.getBoundKeyOf(client.options.keyAdvancements).getValue() == GLFW.GLFW_KEY_L), "Open Settings and Advancements should both start on L");
		context.getInput().pressKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_L));
		context.waitFor(client -> client.gui.screen() instanceof com.juiceclient.JuiceClientConfigScreen, TIMEOUT_TICKS);
		context.setScreen(() -> null);
		context.waitTicks(2);

		// With Advancements given another key, L is the settings' alone; Advancements still opens on its own key.
		context.runOnClient(client -> {
			client.options.keyAdvancements.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F8));
			KeyMapping.resetMapping();
		});
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_L));
		context.waitFor(client -> client.gui.screen() instanceof com.juiceclient.JuiceClientConfigScreen, TIMEOUT_TICKS);
		context.setScreen(() -> null);
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F8));
		context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.advancements.AdvancementsScreen, TIMEOUT_TICKS);
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			client.options.keyAdvancements.setKey(client.options.keyAdvancements.getDefaultKey());
			KeyMapping.resetMapping();
		});

		// The game saving its options copies the mod's keys aside.
		check(context.computeOnClient(client -> {
			client.options.save();

			try (java.io.Reader reader = java.nio.file.Files.newBufferedReader(com.juiceclient.KeyBackup.file())) {
				java.util.Properties keys = new java.util.Properties();
				keys.load(reader);
				return "key.keyboard.equal".equals(keys.getProperty("key.juiceclient.toggle")) && "key.keyboard.l".equals(keys.getProperty("key.juiceclient.openSettings"));
			} catch (java.io.IOException e) {
				return false;
			}
		}), "Saving the options should copy the mod's keys");

		// Keys dropped from an options file, as the game does when the mod isn't loaded, are put back from the copy.
		check(context.computeOnClient(client -> {
			try {
				java.nio.file.Path folder = java.nio.file.Files.createTempDirectory("juiceclient-keys");
				java.nio.file.Path options = folder.resolve("options.txt");
				java.nio.file.Path backup = folder.resolve("keys.properties");
				java.nio.file.Files.write(backup, List.of("key.juiceclient.toggle=key.keyboard.equal", "key.juiceclient.freeLook=key.keyboard.r"));
				java.nio.file.Files.write(options, List.of("version:4000", "key_key.jump:key.keyboard.space"));
				int restored = com.juiceclient.KeyBackup.restoreIfDropped(options, backup);
				List<String> lines = java.nio.file.Files.readAllLines(options);
				boolean put = restored == 2 && lines.contains("key_key.juiceclient.toggle:key.keyboard.equal") && lines.contains("key_key.juiceclient.freeLook:key.keyboard.r")
						&& lines.contains("key_key.jump:key.keyboard.space");
				// Already there, they're left as they are.
				java.nio.file.Files.write(options, List.of("key_key.juiceclient.toggle:key.keyboard.k"));
				boolean kept = com.juiceclient.KeyBackup.restoreIfDropped(options, backup) == 0
						&& java.nio.file.Files.readAllLines(options).equals(List.of("key_key.juiceclient.toggle:key.keyboard.k"));
				return put && kept;
			} catch (java.io.IOException e) {
				return false;
			}
		}), "Dropped keys should be put back, and kept keys left alone");
	}

	private static KeyMapping settingsKey(Minecraft client) {
		for (KeyMapping mapping : client.options.keyMappings) {
			if (mapping.getName().equals("key.juiceclient.openSettings")) {
				return mapping;
			}
		}

		throw new AssertionError("No Open Settings key");
	}

	private static void testBlockHighlightFade() {
		// Gone right next to a block, and full strength a little way off.
		long pos = BlockPos.asLong(10, 100, 10);
		check(JuiceClientRenderer.blockDistance(pos, new Vec3(10.5, 100.5, 10.5)) == 0, "Inside a block should be no distance");
		check(JuiceClientRenderer.blockDistance(pos, new Vec3(12.5, 100.5, 10.5)) == 1.5, "Distance should be to the block's side");
		check(JuiceClientRenderer.nearStrength(JuiceClientRenderer.blockDistance(pos, new Vec3(12.5, 101.6, 10.5))) == 0F, "A block right next to the camera should be hidden");
		check(JuiceClientRenderer.nearStrength(3.5) == 0.5F, "Halfway should be half strength");
		check(JuiceClientRenderer.nearStrength(JuiceClientRenderer.blockDistance(pos, new Vec3(20.5, 100.5, 10.5))) == 1F, "A block further off should show fully");
	}

	private static void testModMenu(ClientGameTestContext context) {
		context.setScreen(() -> new ModsScreen(null));
		context.waitTicks(5);
		context.getInput().typeChars("Juice Client");
		context.waitTicks(5);
		context.getInput().setCursorPos(60, 66);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_modmenu");

		// Opened through the factory Mod Menu uses, so this also proves the entrypoint works.
		context.setScreen(() -> new JuiceClientModMenu().getModConfigScreenFactory().create(null));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_settings");

		// clickScreenButton can't reach widgets nested in an options list, so click the Enabled button directly.
		context.getInput().setCursorPos(265, 207);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> !JuiceClient.CONFIG.enabled, TIMEOUT_TICKS);

		context.setScreen(() -> null);
		context.waitTicks(1);
		assertConfigSaved();

		// The rest of the screen, with an invalid color so the swatch's error state shows.
		String playerColor = JuiceClient.CONFIG.playerColor;
		JuiceClient.CONFIG.playerColor = "nope";
		context.setScreen(() -> new JuiceClientModMenu().getModConfigScreenFactory().create(null));
		context.waitTicks(5);
		JuiceClient.CONFIG.playerColor = playerColor;

		// The whole screen, a page at a time, to show its sections.
		for (int page = 1; page <= 4; page++) {
			context.getInput().setCursorPos(427, 240);
			context.getInput().scroll(-3.5);
			context.waitTicks(5);
			context.takeScreenshot("juiceclient_settings_page_" + page);
		}

		context.getInput().scroll(-20);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_settings_bottom");
		context.setScreen(() -> null);

		context.runOnClient(client -> {
			JuiceClient.CONFIG.enabled = true;
			JuiceClient.CONFIG.save();
		});
	}

	private static void assertConfigSaved() {
		try {
			String saved = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("juiceclient.properties"));

			if (!saved.contains("enabled=false")) {
				throw new AssertionError("Closing the settings screen didn't save the config: " + saved);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void testExcludedBlocksScreen(ClientGameTestContext context, TestServerContext server) {
		BlockPos pos = new BlockPos(24, 100, 8);
		server.runCommand("setblock 24 100 8 minecraft:soul_lantern");
		awaitSource(context, pos, true);

		context.setScreen(() -> new JuiceClientExcludedBlocksScreen(null));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_blocks");

		// Only one row matches, and the search box starts focused. Rescanning happens when the screen closes.
		context.getInput().typeChars("Soul Lantern");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_blocks_search");
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_blocks_excluded");
		context.setScreen(() -> null);
		awaitSource(context, pos, false);

		context.setScreen(() -> new JuiceClientExcludedBlocksScreen(null));
		context.waitTicks(5);
		context.clickScreenButton("options.juiceclient.resetDefaults");
		context.setScreen(() -> null);
		awaitSource(context, pos, true);

		// One click on a merged row must cover the wall variant too.
		context.computeOnClient(client -> {
			JuiceClientExcludedBlocksScreen.lightEmittingBlocksByName().forEach((name, blocks) -> {
				if (blocks.size() > 1) {
					JuiceClient.LOGGER.info("Merged row '{}': {}", name, blocks);
				}
			});
			check(JuiceClientExcludedBlocksScreen.lightEmittingBlocksByName().get("Torch").contains(Blocks.WALL_TORCH), "Wall torch not merged into Torch");
			return null;
		});
		context.setScreen(() -> new JuiceClientExcludedBlocksScreen(null));
		context.waitTicks(5);
		context.getInput().typeChars("Soul Torch");
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_blocks_merged");
		context.getInput().setCursorPos(427, 100);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> JuiceClient.CONFIG.isExcluded(Blocks.SOUL_TORCH), TIMEOUT_TICKS);
		check(JuiceClient.CONFIG.isExcluded(Blocks.SOUL_WALL_TORCH), "Merged row didn't exclude the wall variant");
		context.clickScreenButton("options.juiceclient.resetDefaults");
		context.setScreen(() -> null);
		context.waitTicks(1);

		server.runCommand("setblock 24 100 8 minecraft:air");
		awaitSource(context, pos, false);
	}

	private static void testConfigStorage() {
		try {
			Path dir = Files.createTempDirectory("juiceclient-config");
			Path json = dir.resolve("lighttracer.json");
			Files.writeString(json, """
					{"enabled": false, "tracerPerSource": true, "chunkFillColor": "11223344", "lineWidth": 5.0, "excludedBlocks": ["minecraft:torch"]}
					""");

			// The old JSON file is imported and removed.
			JuiceClientConfig imported = JuiceClientConfig.load(dir);
			check(!imported.enabled && imported.tracerMode == TracerMode.EVERY_SOURCE, "JSON settings not imported");
			check(imported.lineWidth == 5.0F, "JSON line width not imported");
			check(imported.isExcluded(Blocks.TORCH) && !imported.isExcluded(Blocks.LAVA), "JSON excluded blocks not imported");
			check(!Files.exists(json), "JSON file not removed");
			check(Files.exists(dir.resolve("juiceclient.properties")), "Properties file not written");

			// Changes survive a reload, including an empty block list.
			imported.setExcluded(Blocks.TORCH, false);
			imported.playerColor = "AABBCCDD";
			imported.tracerMode = TracerMode.NEAREST_CHUNK;
			imported.freeLookSpeed = 42F;
			imported.labelSize = 120;
			imported.showTracers = false;
			imported.showChunkHighlights = false;
			imported.espEnabled = false;
			imported.save();
			JuiceClientConfig reloaded = JuiceClientConfig.load(dir);
			check(!reloaded.enabled && reloaded.tracerMode == TracerMode.NEAREST_CHUNK && reloaded.lineWidth == 5.0F, "Settings lost on reload");
			check(!reloaded.showTracers && !reloaded.showChunkHighlights && !reloaded.espEnabled, "Visibility toggles lost on reload");
			check(reloaded.freeLookSpeed == 42F, "Free look speed lost on reload");
			check(reloaded.labelSize == 120, "Label size lost on reload: " + reloaded.labelSize);
			check(reloaded.playerArgb() == 0xAABBCCDD, "Color lost on reload");
			check(!reloaded.isExcluded(Blocks.TORCH) && !reloaded.isExcluded(Blocks.LAVA), "Emptied block list lost on reload");

			// Rules survive a reload, including a deleted default staying deleted.
			check(reloaded.rules.size() == BaseRule.defaults().size(), "A config from before rules should get the defaults: " + reloaded.rules.size());
			reloaded.rules.removeIf(rule -> rule.name.equals("Redstone"));
			BaseRule custom = new BaseRule("Mine", List.of("minecraft:sponge", "othermod:removed_block"), 7, 2);
			custom.enabled = false;
			custom.showLabel = false;
			custom.setColor("11223344");
			custom.setColor("not a color");
			reloaded.showLabels = false;
			reloaded.showBlockHighlights = false;
			reloaded.fillOpacity = 40;
			reloaded.showHostileMobs = true;
			reloaded.hostileMobColor = "12345678";
			reloaded.showPlayers = true;
			reloaded.showPlayerTracers = false;
			reloaded.showLabelDistance = false;
			reloaded.showLabelCoordinates = false;
			custom.showTracer = false;
			custom.priority = 3;
			reloaded.maxBases = 25;
			reloaded.smartTool = false;
			reloaded.smartToolDelay = 20;
			reloaded.autoEat = false;
			reloaded.autoEatHunger = 6;
			reloaded.autoEatHealth = 30;
			reloaded.autoEatMobRange = 9;
			reloaded.autoGap = false;
			reloaded.autoGapHealth = 3;
			reloaded.quickUseAction = QuickUseAction.POTION;
			reloaded.takeAll = false;
			reloaded.autoTotem = false;
			reloaded.nameTags = false;
			reloaded.nameTagRange = 48;
			reloaded.setNameTagged(net.minecraft.world.entity.EntityTypes.ACACIA_BOAT, true);
			reloaded.setNameTagBlock(Blocks.CHEST, true);
			reloaded.autoTotemDelay = 40;
			reloaded.autoTotemHealth = 7;
			reloaded.autoArmor = false;
			reloaded.autoDrop = false;
			reloaded.autoClickerRight = true;
			reloaded.autoClickerInterval = 300;
			reloaded.setAutoDropMode(Items.OAK_BOAT, AutoDropMode.KEEP_1_STACK);
			reloaded.setAutoDropMode(Items.DEEPSLATE, AutoDropMode.KEEP_2_STACKS);
			reloaded.setAutoDropMode(Items.COBBLESTONE, AutoDropMode.DROP);
			reloaded.antiDrop = false;
			reloaded.setAntiDropItem(Items.DIAMOND_SWORD, true);
			reloaded.autoWeapon = false;
			reloaded.autoWeaponReturn = 0;
			reloaded.autoEatResupply = false;
			reloaded.takeAllDelay = 4;
			reloaded.sortButtons = false;
			reloaded.trajectories = false;
			reloaded.autoClutch = false;
			reloaded.autoClutchHeight = 25;
			reloaded.autoTotemFalls = false;
			reloaded.trajectoryColor = "FF00FF00";
			reloaded.stackBossBars = false;
			reloaded.armorStatus = false;
			reloaded.sortMode = SortMode.VALUE;
			reloaded.sortDelay = 7;
			reloaded.setSortPriority(Items.DIAMOND, SortPriority.FRONT);
			reloaded.setSortPriority(Items.DIRT, SortPriority.BACK);
			reloaded.setSortPriority(Items.STONE, SortPriority.FRONT);
			reloaded.setSortPriority(Items.STONE, SortPriority.NORMAL);
			reloaded.moveSortGroup(ItemGroup.MOB_DROPS, 0);
			reloaded.putAllHotbar = true;
			reloaded.playerAlerts = false;
			reloaded.playerAlertsIgnoreFriends = false;
			reloaded.friendColor = "FF0000FF";
			reloaded.setFriend("Steve", true);
			reloaded.setFriend("Alex", true);
			reloaded.setFriend("ALEX", false);
			reloaded.putAllFilter = PutAllFilter.EXCEPT_LISTED;
			reloaded.setPutAllItem(Items.COBBLESTONE, true);
			reloaded.showItems = true;
			reloaded.itemMode = ItemMode.MOB_DROPS;
			reloaded.showItemLabels = false;
			custom.setEntity("minecraft:armor_stand", true);
			custom.setEntity(BaseRule.TAMED_ANIMAL, true);
			reloaded.setMobHighlighted(EntityTypes.ZOMBIE, false);
			reloaded.setMobHighlighted(EntityTypes.COW, true);
			reloaded.setMobHighlighted(EntityTypes.PIG, true);
			reloaded.setMobHighlighted(EntityTypes.PIG, false);
			reloaded.rules.add(custom);
			reloaded.rules.getFirst().enabled = false;
			reloaded.save();
			JuiceClientConfig withRules = JuiceClientConfig.load(dir);
			check(withRules.rules.size() == BaseRule.defaults().size(), "Wrong rule count on reload: " + withRules.rules.size());
			check(withRules.rules.stream().noneMatch(rule -> rule.name.equals("Redstone")), "Deleted rule came back");
			check(withRules.rules.getFirst().lightSources && !withRules.rules.getFirst().enabled, "Light sources rule lost on reload");
			BaseRule restored = withRules.rules.getLast();
			check(restored.name.equals("Mine") && !restored.enabled && restored.minBlocks == 7 && restored.minTypes == 2, "Custom rule lost on reload");
			check(restored.blockIds().contains("othermod:removed_block") && restored.blocks().equals(Set.of(Blocks.SPONGE)), "Custom rule's blocks lost on reload");
			check(restored.colorArgb() == 0x11223344 && !restored.showLabel, "Custom rule's color or label setting lost on reload");
			check(!restored.showTracer && restored.entities().equals(Set.of(EntityTypes.ARMOR_STAND)) && restored.matchesTamedAnimals() && !restored.matchesNamedMobs(), "Custom rule's entities or tracer setting lost on reload");
			check(restored.priority == 3 && withRules.maxBases == 25, "Priority or base limit lost on reload");
			check(withRules.showItems && withRules.itemMode == ItemMode.MOB_DROPS && !withRules.showItemLabels, "Item settings lost on reload");
			check(!withRules.smartTool && withRules.smartToolDelay == 20, "Smart tool settings lost on reload");
			check(!withRules.autoEat && withRules.autoEatHunger == 6 && withRules.autoEatHealth == 30 && withRules.autoEatMobRange == 9 && !withRules.autoGap && withRules.autoGapHealth == 3,
					"Auto eat settings lost on reload");
			check(withRules.quickUseAction == QuickUseAction.POTION, "Quick use action lost on reload");
			check(withRules.autoClickerRight && withRules.autoClickerInterval == 300, "Auto clicker settings lost on reload");
			check(withRules.autoDropMode(Items.OAK_BOAT) == AutoDropMode.KEEP_1_STACK && withRules.autoDropMode(Items.DEEPSLATE) == AutoDropMode.KEEP_2_STACKS, "Items to keep a stack of should be kept on reload");
			check(!withRules.autoTotem && withRules.autoTotemDelay == 40 && withRules.autoTotemHealth == 7 && !withRules.autoArmor && !withRules.autoDrop && (withRules.autoDropMode(Items.COBBLESTONE) == AutoDropMode.DROP) && !(withRules.autoDropMode(Items.DIRT) == AutoDropMode.DROP)
					&& !withRules.antiDrop && withRules.isAntiDropListed(Items.DIAMOND_SWORD) && !withRules.isAntiDropListed(Items.DIRT) && !withRules.autoWeapon && withRules.autoWeaponReturn == 0 && !withRules.autoEatResupply, "Auto totem settings lost on reload");
			check(!withRules.nameTags && withRules.nameTagRange == 48 && withRules.isNameTagged(net.minecraft.world.entity.EntityTypes.ACACIA_BOAT)
					&& withRules.nameTagBlocks().contains(Blocks.CHEST) && !withRules.nameTagBlocks().contains(Blocks.STONE), "Name tag settings lost on reload");
			check(!withRules.sortButtons && withRules.sortMode == SortMode.VALUE && withRules.sortDelay == 7
					&& withRules.sortPriority(Items.DIAMOND) == SortPriority.FRONT && withRules.sortPriority(Items.DIRT) == SortPriority.BACK
					&& withRules.sortPriority(Items.STONE) == SortPriority.NORMAL && withRules.sortGroupOrder().getFirst() == ItemGroup.MOB_DROPS
					&& withRules.sortGroupOrder().size() == ItemGroup.values().length, "Sort settings lost on reload");
			check(!withRules.autoClutch && withRules.autoClutchHeight == 25 && !withRules.autoTotemFalls, "Auto clutch or totem fall settings lost on reload");
			check(!withRules.trajectories && withRules.trajectoryArgb() == 0xFF00FF00 && !withRules.stackBossBars && !withRules.armorStatus, "Trajectory, boss bar or armor settings lost on reload");
			check(!withRules.takeAll && withRules.takeAllDelay == 4 && withRules.putAllHotbar
					&& !withRules.playerAlerts
					&& withRules.putAllFilter == PutAllFilter.EXCEPT_LISTED && withRules.isPutAllListed(Items.COBBLESTONE)
					&& !withRules.isPutAllListed(Items.DIRT), "Take all settings lost on reload");
			check(!withRules.playerAlertsIgnoreFriends && withRules.friendArgb() == 0xFF0000FF && withRules.friends().equals(List.of("Steve"))
					&& withRules.isFriend("steve") && !withRules.isFriend("Alex"), "Friends lost on reload: " + withRules.friends());
			check(withRules.showPlayers && !withRules.showPlayerTracers && !withRules.showLabelDistance && !withRules.showLabelCoordinates, "Player or label settings lost on reload");
			check(!withRules.showLabels && !withRules.showBlockHighlights && withRules.fillOpacity == 40, "Label, block highlight or opacity setting lost on reload");
			check(withRules.showHostileMobs && withRules.hostileMobArgb() == 0x12345678, "Hostile mob settings lost on reload");
			check(!withRules.isMobHighlighted(EntityTypes.ZOMBIE) && withRules.isMobHighlighted(EntityTypes.COW), "Mob list changes lost on reload");
			check(withRules.isMobHighlighted(EntityTypes.SKELETON) && !withRules.isMobHighlighted(EntityTypes.PIG), "Mobs left alone should keep their default");

			// The Custom rule starts empty, reaches files saved before it existed, and stays gone once deleted.
			BaseRule defaultCustom = BaseRule.defaults().getLast();
			check(defaultCustom.name.equals("Custom") && defaultCustom.blockIds().isEmpty() && defaultCustom.enabled, "Custom rule should start empty and on");
			Path noCustomDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(noCustomDir.resolve("juiceclient.properties"), "ruleCount=1\nrule.0.name=Redstone\n");
			JuiceClientConfig gainedCustom = JuiceClientConfig.load(noCustomDir);
			check(gainedCustom.rules.stream().anyMatch(rule -> rule.name.equals("Custom")), "Older settings file didn't get the Custom rule");
			gainedCustom.rules.removeIf(rule -> rule.name.equals("Custom"));
			gainedCustom.save();
			check(JuiceClientConfig.load(noCustomDir).rules.stream().noneMatch(rule -> rule.name.equals("Custom")), "Deleted Custom rule came back");

			// The old default blue for players turns yellow, now that friends are green; a color picked by hand stays.
			Path oldColorDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(oldColorDir.resolve("juiceclient.properties"), "playerColor=FF55AAFF\n");
			check(JuiceClientConfig.load(oldColorDir).playerArgb() == 0xFFFFFF55, "The old default player color should become yellow");
			Files.writeString(oldColorDir.resolve("juiceclient.properties"), "playerColor=FF123456\n");
			check(JuiceClientConfig.load(oldColorDir).playerArgb() == 0xFF123456, "A chosen player color should stay");

			// Every default rule has a color of its own.
			check(BaseRule.defaults().stream().map(BaseRule::color).distinct().count() == BaseRule.defaults().size(), "Default rules share a color");

			// A rule saved before rules had colors gets its default one, and an unknown rule gets white.
			Path noColorDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(noColorDir.resolve("juiceclient.properties"), "ruleCount=2\nrule.0.name=Redstone\nrule.1.name=Mine\n");
			JuiceClientConfig noColors = JuiceClientConfig.load(noColorDir);
			check(noColors.rules.stream().filter(rule -> rule.name.equals("Redstone")).findFirst().orElseThrow().colorArgb() == 0xFFFF5555, "Old default rule lost its color");
			check(noColors.rules.stream().filter(rule -> rule.name.equals("Mine")).findFirst().orElseThrow().colorArgb() == 0xFFFFFFFF, "Old custom rule should be white");

			// Settings from when the mod was called Base Tracer carry over, and the old file goes.
			Path baseTracerDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(baseTracerDir.resolve("basetracer.properties"), "ruleCount=1\nrule.0.name=Redstone\nautoTotemHealth=7\n");
			check(JuiceClientConfig.load(baseTracerDir).autoTotemHealth == 7 && Files.exists(baseTracerDir.resolve("juiceclient.properties"))
					&& !Files.exists(baseTracerDir.resolve("basetracer.properties")), "Base Tracer settings didn't carry over");

			// The light sources rule can't go missing, whatever is in the file.
			Path noLightDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(noLightDir.resolve("juiceclient.properties"), "ruleCount=0\n");
			check(JuiceClientConfig.load(noLightDir).rules.getFirst().lightSources, "Light sources rule missing");

			// Every id in the default rules has to exist, since unknown ids are ignored quietly.
			for (BaseRule rule : BaseRule.defaults()) {
				check(rule.blocks().size() == rule.blockIds().size(), "Unknown block in default rule " + rule.name + ": " + rule.blockIds());
				check(rule.entityChoiceCount() == rule.entityIds().size(), "Unknown entity in default rule " + rule.name + ": " + rule.entityIds());
			}

			// Files from before entity rules get them, ahead of Custom, once.
			Path noEntityDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(noEntityDir.resolve("juiceclient.properties"), "ruleCount=2\nrule.0.name=Redstone\nrule.1.name=Custom\ncustomRuleOffered=true\n");
			JuiceClientConfig gainedEntities = JuiceClientConfig.load(noEntityDir);
			List<String> names = gainedEntities.rules.stream().map(rule -> rule.name).toList();
			check(names.equals(List.of("Light Sources", "Redstone", "Player Entities", "Pets & Named Mobs", "Custom")), "Entity rules not added in place: " + names);
			check(gainedEntities.rules.get(0).priority == 1 && gainedEntities.rules.get(1).priority == BaseRule.DEFAULT_PRIORITY, "Older rules should get their default priority");
			gainedEntities.rules.removeIf(rule -> rule.name.equals("Player Entities"));
			gainedEntities.save();
			check(JuiceClientConfig.load(noEntityDir).rules.stream().noneMatch(rule -> rule.name.equals("Player Entities")), "Deleted entity rule came back");

			// With no files at all, the defaults apply.
			Path emptyDir = Files.createTempDirectory("juiceclient-config");
			JuiceClientConfig defaults = JuiceClientConfig.load(emptyDir);
			check(defaults.isExcluded(Blocks.LAVA), "Default exclusions missing");
			check(defaults.showTracers && defaults.showChunkHighlights && defaults.tracerMode == TracerMode.NEAREST_PER_CHUNK, "Wrong default tracer settings");

			// A properties file from before tracerMode keeps its old on/off choice.
			Path oldPropertiesDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(oldPropertiesDir.resolve("juiceclient.properties"), "tracerPerSource=true\n");
			check(JuiceClientConfig.load(oldPropertiesDir).tracerMode == TracerMode.EVERY_SOURCE, "Old tracerPerSource not migrated");

			// Settings from when the mod was called Light Tracer move to the new file, rules included.
			Path oldNameDir = Files.createTempDirectory("juiceclient-config");
			Files.writeString(oldNameDir.resolve("lighttracer.properties"), "lineWidth=7.0\nruleCount=1\nrule.0.name=Mine\nrule.0.blocks=minecraft:sponge\n");
			JuiceClientConfig renamed = JuiceClientConfig.load(oldNameDir);
			check(renamed.lineWidth == 7.0F && renamed.rules.stream().anyMatch(rule -> rule.name.equals("Mine")), "Settings under the old name not migrated");
			check(!Files.exists(oldNameDir.resolve("lighttracer.properties")), "Old settings file not removed");
			check(JuiceClientConfig.load(oldNameDir).lineWidth == 7.0F, "Migrated settings lost on reload");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void testSectionToggles(ClientGameTestContext context) {
		// Every section has a key, and none is bound until chosen.
		for (SectionToggle section : SectionToggle.values()) {
			check(context.computeOnClient(client -> java.util.Arrays.stream(client.options.keyMappings)
					.anyMatch(key -> key.getName().equals(section.keyName()) && key.isUnbound())), "There should be an unbound key for " + section);
		}

		// Searching the controls for "Juice Client" finds every one of this mod's keys, as Controlling matches names.
		check(context.computeOnClient(client -> java.util.Arrays.stream(client.options.keyMappings)
				.filter(key -> key.getName().startsWith("key.juiceclient."))
				.allMatch(key -> net.minecraft.network.chat.Component.translatable(key.getName()).getString().toLowerCase(java.util.Locale.ROOT).contains("juice client"))),
				"Every key's name should contain \"Juice Client\"");

		// Each section's title shows its key: unbound at first, then whatever it's set to.
		for (SectionToggle section : SectionToggle.values()) {
			check(context.computeOnClient(client -> com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section." + section.keyName().substring("key.juiceclient.section.".length())) != null),
					"The " + section + " section should find its key");
		}

		check(context.computeOnClient(client -> com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.xray").getName().equals("key.juiceclient.xray")
				&& com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.appearance") == null), "X-Ray should show its key, and Appearance none");
		check(context.computeOnClient(client -> com.juiceclient.JuiceClientConfigScreen.sectionKeyLabel(
				com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.bases")).getString().equals("[No Key]")), "An unbound section should say so");
		context.runOnClient(client -> {
			KeyMapping bases = com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.bases");
			bases.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_B));
			KeyMapping.resetMapping();
		});
		check(context.computeOnClient(client -> com.juiceclient.JuiceClientConfigScreen.sectionKeyLabel(
				com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.bases")).getString().equals("[B]")), "A bound section should show its key");
		context.setScreen(() -> new JuiceClientModMenu().getModConfigScreenFactory().create(null));
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_section_keys");
		// The Tools section, grouped under its sub-headings.
		for (int i = 1; i <= 3; i++) {
			int step = i;
			context.runOnClient(client -> client.gui.screen().children().stream()
					.filter(child -> child instanceof net.minecraft.client.gui.components.OptionsList)
					.map(child -> (net.minecraft.client.gui.components.OptionsList) child)
					.forEach(list -> list.setScrollAmount(list.maxScrollAmount() - (3 - step) * 140)));
			context.waitTicks(2);
			context.takeScreenshot("juiceclient_tools_" + step);
		}
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			com.juiceclient.JuiceClientConfigScreen.sectionKey(client.options, "options.juiceclient.section.bases").setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
		});

		// Off remembers what was on, and on brings back just that.
		JuiceClientConfig config = new JuiceClientConfig();
		config.showHostileMobs = false;
		config.mobWarning = true;
		check(!SectionToggle.MOBS.toggle(config) && !config.showHostileMobs && !config.mobWarning, "Mobs should turn off");
		check(SectionToggle.MOBS.toggle(config) && !config.showHostileMobs && config.mobWarning, "Mobs should come back as they were");

		// With nothing remembered, on turns the whole section on.
		config.smartTool = false;
		config.lavaGuard = false;
		config.fallGuard = false;
		config.hotbarFill = false;
		config.autoEat = false;
		config.takeAll = false;
		config.autoTotem = false;
		config.autoArmor = false;
		config.autoDrop = false;
		config.autoGap = false;
		config.antiDrop = false;
		config.autoWeapon = false;
		config.sortButtons = false;
		config.trajectories = false;
		config.autoClutch = false;
		config.elytraSwap = false;
		config.autoSwim = false;
		check(SectionToggle.TOOLS.toggle(config) && config.elytraSwap && config.autoSwim && config.smartTool && config.lavaGuard && config.fallGuard && config.hotbarFill && config.autoEat && config.takeAll && config.autoArmor && config.autoWeapon && config.sortButtons
				&& config.trajectories && config.autoDrop && config.antiDrop && config.autoClutch && config.autoGap, "Tools should all turn on");
		SectionToggle.forgetAll();
	}

	private static void testPlayerAlerts() {
		PlayerAlerts alerts = new PlayerAlerts();
		java.util.UUID steve = java.util.UUID.randomUUID();
		java.util.UUID alex = java.util.UUID.randomUUID();
		check(alerts.update(java.util.Map.of()) == null, "No players, no alert");
		check(alerts.update(java.util.Map.of(steve, "Steve")).getString().equals("Steve came into range"), "Steve arriving should be announced");
		check(alerts.update(java.util.Map.of(steve, "Steve")) == null, "Steve staying shouldn't be announced again");

		java.util.Map<java.util.UUID, String> both = new java.util.LinkedHashMap<>();
		both.put(steve, "Steve");
		both.put(alex, "Alex");
		check(alerts.update(both).getString().equals("Alex came into range"), "Only the new player should be announced");
		check(alerts.update(java.util.Map.of(alex, "Alex")).getString().equals("Steve went out of range"), "Steve leaving should be announced");

		String swap = alerts.update(java.util.Map.of(steve, "Steve")).getString();
		check(swap.equals("Steve came into range  ·  Alex went out of range"), "Arriving and leaving together should share one alert, not: " + swap);
	}

	/** In a world of its own, since it ends with leaving it. */
	private static void testAutoLogout(ClientGameTestContext context) {
		check(!JuiceClient.CONFIG.autoLogout && !new JuiceClientConfig().autoLogout, "Auto log out should start off");
		TestSingleplayerContext singleplayer = context.worldBuilder().create();
		singleplayer.getConnection().waitForChunksDownload();

		// Off: someone in range changes nothing.
		addFakePlayer(context, 1001, java.util.UUID.randomUUID(), "Stranger");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.level != null), "Auto log out shouldn't act while off");
		context.runOnClient(client -> client.level.removeEntity(1001, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED));

		// On: neither the player alone, nor a friend, nor an NPC.
		addFakePlayer(context, 1002, java.util.UUID.randomUUID(), "Buddy");
		addFakePlayer(context, 1003, new java.util.UUID(0x2000L, 0x8000000000000000L), "Shopkeeper");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setFriend("Buddy", true);
			JuiceClient.CONFIG.autoLogout = true;
		});
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.level != null && JuiceClient.CONFIG.autoLogout), "Friends and NPCs shouldn't log you out");

		// A stranger does, and it's then off, in the saved settings too.
		addFakePlayer(context, 1004, java.util.UUID.randomUUID(), "Stranger");
		context.waitFor(client -> client.level == null && client.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen, TIMEOUT_TICKS);
		context.waitTicks(5);
		context.takeScreenshot("juiceclient_auto_logout");
		check(!JuiceClient.CONFIG.autoLogout && !JuiceClientConfig.load(FabricLoader.getInstance().getConfigDir()).autoLogout, "Auto log out should turn itself off");
		context.runOnClient(client -> {
			JuiceClient.CONFIG.setFriend("Buddy", false);
			JuiceClient.CONFIG.save();
		});
		context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
	}

	private static void addFakePlayer(ClientGameTestContext context, int id, java.util.UUID uuid, String name) {
		context.runOnClient(client -> {
			var player = new net.minecraft.client.player.RemotePlayer(client.level, new com.mojang.authlib.GameProfile(uuid, name));
			player.setId(id);
			player.setPos(client.player.position().add(12, 0, 0));
			client.level.addEntity(player);
		});
	}

	private static void testColorValidation() {
		assertTrue(JuiceClientConfig.isValidColor("FFFFD000"));
		assertTrue(!JuiceClientConfig.isValidColor("FFD000"));
		assertTrue(!JuiceClientConfig.isValidColor("GGGGGGGG"));
		assertTrue(!JuiceClientConfig.isValidColor(null));
	}

	private static void assertTrue(boolean condition) {
		if (!condition) {
			throw new AssertionError("Color validation failed");
		}
	}

	private static void awaitSource(ClientGameTestContext context, BlockPos pos, boolean expected) {
		try {
			context.waitFor(client -> JuiceClient.TRACKER.isSource(pos) == expected, TIMEOUT_TICKS);
		} catch (AssertionError e) {
			throw new AssertionError(context.computeOnClient(client -> "Expected isSource=%s at %s, client sees %s, hasChunk=%s, trackedChunks=%d, playerAt=%s".formatted(
					expected,
					pos,
					client.level.getBlockState(pos),
					client.level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4),
					JuiceClient.TRACKER.chunkCount(),
					client.player.blockPosition()
			)), e);
		}
	}

	private static void assertNotSource(ClientGameTestContext context, BlockPos pos) {
		if (context.computeOnClient(client -> JuiceClient.TRACKER.isSource(pos))) {
			throw new AssertionError("Should not be tracked: " + pos);
		}
	}
}
