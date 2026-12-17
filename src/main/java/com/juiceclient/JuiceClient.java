package com.juiceclient;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;

public class JuiceClient implements ClientModInitializer {
	public static final String MOD_ID = "juiceclient";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final int PRUNE_INTERVAL_TICKS = 20;
	/** Often enough to follow pets around, while staying cheap with thousands of entities. */
	private static final int ENTITY_INTERVAL_TICKS = 10;
	/** How far past the render distance the client keeps chunks; see ClientChunkCache#calculateStorageRange. */
	private static final int CHUNK_STORAGE_MARGIN = 3;
	public static final JuiceClientConfig CONFIG = JuiceClientConfig.load(FabricLoader.getInstance().getConfigDir());
	public static final BaseTracker TRACKER = new BaseTracker(CONFIG);
	public static final JuiceClientRenderer RENDERER = new JuiceClientRenderer(TRACKER, CONFIG);
	public static final ModuleSplash SPLASH = new ModuleSplash();
	public static final MobWarning MOB_WARNING = new MobWarning();
	public static final PlayerAlerts PLAYER_ALERTS = new PlayerAlerts();
	public static final DroppedItems DROPPED_ITEMS = new DroppedItems();
	public static final NameTags NAME_TAGS = new NameTags();
	public static final LogoutSpots LOGOUT_SPOTS = new LogoutSpots();
	public static final TrapEsp TRAP_ESP = new TrapEsp();

	public static void rescanLoadedChunks() {
		Minecraft client = Minecraft.getInstance();

		if (client.level != null && client.player != null) {
			TRACKER.rescan(client.level, client.player.chunkPosition(), client.options.getEffectiveRenderDistance() + CHUNK_STORAGE_MARGIN);
		}
	}

	/** For screens to call on their way out, so a rule being edited doesn't rescan on every change. */
	public static void applyRuleChanges() {
		if (CONFIG.consumeRulesChanged()) {
			CONFIG.save();
			rescanLoadedChunks();
		}
	}

	/** Whether the X-Ray key was down at the last tick, for {@link #sharedKeyPressed}. */
	private static boolean xrayKeyWasDown;

	/**
	 * Whether a key was just pressed, even when a vanilla binding shares it. The game only passes a shared key to
	 * one of its bindings, and X, X-Ray's default, is also vanilla's Load Hotbar Activator. So a keyboard key is also
	 * read directly, while no screen is open so that typing doesn't count.
	 */
	/** Whether the advancements screen was open at the end of the last tick, to tell when it has just opened. */
	private static boolean advancementsWasOpen;

	private static boolean sharedKeyPressed(Minecraft client, KeyMapping mapping) {
		boolean clicked = false;

		while (mapping.consumeClick()) {
			clicked = true;
		}

		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
		boolean down = key.getType() == InputConstants.Type.KEYSYM && key.getValue() != InputConstants.UNKNOWN.getValue()
				&& client.gui.screen() == null && InputConstants.isKeyDown(client.getWindow(), key.getValue());
		boolean pressed = down && !xrayKeyWasDown;
		xrayKeyWasDown = down;
		return (clicked || pressed) && !ChatKeys.claims(client, mapping);
	}

	@Override
	public void onInitializeClient() {
		SettingsTransfer.migrateOldName();
		KeyBackup.restoreIfDropped();
		AreaSave.register();
		Friends.register();
		EnchantDescriptions.register();
		MapPreview.register();
		ClientChunkEvents.CHUNK_LOAD.register(TRACKER::chunkLoaded);
		ClientChunkEvents.CHUNK_UNLOAD.register(TRACKER::chunkUnloaded);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TRACKER.clear());

