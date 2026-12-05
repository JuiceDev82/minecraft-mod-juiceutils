package com.juiceclient;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Stops the sounds chosen under Muted Sounds from playing, such as the thud of a big fall. Also keeps the sounds heard
 * lately, muted or not, so that the list can put them first: the easiest way to find a sound is to hear it, then open
 * the list.
 */
public final class SoundMute {
	/** Sounds heard within this long count as heard lately. */
	public static final long RECENT_MILLIS = 120_000;
	private static final int MAX_RECENT = 200;
	/** Each sound's id, with when it was last heard, the latest last. */
	private static final Map<Identifier, Long> heard = new LinkedHashMap<>();
	private static int muted;

	private SoundMute() {
	}

	/** Called as a sound is about to play. Returns whether it's muted. */
	public static boolean onPlay(SoundInstance sound) {
		Identifier id = sound.getIdentifier();

		synchronized (heard) {
			heard.remove(id);
			heard.put(id, System.currentTimeMillis());

			if (heard.size() > MAX_RECENT) {
				heard.remove(heard.keySet().iterator().next());
			}
		}

		JuiceClientConfig config = JuiceClient.CONFIG;

		if (config.enabled && config.soundMute && config.isSoundMuted(id)) {
			muted++;
			return true;
		}

		return false;
	}

	/** When a sound was last heard, or 0 if not lately. */
	public static long lastHeard(Identifier id) {
		synchronized (heard) {
			Long time = heard.get(id);
			return time == null || System.currentTimeMillis() - time > RECENT_MILLIS ? 0 : time;
		}
	}

	/** A sound's subtitle, such as "Player hurts", or null for a sound with none. */
	public static Component subtitle(Identifier id) {
		WeighedSoundEvents events = Minecraft.getInstance().getSoundManager().getSoundEvent(id);
		return events == null ? null : events.getSubtitle();
	}

	/** How many sounds were muted, for tests. */
	public static int mutedCount() {
		return muted;
	}
}
