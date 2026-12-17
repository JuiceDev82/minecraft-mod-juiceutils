package com.juiceclient;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Drops the items on the Auto Drop list as soon as they're in the inventory, so junk that's picked up never stays.
 * Each stack goes once the player has stood still for half a second with it, and half a second after the last one
 * went. Armor being worn is left alone. Items set to keep one or two stacks only go while
 * that many full stacks of them stay behind.
 */
public final class AutoDrop {
	/** Half a second before each stack is dropped. */
	public static final int DROP_DELAY_TICKS = 10;
	private static int ticks;
	/** The tick a listed item was found, or after one was dropped, the tick it was; -1 while there's nothing to do. */
	private static int waitingSince = -1;
	private static final int OFFHAND_SLOT = Inventory.SLOT_OFFHAND;
	/** Differences that don't make two stacks different things: wear, and what servers add, such as a price in the lore. */
	private static final Set<DataComponentType<?>> SAME_THING = Set.of(DataComponents.DAMAGE, DataComponents.REPAIR_COST, DataComponents.LORE, DataComponents.CUSTOM_DATA);

	private AutoDrop() {
	}

	public static void tick(Minecraft client) {
		ticks++;
		LocalPlayer player = client.player;
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (player == null || client.gameMode == null || !config.enabled || !config.autoDrop || !config.hasAutoDropItems()
				|| player.isSpectator() || player.isCreative() || !player.isAlive()) {
			waitingSince = -1;
			return;
		}

		// Not while a screen is open, so items being moved by hand aren't fought over, and not with something held on
		// the cursor.
		if (client.gui.screen() != null || !player.inventoryMenu.getCarried().isEmpty()) {
			return;
		}

		int slot = find(player.getInventory(), config);

		if (slot < 0) {
			waitingSince = -1;
			return;
		}

		// The half second starts over while moving.
		if (waitingSince < 0 || AutoTotem.isMoving(player)) {
			waitingSince = ticks;
		}

		if (ticks - waitingSince < DROP_DELAY_TICKS) {
			return;
		}

		// Button 1 throws the whole stack.
		client.gameMode.handleContainerInput(player.inventoryMenu.containerId, menuSlot(slot), 1, ContainerInput.THROW, player);
		InventoryClicks.finish(client, player);
		waitingSince = ticks;
	}

	/** The first slot, hotbar, main inventory or offhand, holding something to throw out, or -1. */
	public static int find(Inventory inventory, JuiceClientConfig config) {
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			if (config.isAutoDropped(inventory.getItem(slot)) || isExtra(inventory, slot, config)) {
				return slot;
			}
		}

		return config.isAutoDropped(inventory.getItem(OFFHAND_SLOT)) || isExtra(inventory, OFFHAND_SLOT, config) ? OFFHAND_SLOT : -1;
	}

	/** Whether the slot holds something to keep only so many stacks of, with those full stacks kept in other slots. */
	public static boolean isExtra(Inventory inventory, int slot, JuiceClientConfig config) {
		ItemStack stack = inventory.getItem(slot);
		return hasStacksToKeep(inventory, stack, config) && !keptSlots(inventory, stack, config).contains(slot);
	}

	/** Whether the inventory has all the full stacks of this that are kept, so that any more of it is extra. */
	public static boolean hasStacksToKeep(Inventory inventory, ItemStack stack, JuiceClientConfig config) {
		return keepsOnlyStacks(stack, config) && keptSlots(inventory, stack, config).size() >= config.autoDropMode(stack.getItem()).stacks();
	}

	/**
	 * The slots of the full stacks that are kept of this item, fewer than its setting while there aren't as many. The
	 * least worn, and between those the offhand's, then the hotbar's, then the main inventory's.
	 */
	private static List<Integer> keptSlots(Inventory inventory, ItemStack stack, JuiceClientConfig config) {
		return IntStream.concat(IntStream.of(OFFHAND_SLOT), IntStream.range(0, Inventory.INVENTORY_SIZE))
				.filter(slot -> {
					ItemStack other = inventory.getItem(slot);
					return other.getCount() >= other.getMaxStackSize() && keepsOnlyStacks(other, config) && isSameThing(stack, other);
				})
				.boxed()
				.sorted(Comparator.comparingInt(slot -> inventory.getItem(slot).getDamageValue()))
				.limit(config.autoDropMode(stack.getItem()).stacks())
				.toList();
	}

	/**
	 * Whether only so many stacks of this are kept. Never shulker boxes, bundles, or anything with items in it, enchanted or
	 * renamed: no two of those are the same, so there are no extras to throw out.
	 */
	public static boolean keepsOnlyStacks(ItemStack stack, JuiceClientConfig config) {
		return !stack.isEmpty() && config.autoDropMode(stack.getItem()).stacks() > 0
				&& !(config.antiDrop && config.isAntiDropped(stack))
				&& !stack.is(ItemTags.SHULKER_BOXES) && !stack.is(ItemTags.BUNDLES)
				&& stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).equals(ItemContainerContents.EMPTY)
				&& !stack.isEnchanted() && stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()
				&& !stack.has(DataComponents.CUSTOM_NAME);
	}

	// Such as two potions of the same kind, but not healing and fire resistance, which are the same item.
	private static boolean isSameThing(ItemStack stack, ItemStack other) {
		if (!ItemStack.isSameItem(stack, other)) {
			return false;
		}

		Set<DataComponentType<?>> types = new HashSet<>(stack.getComponents().keySet());
		types.addAll(other.getComponents().keySet());
		types.removeAll(SAME_THING);
		return types.stream().allMatch(type -> Objects.equals(stack.get(type), other.get(type)));
	}

	private static int menuSlot(int inventorySlot) {
		if (inventorySlot == OFFHAND_SLOT) {
			return InventoryMenu.SHIELD_SLOT;
		}

		return inventorySlot < Inventory.getSelectionSize() ? InventoryMenu.USE_ROW_SLOT_START + inventorySlot : inventorySlot;
	}
}
