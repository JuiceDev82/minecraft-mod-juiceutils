package com.juiceclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Swims as soon as you're underwater and moving forward, without holding sprint: the game swims when you sprint with
 * your head underwater, so sprinting is started for you there. The game then keeps swimming or stops it by its own
 * rules, as when you surface onto land, stop moving or run low on food.
 */
public final class AutoSwim {
	private AutoSwim() {
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;

		if (!JuiceClient.CONFIG.enabled || !JuiceClient.CONFIG.autoSwim || player == null || client.gui.screen() != null) {
			return;
		}

		if (shouldStart(player)) {
			player.setSprinting(true);
		}
	}

	/** Underwater, moving forward and able to sprint, as the game asks of a player starting to swim, but not yet sprinting. */
	public static boolean shouldStart(LocalPlayer player) {
		return !player.isSprinting() && player.isUnderWater() && !player.isPassenger() && !player.isSpectator() && player.input.hasForwardImpulse()
				&& (player.getFoodData().hasEnoughFood() || player.getAbilities().mayfly) && !player.isUsingItem() && !player.isMobilityRestricted();
	}
}
