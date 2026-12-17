package com.juiceclient;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import net.minecraft.network.chat.Component;

/**
 * A key, unbound at first, that turns a whole section of the settings on or off. Off remembers which of the section's
 * switches were on, so that on brings back just those rather than everything.
 */
public enum SectionToggle {
	BASES("bases",
			flag(config -> config.espEnabled, (config, value) -> config.espEnabled = value),
			flag(config -> config.showChunkHighlights, (config, value) -> config.showChunkHighlights = value),
			flag(config -> config.showBlockHighlights, (config, value) -> config.showBlockHighlights = value),
			flag(config -> config.trapEsp, (config, value) -> config.trapEsp = value)),
	TRACERS("tracers",
			flag(config -> config.showTracers, (config, value) -> config.showTracers = value)),
	LABELS("labels",
			flag(config -> config.showLabels, (config, value) -> config.showLabels = value)),
	MOBS("mobs",
			flag(config -> config.showHostileMobs, (config, value) -> config.showHostileMobs = value),
			flag(config -> config.mobWarning, (config, value) -> config.mobWarning = value),
			flag(config -> config.mobTracers, (config, value) -> config.mobTracers = value)),
	// Auto Log Out isn't here: turning the section on with nothing remembered would turn it on too, and leave the server.
	PLAYERS("players",
			flag(config -> config.showPlayers, (config, value) -> config.showPlayers = value),
			flag(config -> config.playerAlerts, (config, value) -> config.playerAlerts = value),
			flag(config -> config.logoutSpots, (config, value) -> config.logoutSpots = value),
			flag(config -> config.enemyInfo, (config, value) -> config.enemyInfo = value)),
	ITEMS("items",
			flag(config -> config.showItems, (config, value) -> config.showItems = value)),
	NAME_TAGS("nameTags",
			flag(config -> config.nameTags, (config, value) -> config.nameTags = value)),
	TOOLS("tools",
			flag(config -> config.smartTool, (config, value) -> config.smartTool = value),
			flag(config -> config.lavaGuard, (config, value) -> config.lavaGuard = value),
			flag(config -> config.fallGuard, (config, value) -> config.fallGuard = value),
			flag(config -> config.hotbarFill, (config, value) -> config.hotbarFill = value),
			flag(config -> config.autoEat, (config, value) -> config.autoEat = value),
			flag(config -> config.autoGap, (config, value) -> config.autoGap = value),
			flag(config -> config.autoTotem, (config, value) -> config.autoTotem = value),
			flag(config -> config.autoArmor, (config, value) -> config.autoArmor = value),
			flag(config -> config.autoDrop, (config, value) -> config.autoDrop = value),
			flag(config -> config.antiDrop, (config, value) -> config.antiDrop = value),
			flag(config -> config.autoWeapon, (config, value) -> config.autoWeapon = value),
			flag(config -> config.takeAll, (config, value) -> config.takeAll = value),
			flag(config -> config.sortButtons, (config, value) -> config.sortButtons = value),
			flag(config -> config.trajectories, (config, value) -> config.trajectories = value),
			flag(config -> config.autoClutch, (config, value) -> config.autoClutch = value),
			flag(config -> config.elytraSwap, (config, value) -> config.elytraSwap = value),
			flag(config -> config.autoSwim, (config, value) -> config.autoSwim = value));

	private record Flag(Predicate<JuiceClientConfig> get, BiConsumer<JuiceClientConfig, Boolean> set) {
	}

	private final String id;
	private final List<Flag> flags;
	/** Which switches were on when the section was last turned off. */
	private boolean[] remembered;

	SectionToggle(String id, Flag... flags) {
		this.id = id;
		this.flags = List.of(flags);
	}

	private static Flag flag(Predicate<JuiceClientConfig> get, BiConsumer<JuiceClientConfig, Boolean> set) {
		return new Flag(get, set);
	}

	public String keyName() {
		return "key.juiceclient.section." + this.id;
	}

	public Component label() {
		return Component.translatable("options.juiceclient.section." + this.id);
	}

	/** Whether any of the section's switches is on. */
	public boolean isOn(JuiceClientConfig config) {
		return this.flags.stream().anyMatch(flag -> flag.get().test(config));
	}

	/** Turns the section off if any of it is on, otherwise back on. Returns whether it's now on. */
	public boolean toggle(JuiceClientConfig config) {
		if (this.isOn(config)) {
			this.remembered = new boolean[this.flags.size()];

			for (int i = 0; i < this.flags.size(); i++) {
				this.remembered[i] = this.flags.get(i).get().test(config);
				this.flags.get(i).set().accept(config, false);
			}

			return false;
		}

		for (int i = 0; i < this.flags.size(); i++) {
			// Nothing remembered, such as after a restart: everything on.
			this.flags.get(i).set().accept(config, this.remembered == null || this.remembered[i]);
		}

		this.remembered = null;
		return true;
	}

	/** Forgets what each section had on, for tests. */
	public static void forgetAll() {
		for (SectionToggle section : values()) {
			section.remembered = null;
		}
	}
}
