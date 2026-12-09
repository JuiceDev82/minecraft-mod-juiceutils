package com.juiceclient;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

/**
 * Zooms in while the zoom key is held, by narrowing the field of view, with the mouse turning slower to match. The
 * mouse wheel zooms further in or out meanwhile, instead of changing the hotbar slot. Each press starts again from
 * the chosen zoom.
 */
public final class Zoom {
	/** Each notch of the wheel zooms by this much. */
	private static final double SCROLL_STEP = 1.25;
	/** Per tick, how much of the way to the target zoom is covered when easing. */
	private static final float EASE = 0.5F;
	public static KeyMapping key;
	private static boolean zooming;
	/** How many times closer things are brought, while the key is held. */
	private static double level = 4;
	/** The field of view is multiplied by this, now and at the last tick. */
	private static float factor = 1F;
	private static float oldFactor = 1F;

	private Zoom() {
	}

	public static void tick(Minecraft client) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		boolean down = config.enabled && client.player != null && keyDown(client);

		if (down && !zooming) {
			level = config.zoomLevel;
		}

		zooming = down;
		float target = zooming ? (float) (1.0 / level) : 1F;
		oldFactor = factor;
		factor = config.zoomSmooth ? factor + (target - factor) * EASE : target;

		// Close enough to land on it, rather than easing toward it forever.
		if (Math.abs(factor - target) < 0.001F) {
			factor = target;
		}
	}

	/**
	 * Whether the zoom key is held. A keyboard key is also read directly, as C, the default, is also the game's Save
	 * Hotbar Activator, and the game passes a shared key to one binding alone. Not while a screen is open.
	 */
	private static boolean keyDown(Minecraft client) {
		if (key == null || key.isUnbound() || client.gui.screen() != null || ChatKeys.claims(client, key)) {
			return false;
		}

		if (key.isDown()) {
			return true;
		}

		InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(key);
		return bound.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(client.getWindow(), bound.getValue());
	}

	public static boolean isZooming() {
		return zooming;
	}

	/** What the field of view is multiplied by this frame. */
	public static float fovFactor(float partialTick) {
		return Mth.lerp(partialTick, oldFactor, factor);
	}

	/** How much slower the mouse turns, to match the zoom. */
	public static double sensitivity() {
		return factor;
	}

	/** The mouse wheel while zooming: up zooms further in, down back out, as far as no zoom at all. */
	public static void scroll(double amount) {
		if (amount == 0) {
			return;
		}

		level = Mth.clamp(amount > 0 ? level * SCROLL_STEP : level / SCROLL_STEP, 1.0, JuiceClientConfig.MAX_ZOOM_LEVEL);
	}

	/** How many times closer things are brought while zooming, for tests. */
	public static double level() {
		return level;
	}
}
