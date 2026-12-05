package com.juiceclient;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.Equippable;

/**
 * One key swaps between an elytra and a chestplate: wearing an elytra, the best chestplate goes on; otherwise the
 * elytra with the most durability left. From the hotbar it's put on the way right-clicking it does, which works while
 * flying or falling; from the rest of the inventory, through the inventory.
 */
public final class ElytraSwap {
	private ElytraSwap() {
	}

	public static void press(Minecraft client) {
		LocalPlayer player = client.player;
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (player == null || client.gameMode == null || !config.enabled || !config.elytraSwap || player.isSpectator() || client.gui.screen() != null) {
			return;
		}

		ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
		SmartTool.Enchants enchants = AutoArmor.enchants(player);

		if (!worn.isEmpty() && enchants.level(Enchantments.BINDING_CURSE, worn) > 0) {
			player.sendOverlayMessage(Component.translatable("message.juiceclient.elytraSwap.cursed").withStyle(ChatFormatting.RED));
			return;
		}

		boolean toChestplate = isElytra(worn);
		Inventory inventory = player.getInventory();
		int slot = toChestplate ? AutoArmor.pick(inventory, ItemStack.EMPTY, EquipmentSlot.CHEST, enchants) : bestElytra(inventory);

		if (slot < 0) {
			String key = toChestplate ? "message.juiceclient.elytraSwap.noChestplate" : "message.juiceclient.elytraSwap.noElytra";
			player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
			return;
		}

		ItemStack chosen = inventory.getItem(slot).copy();

		if (Inventory.isHotbarSlot(slot)) {
			// Right-clicking something worn puts it on in place of what's worn, with no inventory click to undo.
			if (HeldUse.isActive() || player.isUsingItem()) {
				return;
			}

			HeldUse.use(client, slot);
		} else {
			int containerId = player.inventoryMenu.containerId;
			int chestSlot = InventoryMenu.ARMOR_SLOT_START + 1;
			client.gameMode.handleContainerInput(containerId, slot, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
			client.gameMode.handleContainerInput(containerId, chestSlot, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);

			if (!player.inventoryMenu.getCarried().isEmpty()) {
				client.gameMode.handleContainerInput(containerId, slot, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
			}

			InventoryClicks.finish(client, player);
		}

		player.sendOverlayMessage(Component.translatable("message.juiceclient.elytraSwap.equipped", chosen.getHoverName()).withStyle(ChatFormatting.AQUA));
	}

	/** Whether a stack is something worn on the chest to glide with, like an elytra. */
	public static boolean isElytra(ItemStack stack) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		return stack.has(DataComponents.GLIDER) && equippable != null && equippable.slot() == EquipmentSlot.CHEST;
	}

	/** The inventory slot of the elytra with the most durability left that can still fly, or -1. */
	public static int bestElytra(Inventory inventory) {
		int best = -1;
		int bestLeft = 0;

		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);

			if (!isElytra(stack)) {
				continue;
			}

			// An elytra stops working with one durability left.
			int left = stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() - 1 : Integer.MAX_VALUE;

			if (left > bestLeft) {
				best = i;
				bestLeft = left;
			}
		}

		return best;
	}
}
