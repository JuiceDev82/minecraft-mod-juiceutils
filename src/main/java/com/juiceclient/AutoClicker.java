package com.juiceclient;

import java.util.Random;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

/**
 * Clicks the attack or use button for the player, each time after a new random wait of up to the chosen time. The
 * click is the game's own, as if the button was pressed. Waits while a screen is open. Whether it's running isn't
 * saved, and it stops when the player clicks for themselves or leaves the world, so that joining one never starts clicking by itself.
 */
public final class AutoClicker {
	/** The longest waits to choose from, in ticks: finer steps where they're short. */
	private static final int[] INTERVALS = {2, 4, 6, 8, 10, 15, 20, 30, 40, 60, 80, 100, 150, 200, 300, 400, 600, 900, 1200, 2400, 6000};
	private static final int TICKS_PER_SECOND = 20;
	public static KeyMapping key;
	private static final Random random = new Random();
	private static boolean running;
	/** Ticks until the next click. */
	private static int wait;
	private static int clicks;

	private AutoClicker() {
	}

	public static void tick(Minecraft client) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (client.player == null) {
			running = false;
			return;
		}

		while (key.consumeClick()) {
			setRunning(!running);
			client.player.sendOverlayMessage(running && !config.enabled ? Component.translatable("message.juiceclient.autoClicker.modOff")
					: running ? Component.translatable("message.juiceclient.autoClicker.started", buttonLabel(config.autoClickerRight), intervalLabel(config.autoClickerInterval))
					: Component.translatable("message.juiceclient.autoClicker.stopped"));
		}

		if (!running || !config.enabled || client.gui.screen() != null || !client.player.isAlive()) {
			return;
		}

		// Also when the time was made shorter meanwhile.
		wait = Math.min(wait, config.autoClickerInterval);

		if (--wait > 0) {
			return;
		}

		wait = nextWait(random, config.autoClickerInterval);
		KeyMapping button = config.autoClickerRight ? client.options.keyUse : client.options.keyAttack;

		if (!button.isUnbound()) {
			KeyMapping.click(KeyMappingHelper.getBoundKeyOf(button));
			clicks++;
		}
	}

	/** The player pressed a mouse button, outside any screen: the left or right one stops the clicking. */
	public static void onMousePressed(Minecraft client, int button) {
		// Not when it's the key that starts and stops it, which would then start it right back up.
		if (!running || client.player == null || button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT
				|| key.matches(InputConstants.Type.MOUSE.getOrCreate(button))) {
			return;
		}

		running = false;
		client.player.sendOverlayMessage(Component.translatable("message.juiceclient.autoClicker.stopped"));
	}

	/** A random wait in ticks, from one up to the longest chosen. */
	public static int nextWait(Random random, int longest) {
		return 1 + random.nextInt(Math.max(1, longest));
	}

	public static boolean isRunning() {
		return running;
	}

	public static void setRunning(boolean run) {
		running = run;
		wait = nextWait(random, JuiceClient.CONFIG.autoClickerInterval);
	}

	public static int intervalCount() {
		return INTERVALS.length;
	}

	public static int interval(int step) {
		return INTERVALS[Mth.clamp(step, 0, INTERVALS.length - 1)];
	}

	/** The step of an interval, or of the next longer one for one that isn't among them. */
	public static int step(int interval) {
		int step = 0;

		while (step < INTERVALS.length - 1 && INTERVALS[step] < interval) {
			step++;
		}

		return step;
	}

	/** Such as "0.5s" or "2m". */
	public static Component intervalLabel(int ticks) {
		int minute = 60 * TICKS_PER_SECOND;
		return ticks >= minute && ticks % minute == 0 ? Component.translatable("options.juiceclient.autoClickerInterval.minutes", ticks / minute)
				: Component.translatable("options.juiceclient.autoClickerInterval.seconds", java.math.BigDecimal.valueOf(ticks)
						.divide(java.math.BigDecimal.valueOf(TICKS_PER_SECOND)).stripTrailingZeros().toPlainString());
	}

	public static Component buttonLabel(boolean right) {
		return Component.translatable(right ? "options.juiceclient.autoClickerButton.right" : "options.juiceclient.autoClickerButton.left");
	}

	/** How many clicks were made, for tests. */
	public static int clicks() {
		return clicks;
	}
}
