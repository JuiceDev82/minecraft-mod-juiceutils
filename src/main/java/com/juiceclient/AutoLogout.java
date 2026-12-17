package com.juiceclient;

import java.util.Comparator;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Leaves the server as soon as another player who isn't a friend is in range, the same range as {@link PlayerAlerts}.
 * Off at first, and turns itself off once it has acted: otherwise rejoining with someone still there, or at a busy
 * spawn, would log out again before it could be turned off.
 */
public final class AutoLogout {
	private AutoLogout() {
	}

	public static void tick(Minecraft client) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		ClientPacketListener connection = client.getConnection();

		if (!config.enabled || !config.autoLogout || client.level == null || client.player == null || connection == null) {
			return;
		}

		Player other = nearest(client);

		if (other == null) {
			return;
		}

		String name = other.getName().getString();
		int distance = Math.round(other.distanceTo(client.player));
		config.autoLogout = false;
		config.save();
		JuiceClient.LOGGER.info("Auto Log Out: {} came into range, {} blocks away", name, distance);
		// The game shows the reason on its disconnected screen.
		connection.getConnection().disconnect(Component.translatable("message.juiceclient.autoLogout", name, distance));
	}

	/** The nearest player to leave because of, or null when there's nobody but friends and NPCs. */
	private static @Nullable Player nearest(Minecraft client) {
		LocalPlayer self = client.player;
		return client.level.players().stream()
				.filter(player -> PlayerAlerts.isOtherPlayer(player, self) && !JuiceClient.CONFIG.isFriend(player.getGameProfile().name()))
				.min(Comparator.comparingDouble(self::distanceToSqr))
				.orElse(null);
	}
}
