package com.juiceclient;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * Switches the hotbar between bar A and bar B, the two sets of Hotbar Slots. Each slot the new bar assigns is given
 * the best match from the inventory, and what was there goes where that came from. A slot the new bar assigns but has
 * nothing for in the inventory is emptied into the inventory; a slot it leaves unassigned is left as it is, so
 * something both bars use, such as a sword, can stay put. One slot is changed a tick, as with the other modules only
 * while no screen is open and nothing is being used.
 */
public final class HotbarSwap {
	/** The hotbar's first slot in the inventory menu. */
	private static final int MENU_HOTBAR_START = 36;

	private static boolean pending;
	/** Slots already dealt with in this swap, one bit each, so a slot that can't be changed isn't tried forever. */
	private static int done;
	private static int moved;
	private static boolean retried;

	private HotbarSwap() {
	}

	/** The Hotbar Swap key: switches to the other bar, then {@link #tick} moves the items over. */
	public static void press(Minecraft client) {
		LocalPlayer player = client.player;
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (player == null || !config.enabled) {
			return;
		}

		int next = config.hotbarBar == JuiceClientConfig.BAR_A ? JuiceClientConfig.BAR_B : JuiceClientConfig.BAR_A;

		if (!config.hasHotbarSlots(next)) {
			player.sendOverlayMessage(Component.translatable("message.juiceclient.hotbarSwap.empty", barName(next)).withStyle(ChatFormatting.RED));
			return;
		}

		config.hotbarBar = next;
		config.save();
		pending = true;
		done = 0;
		moved = 0;
		retried = false;
		player.sendOverlayMessage(Component.translatable("message.juiceclient.hotbarSwap.swapping", barName(next)).withStyle(ChatFormatting.YELLOW));
	}

	public static Component barName(int bar) {
		return Component.translatable(bar == JuiceClientConfig.BAR_B ? "options.juiceclient.hotbarBar.b" : "options.juiceclient.hotbarBar.a");
	}

	public static boolean isSwapping() {
		return pending;
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (!pending) {
			return;
		}

		if (player == null || client.gameMode == null || !config.enabled || player.isSpectator()) {
			pending = false;
			return;
		}

		if (!AutoEat.canMoveItems(client, player)) {
			return;
		}

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			if ((done & 1 << slot) != 0) {
				continue;
			}

			done |= 1 << slot;
			ItemStack stack = inventory.getItem(slot);

			if (config.hotbarSlotKind(slot) == HotbarSlotKind.NONE || config.hotbarSlotMatches(slot, stack)) {
				continue;
			}

			int from = HotbarFill.pick(player, slot);

			if (from >= 0) {
				// The main inventory has the same slot numbers in the inventory menu; the button is the hotbar slot.
				client.gameMode.handleContainerInput(player.inventoryMenu.containerId, from, slot, ContainerInput.SWAP, player);
			} else if (!stack.isEmpty()) {
				client.gameMode.handleContainerInput(player.inventoryMenu.containerId, MENU_HOTBAR_START + slot, 0, ContainerInput.QUICK_MOVE, player);
			} else {
				continue;
			}

			moved++;
			return;
		}

		// What bar B wants in one slot may have been in another hotbar slot, and only now gone into the inventory.
		if (!retried && moved > 0) {
			retried = true;
			done = 0;
			return;
		}

		pending = false;

		if (moved > 0) {
			InventoryClicks.finish(client, player);
		}

		player.sendOverlayMessage(Component.translatable("message.juiceclient.hotbarSwap.done", barName(config.hotbarBar)).withStyle(ChatFormatting.GREEN));
	}
}
