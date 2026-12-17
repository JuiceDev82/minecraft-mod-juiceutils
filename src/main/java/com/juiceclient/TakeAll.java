package com.juiceclient;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import net.fabricmc.fabric.api.client.screen.v1.Screens;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.juiceclient.mixin.AbstractContainerScreenAccessor;

/**
 * Take All and Put All buttons on storage screens: chests, barrels, ender chests, shulker boxes, hoppers,
 * dispensers and droppers. They shift-click each slot in turn, sending the server just what shift-clicking them by
 * hand would. Each wait between slots is picked anew, from none up to the chosen delay, so there's no steady beat.
 * <p>
 * Partial stacks of the same thing are gathered into one first, as double-clicking one does by hand, and moved as one:
 * picked up, double-clicked, put back down and shift-clicked. Only when the other side has none of that thing, since a
 * double-click gathers from both sides.
 */
public final class TakeAll {
	private static final int BUTTON_WIDTH = 50;
	private static final int BUTTON_HEIGHT = 12;

	private static final Deque<Integer> queue = new ArrayDeque<>();
	private static int containerId = -1;
	private static int wait;
	private static boolean putting;
	/** The slots being moved from, which a double-click may gather from. */
	private static final Set<Integer> region = new HashSet<>();
	/** The slot partial stacks are being gathered into, or -1; and the click it's on. */
	private static int gathering = -1;
	private static int gatherStep;
	private static int gathers;
	private static final Random random = new Random();

	private TakeAll() {
	}

	public static boolean isStorage(AbstractContainerMenu menu) {
		return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu || menu instanceof HopperMenu || menu instanceof DispenserMenu;
	}

	/** Adds Take All beside the storage's title, and Put All beside the inventory's, each at the right. */
	public static void addButton(Screen screen) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (!config.enabled || !config.takeAll || !(screen instanceof AbstractContainerScreen<?> containerScreen) || !isStorage(containerScreen.getMenu())) {
			return;
		}

		AbstractContainerScreenAccessor panel = (AbstractContainerScreenAccessor) containerScreen;
		int x = panel.juiceclient$leftPos() + panel.juiceclient$imageWidth() - BUTTON_WIDTH - 7;
		Screens.getWidgets(screen).add(Button.builder(Component.translatable("options.juiceclient.takeAll.button"), button -> start(containerScreen))
				.bounds(x, panel.juiceclient$topPos() + 4, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
		Screens.getWidgets(screen).add(Button.builder(Component.translatable("options.juiceclient.putAll.button"), button -> startPut(containerScreen))
				.bounds(x, panel.juiceclient$topPos() + panel.juiceclient$inventoryLabelY() - 2, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build());
	}

	/** Queues the storage's slots that hold something, to move into the inventory. */
	public static void start(AbstractContainerScreen<?> screen) {
		queue(screen, false);
	}

	/**
	 * Queues the inventory's slots that hold something, to move into the storage. The hotbar only if chosen, and only
	 * the items the Put All filter lets through.
	 */
	public static void startPut(AbstractContainerScreen<?> screen) {
		queue(screen, true);
	}

	private static void queue(AbstractContainerScreen<?> screen, boolean put) {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player == null) {
			return;
		}

		AbstractContainerMenu menu = screen.getMenu();
		queue.clear();
		region.clear();
		gathering = -1;
		containerId = menu.containerId;
		wait = 0;
		putting = put;
		boolean hotbar = JuiceClient.CONFIG.putAllHotbar;

		for (Slot slot : menu.slots) {
			boolean inventory = slot.container == player.getInventory();

			if (!slot.hasItem() || inventory != put) {
				continue;
			}

			if (put && !hotbar && slot.getContainerSlot() < Inventory.getSelectionSize()) {
				continue;
			}

			if (put && !JuiceClient.CONFIG.putAllMoves(slot.getItem().getItem())) {
				continue;
			}

			// Auto Drop would only throw it straight back out.
			if (!put && JuiceClient.CONFIG.autoDrop && JuiceClient.CONFIG.isAutoDropped(slot.getItem())) {
				continue;
			}

			queue.addLast(slot.index);
			region.add(slot.index);
		}
	}

	public static boolean isTaking() {
		return !queue.isEmpty() || gathering >= 0;
	}

	public static void tick(Minecraft client) {
		if (!isTaking()) {
			return;
		}

		LocalPlayer player = client.player;

		// Closed, or another screen opened: stop. Anything on the cursor goes back to the inventory with the screen.
		if (player == null || client.gameMode == null || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)
				|| screen.getMenu().containerId != containerId) {
			queue.clear();
			gathering = -1;
			return;
		}

		if (wait > 0) {
			wait--;
			return;
		}

		AbstractContainerMenu menu = screen.getMenu();
		int delay = JuiceClient.CONFIG.takeAllDelay;
		int next = 0;

		// A wait of none makes the next click this same tick; with no delay at all, that's everything.
		do {
			if (gathering >= 0) {
				if (!gatherClick(client, player, menu)) {
					return;
				}
			} else {
				int index = queue.removeFirst();
				Slot slot = menu.getSlot(index);

				if (!slot.hasItem()) {
					continue;
				}

				boolean returning = !putting && slot.container == player.getInventory();

				// Auto Drop would only throw out any more of it.
				if (!putting && !returning && JuiceClient.CONFIG.autoDrop && AutoDrop.hasStacksToKeep(player.getInventory(), slot.getItem(), JuiceClient.CONFIG)) {
					continue;
				}

				if (!returning && menu.getCarried().isEmpty() && canGather(menu, index)) {
					gathering = index;
					gatherStep = 0;

					if (!gatherClick(client, player, menu)) {
						return;
					}
				} else if (!quickMove(client, player, menu, index)) {
					return;
				}
			}

			next = nextWait(random, delay);
		} while (next == 0 && isTaking());

		wait = next - 1;
	}

