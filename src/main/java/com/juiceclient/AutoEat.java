package com.juiceclient;

import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Eats the best food in the hotbar once hunger or health drops to a threshold, then goes back to the slot that was
 * selected. When hurt, golden apples come first, for their Regeneration. With Auto Resupply Food, once the hotbar has no
 * food left, the best food from the rest of the inventory is moved into it.
 */
public final class AutoEat {
	/** Foods that harm or teleport, and enchanted golden apples, too rare to eat just for hunger. */
	private static final Set<Item> AVOIDED = Set.of(Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.POISONOUS_POTATO, Items.PUFFERFISH,
			Items.CHICKEN, Items.SUSPICIOUS_STEW, Items.CHORUS_FRUIT, Items.ENCHANTED_GOLDEN_APPLE);
	/** The hunger bar is updated by the server, so after a meal it's given time to catch up before eating again. */
	private static final int COOLDOWN_TICKS = 10;
	/** Ahead of any food's score, for when health is low. */
	private static final float GOLDEN_APPLE_BONUS = 1000F;
	/** A golden apple's score when resupplying, so that it only comes down when there's no other food. */
	private static final float GOLDEN_APPLE_LAST = 0.01F;
	/** And an enchanted golden apple's, below that, so it only comes down when there's no other food at all. */
	private static final float ENCHANTED_APPLE_LAST = 0.001F;

	private static boolean eating;
	private static int cooldown;
	private static boolean warnedNoFood;
	/** Whether what's being eaten is a golden apple from Auto Gap, which a mob nearby doesn't stop. */
	private static boolean gapping;
	/** Whether a meal is being held off for a mob nearby, so that it's said once. */
	private static boolean waitingForMob;
	/** The hotbar slot last eaten from, where new food goes when it's empty. */
	private static int lastFoodSlot = -1;

	private AutoEat() {
	}

	/** Whether auto eat is eating. */
	public static boolean isEating() {
		return eating && HeldUse.isActive();
	}

	/** The hotbar slot with the best food, or -1 if there's none worth eating. */
	public static int pick(Inventory inventory) {
		return pick(inventory, false, false, false);
	}

	/**
	 * The hotbar slot with the best food for now, or -1. When {@code hurt}, golden apples come first, unless
	 * Regeneration is already {@code healing}. With a {@code full} hunger bar only food that can always be eaten,
	 * like golden apples, can be.
	 */
	public static int pick(Inventory inventory, boolean hurt, boolean full, boolean healing) {
		int best = -1;
		float bestScore = 0F;

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			float score = score(stack);
			boolean goldenApple = stack.is(Items.GOLDEN_APPLE);
			FoodProperties food = stack.get(DataComponents.FOOD);

			if ((full && (food == null || !food.canAlwaysEat())) || (goldenApple && hurt && healing)) {
				continue;
			}

			if (hurt && goldenApple) {
				score += GOLDEN_APPLE_BONUS;
			} else if (goldenApple && score > 0F) {
				// Just hungry: kept for when they're needed, as Auto Gap keeps one in the hotbar for that.
				score = GOLDEN_APPLE_LAST;
			}

			if (score > bestScore) {
				best = slot;
				bestScore = score;
			}
		}