		LevelExtractionEvents.END_EXTRACTION.register(RENDERER::extract);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "labels"), (graphics, deltaTracker) -> RENDERER.renderLabels(graphics));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "splash"), (graphics, deltaTracker) -> SPLASH.render(graphics));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "armor_status"), (graphics, deltaTracker) -> ArmorStatus.render(graphics));
		// The armor slots show what the armor bar did, and more.
		HudElementRegistry.replaceElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.ARMOR_BAR, armorBar -> (graphics, deltaTracker) -> {
			if (!ArmorStatus.replacesArmorBar()) {
				armorBar.extractRenderState(graphics, deltaTracker);
			}
		});

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		KeyMapping toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.toggle",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_EQUAL,
				category
		));

		KeyMapping freeLookKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.freeLook",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_R,
				category
		));

		KeyMapping xrayKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.xray",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_X,
				category
		));

		KeyMapping fullBrightKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.fullBright",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_G,
				category
		));

		// L is also the game's Advancements key; the two share it.
		KeyMapping settingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.openSettings",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_L,
				category
		));

		KeyMapping quickUseKey = QuickUse.key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.quickUse",
				InputConstants.Type.MOUSE,
				GLFW.GLFW_MOUSE_BUTTON_MIDDLE,
				category
		));

		// C is also the game's Save Hotbar Activator, which only does anything in creative.
		Zoom.key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.zoom",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_Z,
				category
		));

		KeyMapping elytraSwapKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.elytraSwap",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_B,
				category
		));

		KeyMapping hotbarSwapKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.hotbarSwap",
				InputConstants.Type.KEYSYM,
				InputConstants.UNKNOWN.getValue(),
				category
		));

		AutoClicker.key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.juiceclient.autoClicker",
				InputConstants.Type.KEYSYM,
				InputConstants.UNKNOWN.getValue(),
				category
		));

		ChatKeys.register(category);

		java.util.Map<SectionToggle, KeyMapping> sectionKeys = new java.util.EnumMap<>(SectionToggle.class);

		for (SectionToggle section : SectionToggle.values()) {
			sectionKeys.put(section, KeyMappingHelper.registerKeyMapping(new KeyMapping(
					section.keyName(),
					InputConstants.Type.KEYSYM,
					InputConstants.UNKNOWN.getValue(),
					category
			)));
		}

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			TakeAll.addButton(screen);
			Sorter.addButtons(screen);
		});
		ClientTickEvents.START_CLIENT_TICK.register(FreeLook::tick);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// Ctrl and a key a chat key has: the chat key's, not the other key's on it.
			ChatKeys.dropClaimed(client);

			while (freeLookKey.consumeClick()) {
				FreeLook.toggle(client);

				if (client.player != null) {
					client.player.sendOverlayMessage(Component.translatable(FreeLook.isActive() ? "message.juiceclient.freeLook.enabled" : "message.juiceclient.freeLook.disabled"));
				}
			}

			if (client.level != null && client.level.getGameTime() % PRUNE_INTERVAL_TICKS == 0) {
				TRACKER.pruneUnloaded(client.level);
			}

			if (client.level != null && client.level.getGameTime() % ENTITY_INTERVAL_TICKS == 0) {
				TRACKER.updateEntities(client.level, client.level.entitiesForRendering());
			}

			if (sharedKeyPressed(client, xrayKey)) {
				CONFIG.xrayEnabled = !CONFIG.xrayEnabled;
				CONFIG.save();

				if (client.player != null) {
					String key = !CONFIG.xrayEnabled ? "message.juiceclient.xray.disabled" : CONFIG.enabled ? "message.juiceclient.xray.enabled" : "message.juiceclient.xray.modOff";
					client.player.sendOverlayMessage(Component.translatable(key));
				}
			}

			SPLASH.tick(client);
			MOB_WARNING.tick(client);
			PLAYER_ALERTS.tick(client);
			AutoLogout.tick(client);
			DROPPED_ITEMS.tick(client.level);
			SmartTool.tick(client);
			LavaGuard.tick(client);
			HotbarFill.tick(client);
			HotbarSwap.tick(client);
			AutoSwim.tick(client);
			AutoClicker.tick(client);
			HeldUse.tick(client);
			TakeAll.tick(client);
			Sorter.tick(client);
			// The totem first: low on health, it goes in before a meal starts, which some servers won't take a swap during.
			AutoTotem.tick(client);
			AutoEat.tick(client);
			AutoArmor.tick(client);
			AutoDrop.tick(client);
			AutoWeapon.tick(client);
			AutoClutch.tick(client);
			NAME_TAGS.tick(client);
			LOGOUT_SPOTS.tick(client);
			TRAP_ESP.tick(client);
			AreaSave.tick(client);
			ChatKeys.tick(client);
			Zoom.tick(client);

			while (fullBrightKey.consumeClick()) {
				CONFIG.fullBright = !CONFIG.fullBright;
				CONFIG.save();

				if (client.player != null) {
					String key = !CONFIG.fullBright ? "message.juiceclient.fullBright.disabled" : CONFIG.enabled ? "message.juiceclient.fullBright.enabled" : "message.juiceclient.fullBright.modOff";
					client.player.sendOverlayMessage(Component.translatable(key));
				}
			}

			while (settingsKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new JuiceClientConfigScreen(null));
				}
			}

			// Sharing a key with Advancements, as L does by default, the game passes the press to Advancements alone.
			// The settings come first: the advancements screen it just opened is swapped for them.
			if (client.gui.screen() instanceof net.minecraft.client.gui.screens.advancements.AdvancementsScreen && !advancementsWasOpen
					&& !settingsKey.isUnbound() && KeyMappingHelper.getBoundKeyOf(settingsKey).equals(KeyMappingHelper.getBoundKeyOf(client.options.keyAdvancements))) {
				client.gui.setScreen(new JuiceClientConfigScreen(null));
			}

			advancementsWasOpen = client.gui.screen() instanceof net.minecraft.client.gui.screens.advancements.AdvancementsScreen;

			while (quickUseKey.consumeClick()) {
				QuickUse.press(client);
			}

			while (elytraSwapKey.consumeClick()) {
				ElytraSwap.press(client);
			}

			while (hotbarSwapKey.consumeClick()) {
				HotbarSwap.press(client);
			}

			while (toggleKey.consumeClick()) {
				CONFIG.enabled = !CONFIG.enabled;
				CONFIG.save();

				if (client.player != null) {
					client.player.sendOverlayMessage(Component.translatable(CONFIG.enabled ? "message.juiceclient.enabled" : "message.juiceclient.disabled"));
				}
			}

			sectionKeys.forEach((section, key) -> {
				while (key.consumeClick()) {
					boolean on = section.toggle(CONFIG);
					CONFIG.save();

					if (client.player != null) {
						String message = !on ? "message.juiceclient.section.off" : CONFIG.enabled ? "message.juiceclient.section.on" : "message.juiceclient.section.modOff";
						client.player.sendOverlayMessage(Component.translatable(message, section.label()));
					}
				}
			});

			XRay.update(client);
			FullBright.tick(client);
		});
	}
}