	/** One click of gathering partial stacks into the slot and moving them. Returns false when it had to stop. */
	private static boolean gatherClick(Minecraft client, LocalPlayer player, AbstractContainerMenu menu) {
		int index = gathering;

		switch (gatherStep++) {
			// Picked up, then double-clicked to gather the rest, then put back down.
			case 0, 2 -> client.gameMode.handleContainerInput(containerId, index, 0, ContainerInput.PICKUP, player);
			case 1 -> {
				client.gameMode.handleContainerInput(containerId, index, 0, ContainerInput.PICKUP_ALL, player);
				gathers++;
			}
			default -> {
				gathering = -1;
				return quickMove(client, player, menu, index);
			}
		}

		return true;
	}

	/**
	 * Whether the slot's stack has partial stacks of the same thing to gather with it, among the slots being moved,
	 * and none of it anywhere else that a double-click would take from too.
	 */
	public static boolean canGather(AbstractContainerMenu menu, int index) {
		ItemStack stack = menu.getSlot(index).getItem();

		if (stack.getCount() >= stack.getMaxStackSize()) {
			return false;
		}

		boolean partner = false;

		for (Slot slot : menu.slots) {
			if (slot.index == index || !ItemStack.isSameItemSameComponents(slot.getItem(), stack)) {
				continue;
			}

			if (!region.contains(slot.index)) {
				return false;
			}

			partner |= slot.getItem().getCount() < slot.getItem().getMaxStackSize();
		}

		return partner;
	}

	/** Queues what taking a stack left over the ones that are kept to go back, where Auto Drop would throw it on the ground. */
	private static void returnExtras(LocalPlayer player, AbstractContainerMenu menu, ItemStack taken) {
		for (Slot slot : menu.slots) {
			if (slot.container == player.getInventory() && ItemStack.isSameItem(slot.getItem(), taken)
					&& AutoDrop.isExtra(player.getInventory(), slot.getContainerSlot(), JuiceClient.CONFIG)) {
				queue.addFirst(slot.index);
			}
		}
	}

	/** Shift-clicks the slot. Returns false, saying so, when nothing moved because where it was going is full. */
	private static boolean quickMove(Minecraft client, LocalPlayer player, AbstractContainerMenu menu, int index) {
		Slot slot = menu.getSlot(index);

		if (!slot.hasItem()) {
			return true;
		}

		ItemStack before = slot.getItem().copy();
		client.gameMode.handleContainerInput(containerId, index, 0, ContainerInput.QUICK_MOVE, player);

		if (!putting && slot.container == player.getInventory()) {
			// Extras going back to the storage. With no room there they stay, for Auto Drop.
			return true;
		}

		if (!putting && JuiceClient.CONFIG.autoDrop) {
			returnExtras(player, menu, before);
		}

		if (ItemStack.matches(before, slot.getItem())) {
			queue.clear();
			String key = putting ? "message.juiceclient.putAll.full" : "message.juiceclient.takeAll.full";
			player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
			return false;
		}

		return true;
	}

	/** How many times partial stacks were gathered by double-clicking, for tests. */
	public static int gathers() {
		return gathers;
	}

	/** Ticks to wait before the next slot: any from none up to the delay. */
	public static int nextWait(Random random, int delay) {
		return delay <= 0 ? 0 : random.nextInt(delay + 1);
	}
}
