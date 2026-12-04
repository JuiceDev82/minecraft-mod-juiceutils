package com.juiceclient;

import java.util.Arrays;

import it.unimi.dsi.fastutil.objects.Object2IntMap;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Keeps hotbar slots filled with what the player assigned them: once an assigned slot has been empty for the chosen
 * time, the best matching item in the inventory is moved into it. The best sword or tool, the most filling food,
 * a golden apple before an enchanted one, the blocks quickest to break, and for potions the same as was there before.
 * As with Auto Eat, items are only moved while the player stands still, since anticheats hold back a player who moves
 * items while running.
 */
public final class HotbarFill {
	/** Between one move and the next, so that several empty slots aren't filled all in one tick. */
	private static final int COOLDOWN_TICKS = 5;
	/** Ahead of anything else, for blocks and potions: the same as was in the slot, so a bridge stays one block. */
	private static final float SAME_BONUS = 1000F;
	private static final float SAME_ITEM_BONUS = 500F;
	private static final float TIEBREAK = 0.01F;
	/** Harder than anything breakable in the game; obsidian is 50. */
	private static final float MAX_BLOCK_HARDNESS = 100F;

	private static final int[] emptyTicks = new int[Inventory.getSelectionSize()];
	/** What was last in each slot, one of it. */
	private static final ItemStack[] lastStacks = new ItemStack[Inventory.getSelectionSize()];
	private static int cooldown;

	static {
		Arrays.fill(lastStacks, ItemStack.EMPTY);
	}

	private HotbarFill() {
	}

	public static boolean isActive() {
		return JuiceClient.CONFIG.enabled && JuiceClient.CONFIG.hotbarFill;
	}

