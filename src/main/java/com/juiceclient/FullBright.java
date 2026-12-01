package com.juiceclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Lights everything as if in full daylight, wherever it is: caves, the night and the Nether, and brightens the sky and
 * fog as Night Vision does. It also lifts the darkening from the Darkness effect and boss fights, and the fog from
 * Blindness and Darkness. Only what's drawn changes; the light levels mobs spawn by are the server's, as ever.
 * <p>
 * Shader packs, such as through Iris, light the world themselves and leave the game's lightmap aside, but most of
 * them brighten for Night Vision. So the player is also given a Night Vision effect of their own, never sent to the
 * server, with no icon or particles. A real one from a potion is left alone.
 */
public final class FullBright {
	/** The effect given, to tell it from a real one when taking it away. */
	private static MobEffectInstance given;

	private FullBright() {
	}

	public static boolean isActive() {
		return JuiceClient.CONFIG.enabled && JuiceClient.CONFIG.fullBright;
	}

	/** Gives or takes away the Night Vision effect, each tick, as the server can clear effects or a new player join. */
	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;

		if (player == null) {
			given = null;
			return;
		}

		MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);

		if (isActive()) {
			if (current == null) {
				given = new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, true, false, false);
				player.forceAddEffect(given, null);
			}
		} else if (current != null && current == given) {
			player.removeEffectNoUpdate(MobEffects.NIGHT_VISION);
			given = null;
		}
	}

	/** Whether the player's Night Vision is the one Full Bright gave, for tests. */
	public static boolean givesNightVision(LocalPlayer player) {
		return given != null && player.getEffect(MobEffects.NIGHT_VISION) == given;
	}
}
