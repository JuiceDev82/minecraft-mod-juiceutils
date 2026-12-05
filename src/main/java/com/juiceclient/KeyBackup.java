package com.juiceclient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;

/**
 * Keeps a copy of the mod's keys next to its settings. The game keeps every key in its options file, but drops the keys
 * of mods that aren't loaded when it saves that file, so starting the game once without this mod would lose them. As
 * the mod starts, before the game reads its options, keys missing from the options file are put back from the copy.
 */
public final class KeyBackup {
	private static final String FILE_NAME = "juiceclient-keys.properties";
	private static final String MOD_KEY_PREFIX = "key.juiceclient.";
	/** How the options file names a key. */
	private static final String OPTIONS_PREFIX = "key_";

	private KeyBackup() {
	}

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	private static Path optionsFile() {
		return FabricLoader.getInstance().getGameDir().resolve("options.txt");
	}

	/** Puts the copied keys back into the options file when none of the mod's keys are in it. */
	public static void restoreIfDropped() {
		restoreIfDropped(optionsFile(), file());
	}

	/** Returns how many keys were put back. */
	public static int restoreIfDropped(Path options, Path backup) {
		try {
			if (!Files.isRegularFile(options) || !Files.isRegularFile(backup)) {
				return 0;
			}

			List<String> lines = new ArrayList<>(Files.readAllLines(options));

			// Any of them there, and the file is as the player last left it: nothing to put back.
			if (lines.stream().anyMatch(line -> line.startsWith(OPTIONS_PREFIX + MOD_KEY_PREFIX))) {
				return 0;
			}

			Properties keys = new Properties();

			try (Reader reader = Files.newBufferedReader(backup)) {
				keys.load(reader);
			}

			int restored = 0;

			for (String name : keys.stringPropertyNames()) {
				if (name.startsWith(MOD_KEY_PREFIX)) {
					lines.add(OPTIONS_PREFIX + name + ":" + keys.getProperty(name));
					restored++;
				}
			}

			if (restored > 0) {
				Files.write(options, lines);
				JuiceClient.LOGGER.info("Put back {} of the mod's keys, dropped from {} while the mod wasn't loaded", restored, options);
			}

			return restored;
		} catch (IOException e) {
			JuiceClient.LOGGER.warn("Failed to put the mod's keys back in {}", options, e);
			return 0;
		}
	}

	/** Copies the mod's keys as they are now, called whenever the game saves its options. */
	public static void save(Options options) {
		Properties keys = new Properties();

		for (KeyMapping mapping : options.keyMappings) {
			if (mapping.getName().startsWith(MOD_KEY_PREFIX)) {
				keys.setProperty(mapping.getName(), mapping.saveString());
			}
		}

		if (keys.isEmpty()) {
			return;
		}

		try (Writer writer = Files.newBufferedWriter(file())) {
			keys.store(writer, "Juice Client keys, copied from options.txt to put back should the game drop them. Change keys in-game under Options > Controls.");
		} catch (IOException e) {
			JuiceClient.LOGGER.warn("Failed to save a copy of the mod's keys to {}", file(), e);
		}
	}
}