	/**
	 * Whether another module should leave this hotbar slot alone for the stack, when bringing something down from the
	 * inventory: it's kept for something else.
	 */
	public static boolean keepsOut(int slot, ItemStack stack) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		return isActive() && config.hotbarSlotKind(slot) != HotbarSlotKind.NONE && !config.hotbarSlotMatches(slot, stack);
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (player == null || client.gameMode == null || !isActive() || player.isSpectator() || player.getAbilities().instabuild) {
			Arrays.fill(emptyTicks, 0);
			return;
		}

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (!stack.isEmpty()) {
				lastStacks[slot] = stack.copyWithCount(1);
				emptyTicks[slot] = 0;
			} else if (config.hotbarSlotKind(slot) != HotbarSlotKind.NONE) {
				emptyTicks[slot]++;
			} else {
				emptyTicks[slot] = 0;
			}
		}

		if (cooldown > 0) {
			cooldown--;
			return;
		}

		if (!AutoEat.canMoveItems(client, player)) {
			return;
		}

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			if (emptyTicks[slot] < Math.max(1, config.hotbarFillDelay)) {
				continue;
			}

			int from = pick(player, slot);

			if (from < 0) {
				continue;
			}

			ItemStack moved = inventory.getItem(from).copy();
			// The main inventory has the same slot numbers in the inventory menu; the button is the hotbar slot.
			client.gameMode.handleContainerInput(player.inventoryMenu.containerId, from, slot, ContainerInput.SWAP, player);
			InventoryClicks.finish(client, player);
			player.sendOverlayMessage(Component.translatable("message.juiceclient.hotbarFill.filled", slot + 1, moved.getHoverName()).withStyle(ChatFormatting.GREEN));
			emptyTicks[slot] = 0;
			cooldown = COOLDOWN_TICKS;
			return;
		}
	}

	/** The main inventory slot of the best item for this hotbar slot, or -1 if there's none. */
	public static int pick(LocalPlayer player, int hotbarSlot) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		HotbarSlotKind kind = config.hotbarSlotKind(hotbarSlot);

		if (kind == HotbarSlotKind.NONE) {
			return -1;
		}

		Inventory inventory = player.getInventory();
		SmartTool.Enchants enchants = AutoArmor.enchants(player);
		int best = -1;
		float bestScore = 0F;

		for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (stack.isEmpty() || !config.hotbarSlotMatches(hotbarSlot, stack)) {
				continue;
			}

			float score = score(stack, kind, player, enchants, lastStacks[hotbarSlot]);

			if (score > bestScore) {
				best = slot;
				bestScore = score;
			}
		}

		return best;
	}

	/** How good a matching stack is for a slot of this kind, or 0 to leave it, such as a nearly broken tool. */
	private static float score(ItemStack stack, HotbarSlotKind kind, LocalPlayer player, SmartTool.Enchants enchants, ItemStack last) {
		if (stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= 1) {
			return 0F;
		}

		float durability = stack.isDamageableItem() ? (stack.getMaxDamage() - stack.getDamageValue()) / (float) stack.getMaxDamage() : 1F;

		return switch (kind) {
			case SWORD, AXE -> AutoWeapon.score(stack, player, enchants);
			case PICKAXE -> toolScore(stack, Blocks.STONE.defaultBlockState(), enchants)
					+ (stack.isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState()) ? 100F : 0F)
					+ (stack.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()) ? 100F : 0F)
					+ (stack.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()) ? 100F : 0F);
			case SHOVEL -> toolScore(stack, Blocks.DIRT.defaultBlockState(), enchants);
			case HOE -> toolScore(stack, Blocks.HAY_BLOCK.defaultBlockState(), enchants);
			case MACE, SPEAR, BOW, CROSSBOW, TRIDENT -> 1F + attackDamage(stack) + enchantmentLevels(stack) + durability * TIEBREAK;
			case FOOD -> AutoEat.foodScore(stack);
			// Enchanted golden apples are rarer, so kept for when there's no other.
			case GOLDEN_APPLE -> stack.is(Items.GOLDEN_APPLE) ? 2F : 1F;
			case BLOCKS -> blockScore(stack, last);
			case POTION, TORCH -> 1F + stack.getCount() * TIEBREAK
					+ (ItemStack.isSameItemSameComponents(stack, last) ? SAME_BONUS : stack.is(last.getItem()) && !last.isEmpty() ? SAME_ITEM_BONUS : 0F);
			default -> 1F + stack.getCount() * TIEBREAK + durability * TIEBREAK;
		};
	}

	/**
	 * Blocks that are quicker to break come first, so what's placed while bridging or pillaring is easy to clear again:
	 * netherrack or dirt before wood or cobblestone, and those long before obsidian. Between blocks as hard as each
	 * other, the same as was in the slot comes first, then the bigger stack.
	 */
	private static float blockScore(ItemStack stack, ItemStack last) {
		float hardness = ((BlockItem) stack.getItem()).getBlock().defaultBlockState().getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);

		if (hardness < 0F) {
			// Unbreakable, such as bedrock: only when there's nothing else.
			hardness = MAX_BLOCK_HARDNESS;
		}

		// Hardness goes in steps of a tenth or more, so each step is worth more than all the tiebreaks put together.
		float score = (MAX_BLOCK_HARDNESS + 1F - Math.min(hardness, MAX_BLOCK_HARDNESS)) * 100F;

		if (ItemStack.isSameItemSameComponents(stack, last)) {
			score += 2F;
		} else if (!last.isEmpty() && stack.is(last.getItem())) {
			score += 1F;
		}

		return score + stack.getCount() * 0.001F;
	}

	/** As mining works out speed, with Efficiency; remaining durability breaks ties. */
	private static float toolScore(ItemStack stack, BlockState state, SmartTool.Enchants enchants) {
		float speed = stack.getDestroySpeed(state);
		int level = enchants.level(Enchantments.EFFICIENCY, stack);

		if (speed > 1F && level > 0) {
			speed += level * level + 1;
		}

		float durability = stack.isDamageableItem() ? (stack.getMaxDamage() - stack.getDamageValue()) / (float) stack.getMaxDamage() : 1F;
		return speed + enchantmentLevels(stack) * TIEBREAK + durability * TIEBREAK;
	}

	private static float attackDamage(ItemStack stack) {
		ItemAttributeModifiers modifiers = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		return (float) modifiers.compute(Attributes.ATTACK_DAMAGE, 0, EquipmentSlot.MAINHAND);
	}

	private static int enchantmentLevels(ItemStack stack) {
		int levels = 0;

		for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getEnchantments().entrySet()) {
			levels += entry.getIntValue();
		}

		return levels;
	}

	/** Forgets what was in each slot, for tests. */
	public static void reset() {
		Arrays.fill(emptyTicks, 0);
		Arrays.fill(lastStacks, ItemStack.EMPTY);
		cooldown = 0;
	}
}
