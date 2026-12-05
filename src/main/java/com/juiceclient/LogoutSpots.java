package com.juiceclient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Marks where another player in range left the game, with their name and how long ago, until they come back or the
 * player changes world. A player who walks out of range stays on the player list, so isn't marked; one who leaves the
 * game drops off it at about the same time as out of sight.
 */
public final class LogoutSpots {
	/** Citizens-style NPCs use version 2 UUIDs, which real accounts never have. */
	private static final int NPC_UUID_VERSION = 2;
	/** How long after going out of sight a player can still drop off the player list and count as logged out. */
	public static final int GRACE_TICKS = 40;
	private static final int MAX_SPOTS = 64;

	/** Where a player was last seen, and whether they were on the player list then. */
	public record Sighting(String name, AABB box, boolean listed) {
	}

	private record Seen(Sighting sighting, int tick) {
	}

	public record Spot(UUID uuid, String name, AABB box, long timeMillis) {
	}

	private final Map<UUID, Seen> seen = new HashMap<>();
	private final Map<UUID, Spot> spots = new LinkedHashMap<>();
	private @Nullable ClientLevel level;
	private int ticks;

	public void tick(Minecraft client) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		ClientPacketListener connection = client.getConnection();

		if (client.level == null || client.player == null || connection == null || !config.enabled || !config.logoutSpots) {
			this.clear();
			return;
		}

		// A new world or dimension: the spots were somewhere else.
		if (client.level != this.level) {
			this.clear();
			this.level = client.level;
		}

		Map<UUID, Sighting> visible = new HashMap<>();

		for (Player player : client.level.players()) {
			if (player != client.player && player.getUUID().version() != NPC_UUID_VERSION && player.isAlive()) {
				visible.put(player.getUUID(), new Sighting(player.getName().getString(), player.getBoundingBox(), connection.getPlayerInfo(player.getUUID()) != null));
			}
		}

		this.update(visible, uuid -> connection.getPlayerInfo(uuid) != null, System.currentTimeMillis());
	}

	/**
	 * Takes the players in sight now and who is on the player list, and marks those gone from both since they were
	 * last seen. Players back on the list lose their spots.
	 */
	public void update(Map<UUID, Sighting> visible, Predicate<UUID> listed, long now) {
		this.ticks++;
		visible.forEach((uuid, sighting) -> this.seen.put(uuid, new Seen(sighting, this.ticks)));
		this.spots.keySet().removeIf(uuid -> visible.containsKey(uuid) || listed.test(uuid));

		for (Iterator<Map.Entry<UUID, Seen>> it = this.seen.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Seen> entry = it.next();
			UUID uuid = entry.getKey();
			Seen last = entry.getValue();

			if (visible.containsKey(uuid)) {
				continue;
			}

			// Only a player who was on the list can be told to have left it; some servers keep players off it.
			if (last.sighting().listed() && !listed.test(uuid)) {
				Sighting sighting = last.sighting();
				this.spots.put(uuid, new Spot(uuid, sighting.name(), sighting.box(), now));
				it.remove();
			} else if (this.ticks - last.tick() > GRACE_TICKS) {
				it.remove();
			}
		}

		// The oldest go first.
		while (this.spots.size() > MAX_SPOTS) {
			this.spots.remove(this.spots.keySet().iterator().next());
		}
	}

	public void clear() {
		this.seen.clear();
		this.spots.clear();
		this.level = null;
	}

	public List<Spot> spots() {
		return new ArrayList<>(this.spots.values());
	}

	/** "Name logged out 3m ago", for the label above a spot. */
	public static String label(Spot spot, long now) {
		long seconds = Math.max(0, (now - spot.timeMillis()) / 1000);
		String ago = seconds < 60 ? seconds + "s" : seconds < 3600 ? seconds / 60 + "m" : seconds / 3600 + "h " + seconds % 3600 / 60 + "m";
		return spot.name() + " logged out " + ago + " ago";
	}
}
