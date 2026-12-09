package com.juiceclient;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;

/**
 * Keys that each write a message or command of the player's choosing, such as /sell: sent straight away, or put in the
 * chat box to finish first. None are bound to start with. By default each only works with Ctrl held, as Ctrl and its
 * key; what the key does in the game happens too, so keys used for nothing else suit best. A sent one waits a second
 * before the next, so that holding or mashing a key can't flood the server.
 */
public final class ChatKeys {
	public static final int COUNT = 5;
	/** The least time between two sent, in ticks. */
	private static final int COOLDOWN_TICKS = 20;

	public static final KeyMapping[] keys = new KeyMapping[COUNT];
	private static long lastSent = Long.MIN_VALUE / 2;
	private static long ticks;
	/** Whether each key was down at the last tick, to tell when it's just been pressed. */
	private static final boolean[] wasDown = new boolean[COUNT];

	private ChatKeys() {
	}

	public static void register(KeyMapping.Category category) {
		for (int i = 0; i < COUNT; i++) {
			keys[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.juiceclient.chatKey" + (i + 1), InputConstants.Type.KEYSYM,
					InputConstants.UNKNOWN.getValue(), category));
		}
	}

	public static void tick(Minecraft client) {
		ticks++;
		JuiceClientConfig config = JuiceClient.CONFIG;

		for (int i = 0; i < COUNT; i++) {
			boolean clicked = false;

			while (keys[i].consumeClick()) {
				clicked = true;
			}

			// The game passes a key only to one of the bindings it's shared with, such as S and walking backwards, so a
			// keyboard key is read directly too, while no screen is open so that typing doesn't count.
			InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(keys[i]);
			boolean down = key.getType() == InputConstants.Type.KEYSYM && key.getValue() != InputConstants.UNKNOWN.getValue()
					&& client.gui.screen() == null && InputConstants.isKeyDown(client.getWindow(), key.getValue());
			boolean pressed = clicked || down && !wasDown[i];
			wasDown[i] = down;

			if (pressed && config.enabled && config.chatKeys && client.player != null && client.gui.screen() == null
					&& (!config.chatKeysCtrl || ctrlDown(client))) {
				use(client, config.chatKeyText[i].strip(), config.chatKeySend[i]);
			}
		}
	}

	/**
	 * Whether Ctrl and a chat key's key are taking a key from another Juice Client key bound to it: with Ctrl held, the
	 * chat key has it, so that H can toggle Full Bright while Ctrl and H write a command.
	 */
	public static boolean claims(Minecraft client, KeyMapping mapping) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (!config.enabled || !config.chatKeys || !config.chatKeysCtrl || mapping.isUnbound() || !ctrlDown(client)) {
			return false;
		}

		InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(mapping);

		for (int i = 0; i < COUNT; i++) {
			if (keys[i] != null && keys[i] != mapping && !config.chatKeyText[i].isBlank() && KeyMappingHelper.getBoundKeyOf(keys[i]).equals(bound)) {
				return true;
			}
		}

		return false;
	}

	/** Drops the presses of Juice Client's other keys that a chat key is taking, before they're acted on. */
	public static void dropClaimed(Minecraft client) {
		for (KeyMapping mapping : JuiceClientConfigScreen.modKeys(client.options)) {
			if (claims(client, mapping)) {
				while (mapping.consumeClick()) {
				}
			}
		}
	}

	private static boolean ctrlDown(Minecraft client) {
		return InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_LEFT_CONTROL) || InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_RIGHT_CONTROL);
	}

	/** Sends the text, or puts it in the chat box. Commands start with a slash, as typed. */
	public static void use(Minecraft client, String text, boolean send) {
		if (text.isEmpty() || client.player == null) {
			return;
		}

		if (!send) {
			// The plain chat box: the one for commands already starts with a slash.
			client.gui.openChatScreen(ChatComponent.ChatMethod.MESSAGE);

			if (client.gui.screen() instanceof ChatScreen chat) {
				chat.insertText(text, false);
			}

			return;
		}

		if (ticks - lastSent < COOLDOWN_TICKS) {
			return;
		}

		lastSent = ticks;
		client.gui.hud.getChat().addRecentChat(text);

		if (text.startsWith("/")) {
			client.player.connection.sendCommand(text.substring(1));
		} else {
			client.player.connection.sendChat(text);
		}
	}
}
