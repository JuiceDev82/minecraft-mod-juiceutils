package com.juiceclient;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Tidies the chat: hides messages holding words or phrases you choose, shows a message repeated straight after itself
 * once with a count, and can put the time before each message.
 */
public final class ChatFilter {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private static int hidden;
	private static @Nullable Component lastShown;

	private ChatFilter() {
	}

	/** The words and phrases from the comma-separated list, trimmed and in lower case. */
	public static List<String> words(String list) {
		return Arrays.stream(list.split(",")).map(word -> word.trim().toLowerCase(Locale.ROOT)).filter(word -> !word.isEmpty()).toList();
	}

	/** Whether a message holds any of the words, ignoring case. */
	public static boolean hides(String message, JuiceClientConfig config) {
		if (!config.chatFilter) {
			return false;
		}

		String text = message.toLowerCase(Locale.ROOT);
		return words(config.chatFilterWords).stream().anyMatch(text::contains);
	}

	/** The message as shown: with the time before it, if chosen, and how many times it came in a row, after it. */
	public static Component shown(Component message, int count, JuiceClientConfig config) {
		MutableComponent shown = Component.empty();

		if (config.chatTimestamps) {
			shown.append(Component.literal("[" + LocalTime.now().format(TIME) + "] ").withStyle(ChatFormatting.GRAY));
		}

		shown.append(message);

		if (count > 1) {
			shown.append(Component.literal(" (x" + count + ")").withStyle(ChatFormatting.GRAY));
		}

		return shown;
	}

	public static void countHidden() {
		hidden++;
	}

	/** How many messages were hidden, for tests. */
	public static int hidden() {
		return hidden;
	}

	public static void setLastShown(Component message) {
		lastShown = message;
	}

	/** The last message added to the chat as shown, for tests. */
	public static @Nullable Component lastShown() {
		return lastShown;
	}
}