		return best;
	}

	/**
	 * With no food in the hotbar, moves the best from the rest of the inventory into it: to the slot last eaten from if
	 * that's empty, otherwise the first empty one. Returns whether it moved something. Golden apples only come down
	 * when there's no other food, being worth saving, and enchanted golden apples only when there's nothing else at all.
	 * Golden apples in the hotbar don't count as food here, so other food still comes down next to them.
	 */
	private static boolean resupply(Minecraft client, LocalPlayer player) {
		Inventory inventory = player.getInventory();

		if (!canMoveItems(client, player)) {
			return false;
		}

		int from = pickStored(inventory);

		if (from < 0 || (isGoldenApple(inventory.getItem(from)) ? hasHotbarFood(inventory) : hasHotbarMeal(inventory))) {
			return false;
		}

		int to = resupplySlot(inventory, lastFoodSlot, inventory.getItem(from));

		if (to < 0) {
			return false;
		}

		ItemStack food = inventory.getItem(from).copy();
		// The main inventory has the same slot numbers in the inventory menu; the button is the hotbar slot.
		client.gameMode.handleContainerInput(player.inventoryMenu.containerId, from, to, ContainerInput.SWAP, player);
		InventoryClicks.finish(client, player);
		player.sendOverlayMessage(Component.translatable("message.juiceclient.autoEat.resupplied", food.getHoverName()).withStyle(ChatFormatting.GREEN));
		cooldown = COOLDOWN_TICKS;
		return true;
	}

	/** Whether the hotbar holds any food worth eating, counting an enchanted golden apple, so that it isn't refilled. */
	public static boolean hasHotbarFood(Inventory inventory) {
		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (score(stack) > 0F || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
				return true;
			}
		}

		return false;
	}

	/** Whether the hotbar holds food other than golden apples. */
	public static boolean hasHotbarMeal(Inventory inventory) {
		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (score(stack) > 0F && !isGoldenApple(stack)) {
				return true;
			}
		}

		return false;
	}

	private static boolean isGoldenApple(ItemStack stack) {
		return stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE);
	}

	/**
	 * Whether items can be moved around the inventory now. Not while walking or running: many anticheats take a click
	 * in the inventory while moving as cheating and hold the player back, so it waits until they stand still.
	 */
	static boolean canMoveItems(Minecraft client, LocalPlayer player) {
		return client.gui.screen() == null && player.inventoryMenu.getCarried().isEmpty() && !player.isUsingItem() && !AutoTotem.isMoving(player);
	}

	/**
	 * When Auto Gap needs a golden apple and the hotbar has none, brings one down from the inventory, once the player
	 * stands still: a golden apple, or an enchanted one when there's no other. It goes into an empty hotbar slot, or with
	 * none, in place of the least useful thing there, which goes where the apple was. Returns whether it moved one.
	 */
	private static boolean stockGap(Minecraft client, LocalPlayer player, JuiceClientConfig config) {
		Inventory inventory = player.getInventory();

		if (!needsGap(player, config) || pickGap(inventory) >= 0 || !canMoveItems(client, player)) {
			return false;
		}

		int from = pickStoredGap(inventory);
		if (from < 0) {
			return false;
		}

		int to = freeHotbarSlot(inventory, JuiceClient.CONFIG, inventory.getItem(from));

		if (to < 0) {
			return false;
		}

		ItemStack apple = inventory.getItem(from).copy();
		client.gameMode.handleContainerInput(player.inventoryMenu.containerId, from, to, ContainerInput.SWAP, player);
		InventoryClicks.finish(client, player);
		player.sendOverlayMessage(Component.translatable("message.juiceclient.autoGap.stocked", apple.getHoverName()).withStyle(ChatFormatting.GOLD));
		cooldown = COOLDOWN_TICKS;
		return true;
	}

	/** Never given up for a golden apple: what's fought, saved or got away with. */
	private static final Set<Item> KEPT = Set.of(Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.ENDER_PEARL, Items.WIND_CHARGE,
			Items.WATER_BUCKET, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.FIREWORK_ROCKET);
	/** Blocks Auto Clutch breaks a fall with, kept ahead of other blocks. */
	private static final Set<Item> CLUTCH = Set.of(Items.COBWEB, Items.HAY_BLOCK);

	/**
	 * Where something brought down from the inventory goes in the hotbar, such as a golden apple: an empty slot, or
	 * failing that the slot with the least useful thing, or -1 if everything there is worth keeping. Never the slot in
	 * hand, nor a slot Hotbar Fill keeps for something else while it's empty.
	 */
	public static int freeHotbarSlot(Inventory inventory, JuiceClientConfig config, ItemStack incoming) {
		int empty = resupplySlot(inventory, -1, incoming);

		if (empty >= 0) {
			return empty;
		}

		int best = -1;
		int bestRank = Integer.MAX_VALUE;

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			if (inventory.getItem(slot).isEmpty()) {
				// Only kept for something else, or it would have been taken above.
				continue;
			}

			int rank = slot == inventory.getSelectedSlot() ? Integer.MAX_VALUE : usefulness(inventory.getItem(slot), config);

			if (rank < bestRank) {
				best = slot;
				bestRank = rank;
			}
		}

		return best;
	}

	/**
	 * How useful something in the hotbar is, lowest given up first for a golden apple: Auto Drop junk, then plain blocks
	 * and items with no use of their own, then tools, food, armor and the rest. Weapons, shields, totems, potions, what's
	 * on the Anti Drop list and {@link #KEPT} are never given up ({@link Integer#MAX_VALUE}).
	 */
	public static int usefulness(ItemStack stack, JuiceClientConfig config) {
		if (stack.isEmpty()) {
			return -1;
		}

		if (KEPT.contains(stack.getItem()) || config.isAntiDropped(stack) || stack.has(DataComponents.WEAPON) || stack.has(DataComponents.PIERCING_WEAPON)
				|| stack.has(DataComponents.KINETIC_WEAPON) || stack.has(DataComponents.BLOCKS_ATTACKS) || stack.has(DataComponents.DEATH_PROTECTION)
				|| stack.has(DataComponents.POTION_CONTENTS) || stack.has(DataComponents.CHARGED_PROJECTILES) || stack.has(DataComponents.USE_COOLDOWN)) {
			return Integer.MAX_VALUE;
		}

		if (config.isAutoDropped(stack)) {
			return 0;
		}

		if (CLUTCH.contains(stack.getItem()) || stack.has(DataComponents.TOOL) || stack.has(DataComponents.FOOD) || stack.has(DataComponents.EQUIPPABLE)
				|| stack.has(DataComponents.CONSUMABLE) || stack.isDamageableItem()) {
			return 2;
		}

		return 1;
	}

	/** The main inventory slot of a golden apple, or failing that an enchanted golden apple, or -1. */
	public static int pickStoredGap(Inventory inventory) {
		int enchanted = -1;

		for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (stack.is(Items.GOLDEN_APPLE)) {
				return slot;
			}

			if (enchanted < 0 && stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
				enchanted = slot;
			}
		}

		return enchanted;
	}

	/** The main inventory slot of the best food to bring down to the hotbar, golden apples last, or -1. */
	public static int pickStored(Inventory inventory) {
		int best = -1;
		float bestScore = 0F;

		for (int slot = Inventory.getSelectionSize(); slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = inventory.getItem(slot);
			float score = score(stack);

			// Still above nothing, but below any other food.
			if (stack.is(Items.GOLDEN_APPLE) && score > 0F) {
				score = GOLDEN_APPLE_LAST;
			} else if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
				score = ENCHANTED_APPLE_LAST;
			}

			if (score > bestScore) {
				best = slot;
				bestScore = score;
			}
		}

		return best;
	}

	/**
	 * Where resupplied food goes: the slot last eaten from if it's empty, otherwise the first empty one, or -1. Slots
	 * Hotbar Fill keeps for something other than {@code incoming} are passed over.
	 */
	public static int resupplySlot(Inventory inventory, int preferred, ItemStack incoming) {
		if (preferred >= 0 && preferred < Inventory.getSelectionSize() && inventory.getItem(preferred).isEmpty() && !HotbarFill.keepsOut(preferred, incoming)) {
			return preferred;
		}

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			if (inventory.getItem(slot).isEmpty() && !HotbarFill.keepsOut(slot, incoming)) {
				return slot;
			}
		}

		return -1;
	}

	/**
	 * Auto Gap: low on health without Regeneration, eats a golden apple from the hotbar for it, or an enchanted one when
	 * there's no other. Not held off by mobs nearby, nor by mining, as it's most needed in a fight. Returns whether it
	 * started eating one.
	 */
	private static boolean gap(Minecraft client, LocalPlayer player, JuiceClientConfig config) {
		if (!needsGap(player, config) || client.gui.screen() != null || player.isUsingItem()) {
			return false;
		}

		int slot = pickGap(player.getInventory());

		if (slot < 0) {
			return false;
		}

		HeldUse.use(client, slot);

		if (HeldUse.isActive()) {
			eating = true;
			gapping = true;
			JuiceClient.LOGGER.info("Auto Gap: eating {} at {} health", player.getInventory().getItem(slot).getHoverName().getString(), player.getHealth());
		} else {
			cooldown = COOLDOWN_TICKS;
		}

		return true;
	}

	/**
	 * Whether Auto Gap needs a golden apple and could eat one as soon as a meal stops: one in the hotbar, or one in the
	 * inventory it could bring down, standing still with a slot for it.
	 */
	private static boolean gapReady(LocalPlayer player, JuiceClientConfig config) {
		Inventory inventory = player.getInventory();
		return needsGap(player, config) && (pickGap(inventory) >= 0
				|| (pickStoredGap(inventory) >= 0 && freeHotbarSlot(inventory, config, inventory.getItem(pickStoredGap(inventory))) >= 0 && !AutoTotem.isMoving(player)));
	}

	/** Whether Auto Gap is on and health is at or below its level, without Regeneration already healing. */
	private static boolean needsGap(LocalPlayer player, JuiceClientConfig config) {
		return config.autoGap && player.getHealth() <= config.autoGapHealth * 2F && !player.hasEffect(MobEffects.REGENERATION);
	}

	/** The hotbar slot of a golden apple, or failing that an enchanted golden apple, or -1. */
	public static int pickGap(Inventory inventory) {
		int enchanted = -1;

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (stack.is(Items.GOLDEN_APPLE)) {
				return slot;
			}

			if (enchanted < 0 && stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
				enchanted = slot;
			}
		}

		return enchanted;
	}

	/**
	 * Whether the player is running, or trying to: sprinting, or holding the sprint and forward keys with enough food
	 * to sprint, which a meal would stop. Walking doesn't count.
	 */
	public static boolean running(Minecraft client, LocalPlayer player) {
		return player.isSprinting() || (client.options.keySprint.isDown() && client.options.keyUp.isDown()
				&& (player.getFoodData().getFoodLevel() > 6 || player.getAbilities().mayfly));
	}

	/**
	 * Whether a hostile mob is within the range, in blocks, and able to get at the player: one behind a wall, with
	 * nothing solid seen through between them, doesn't count. Never with a range of 0.
	 */
	public static boolean mobNearby(LocalPlayer player, int range) {
		if (range <= 0) {
			return false;
		}

		return !player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range),
				mob -> mob instanceof Enemy && mob.isAlive() && mob.distanceTo(player) <= range && mob.hasLineOfSight(player)).isEmpty();
	}

	/** Hunger and saturation restored, or 0 if it isn't food or is avoided. */
	static float foodScore(ItemStack stack) {
		return score(stack);
	}

	private static float score(ItemStack stack) {
		FoodProperties food = stack.get(DataComponents.FOOD);

		if (food == null || AVOIDED.contains(stack.getItem())) {
			return 0F;
		}

		return food.nutrition() + food.saturation();
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;

		if (eating) {
			if (!HeldUse.isActive()) {
				eating = false;
				gapping = false;
				cooldown = COOLDOWN_TICKS;
			} else if (player != null && !gapping && !isGoldenApple(player.getUseItem()) && gapReady(player, JuiceClient.CONFIG)) {
				// Auto Gap comes first: health dropping low during a meal stops it for a golden apple, there or to be
				// brought down, straight away below rather than once the meal is over.
				HeldUse.cancel(client);
				eating = false;
			} else {
				// Eating slows the player down: a hostile mob coming close stops the meal, to fight or get away. Not a
				// golden apple eaten for its Regeneration, which is most needed in a fight.
				// Nor while running: setting off at a sprint stops the meal, so the player isn't held to a walk.
				if (player != null && !gapping && running(client, player)) {
					HeldUse.cancel(client);
					eating = false;
					cooldown = COOLDOWN_TICKS;
				} else if (player != null && !gapping && mobNearby(player, JuiceClient.CONFIG.autoEatMobRange)) {
					HeldUse.cancel(client);
					eating = false;
					cooldown = COOLDOWN_TICKS;
					waitingForMob = true;
					player.sendOverlayMessage(Component.translatable("message.juiceclient.autoEat.mobNearby").withStyle(ChatFormatting.RED));
				}

				return;
			}
		}

		// Something else is being used for the player, by Quick Use.
		if (HeldUse.isActive()) {
			return;
		}

		if (cooldown > 0) {
			cooldown--;
			return;
		}

		JuiceClientConfig config = JuiceClient.CONFIG;

		if (player == null || client.gameMode == null || !config.enabled || player.isSpectator() || player.getAbilities().instabuild) {
			return;
		}

		if (gap(client, player, config) || stockGap(client, player, config) || !config.autoEat) {
			return;
		}

		if (config.autoEatResupply && resupply(client, player)) {
			return;
		}

		int foodLevel = player.getFoodData().getFoodLevel();
		boolean hungry = foodLevel <= config.autoEatHunger;
		boolean hurt = config.autoEatHealth > 0 && player.getHealth() < player.getMaxHealth() * config.autoEatHealth / 100F;

		if (!hungry) {
			warnedNoFood = false;
		}

		if (!hungry && !hurt) {
			return;
		}

		// Never in the middle of something else: a menu, mining, drawing a bow or blocking. Nor while Smart Tool
		// holds a tool, so that both go back to the same slot.
		// Nor while running, as eating would slow the player to a walk; walking is fine.
		if (client.gui.screen() != null || player.isUsingItem() || client.gameMode.isDestroying() || SmartTool.isHoldingTool() || running(client, player)) {
			return;
		}

		// Nor with a hostile mob close by, as eating would slow the player down in front of it.
		if (mobNearby(player, config.autoEatMobRange)) {
			if (!waitingForMob) {
				waitingForMob = true;
				player.sendOverlayMessage(Component.translatable("message.juiceclient.autoEat.mobNearby").withStyle(ChatFormatting.RED));
			}

			return;
		}

		waitingForMob = false;

		int slot = pick(player.getInventory(), hurt, foodLevel >= 20, player.hasEffect(MobEffects.REGENERATION));

		if (slot < 0) {
			// Only for hunger: when hurt with a full bar there's often just nothing that can be eaten.
			if (hungry && !warnedNoFood) {
				warnedNoFood = true;
				player.sendOverlayMessage(Component.translatable("message.juiceclient.autoEat.noFood").withStyle(ChatFormatting.RED));
			}

			return;
		}

		warnedNoFood = false;
		lastFoodSlot = slot;
		HeldUse.use(client, slot);

		if (HeldUse.isActive()) {
			eating = true;
		} else {
			cooldown = COOLDOWN_TICKS;
		}
	}
}
