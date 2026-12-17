package com.juiceclient;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * When the player starts mining a block, selects the best tool of the right kind in the hotbar: a pickaxe for stone
 * and ores, a shovel for dirt and sand, an axe for wood, a hoe for sculk, shears or else a sword for cobwebs, and shears
 * or else a bare hand for wool. A worse one of the same kind in hand is swapped too.
 * Ender chests and glass, which break into nothing useful otherwise, prefer a tool with Silk Touch. Boats get an axe, and minecarts a pickaxe.
 */
public final class SmartTool {
	/** Blocks, the tools for them, and among those the ones used first whenever there's one, ahead of any speed. */
	private record Kind(Predicate<BlockState> blocks, Predicate<ItemStack> tools, Predicate<ItemStack> preferred) {
		Kind(Predicate<BlockState> blocks, TagKey<Item> tools) {
			this(blocks, stack -> stack.is(tools), stack -> false);
		}

		Kind(TagKey<Block> blocks, TagKey<Item> tools) {
			this(state -> state.is(blocks), tools);
		}
	}

	/**
	 * Hoes only for sculk: they also mine leaves and hay, which are as often hit by a sword or a bare hand and would
	 * switch away from them.
	 */
	private static final Set<Block> SCULK = Set.of(Blocks.SCULK, Blocks.SCULK_VEIN, Blocks.SCULK_CATALYST, Blocks.SCULK_SHRIEKER,
			Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR);

	/** Shears mine wool fast; any other tool is no faster than a hand, so a hand saves its durability. */
	private static final Kind WOOL = new Kind(state -> state.is(BlockTags.WOOL), stack -> stack.is(Items.SHEARS), stack -> stack.is(Items.SHEARS));

	private static final List<Kind> KINDS = List.of(
			WOOL,
			// Shears cut cobwebs quickly and keep the web; without them, a sword cuts them quickly too and gets the string.
			new Kind(state -> state.is(Blocks.COBWEB), stack -> stack.is(Items.SHEARS) || stack.is(ItemTags.SWORDS), stack -> stack.is(Items.SHEARS)),
			new Kind(state -> SCULK.contains(state.getBlock()), ItemTags.HOES),
			new Kind(BlockTags.MINEABLE_WITH_PICKAXE, ItemTags.PICKAXES),
			new Kind(BlockTags.MINEABLE_WITH_SHOVEL, ItemTags.SHOVELS),
			new Kind(BlockTags.MINEABLE_WITH_AXE, ItemTags.AXES)
	);
	/** Getting the block's drops matters more than any speed, like an iron pickaxe over a gold one on diamond ore. */
	private static final float DROPS_BONUS = 10_000F;
	/** And getting the block itself back matters more still. */
	private static final float SILK_BONUS = 100_000F;
	/** A tool chosen first for a block, such as shears for cobwebs, even over one that gets other drops. */
	private static final float PREFERRED_BONUS = 50_000F;

	/** An item's level of an enchantment, 0 without it. */
	@FunctionalInterface
	public interface Enchants {
		int level(ResourceKey<Enchantment> enchantment, ItemStack stack);
	}

	private SmartTool() {
	}

	/**
	 * The hotbar slot to switch to before mining this block, or -1 to keep the current one. The tool in hand is kept
	 * when nothing is better, so equal tools aren't swapped back and forth.
	 */
	public static int pick(Inventory inventory, BlockState state, Enchants enchants) {
		Kind kind = null;

		for (Kind candidate : KINDS) {
			if (candidate.blocks().test(state)) {
				kind = candidate;
				break;
			}
		}

		boolean silk = wantsSilkTouch(state);

		if (kind == null && !silk) {
			return -1;
		}

		int current = inventory.getSelectedSlot();
		int best = -1;
		float bestScore = score(inventory.getSelectedItem(), state, kind, silk, enchants);

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			if (slot == current) {
				continue;
			}

			float score = score(inventory.getItem(slot), state, kind, silk, enchants);

			if (score > bestScore) {
				best = slot;
				bestScore = score;
			}
		}

		// Wool without shears: a tool in hand would only wear for nothing, so a hand.
		if (kind == WOOL && best < 0 && !WOOL.tools().test(inventory.getSelectedItem()) && inventory.getSelectedItem().isDamageableItem()) {
			return handSlot(inventory);
		}

		return best;
	}

	/** An empty hotbar slot, or failing that one holding something that doesn't wear, or -1. */
	private static int handSlot(Inventory inventory) {
		int unworn = -1;

		for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);

			if (stack.isEmpty()) {
				return slot;
			}

			if (unworn < 0 && !stack.isDamageableItem()) {
				unworn = slot;
			}
		}

		return unworn;
	}

	/**
	 * Blocks that only drop themselves when mined with Silk Touch, and are worth keeping: ender chests, which otherwise
	 * drop obsidian, and glass and glass panes, which otherwise drop nothing.
	 */
	public static boolean wantsSilkTouch(BlockState state) {
		// The name is checked too, since a server needn't send the convention tags.
		return state.is(Blocks.ENDER_CHEST) || state.is(ConventionalBlockTags.GLASS_BLOCKS) || state.is(ConventionalBlockTags.GLASS_PANES)
				|| BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("glass");
	}

	/**
	 * How good a stack is at mining the block, or 0 if it shouldn't be used: a tool of the wrong kind, or for a block
	 * that needs no tool, anything without Silk Touch.
	 */
	private static float score(ItemStack stack, BlockState state, Kind kind, boolean silk, Enchants enchants) {
		boolean hasSilk = silk && enchants.level(Enchantments.SILK_TOUCH, stack) > 0;

		if (nearlyBroken(stack) || (kind != null ? !kind.tools().test(stack) : !hasSilk)) {
			return 0F;
		}

		// As mining works out speed: Efficiency adds its level squared plus one to a tool that's already faster.
		float speed = stack.getDestroySpeed(state);
		int level = enchants.level(Enchantments.EFFICIENCY, stack);

		if (speed > 1F && level > 0) {
			speed += level * level + 1;
		}

		// Remaining durability only breaks ties between otherwise equal tools.
		float durability = stack.isDamageableItem() ? (stack.getMaxDamage() - stack.getDamageValue()) / (float) stack.getMaxDamage() : 1F;
		return speed + durability * 0.01F + (kind != null && stack.isCorrectToolForDrops(state) ? DROPS_BONUS : 0F) + (hasSilk ? SILK_BONUS : 0F)
				+ (kind != null && kind.preferred().test(stack) ? PREFERRED_BONUS : 0F);
	}

	/** Left alone so that a favourite tool isn't broken by a switch the player didn't make. */
	private static boolean nearlyBroken(ItemStack stack) {
		return stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= 1;
	}

	// A switch waits until the player has kept mining for the delay, so that a misclick doesn't change the tool.
	private static BlockPos pendingPos;
	private static int pendingSince;
	private static int lastMined;
	private static int ticks;
	// What was in hand before the first switch, gone back to once the player stops mining.
	private static int returnSlot = -1;
	private static int toolSlot;
	/** Boats and minecarts take a few clicks to break, so the tool stays in hand for a second after each hit. */
	private static final int BOAT_HOLD_TICKS = 20;
	private static int lastBoatHit = Integer.MIN_VALUE / 2;
	/** How long after mining stops the tool stays in hand, so moving on to the next block doesn't swap back and forth. */
	public static final int RETURN_DELAY_TICKS = 10;

	/** The slot to switch to for this block, or -1 to keep the current one. */
	private static int slotFor(LocalPlayer player, BlockState state) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (!config.enabled || !config.smartTool || player.isSpectator() || player.getAbilities().instabuild || HeldUse.isActive()) {
			return -1;
		}

		var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		return pick(player.getInventory(), state, (enchantment, stack) -> enchantments.get(enchantment)
				.map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
				.orElse(0));
	}

	/**
	 * Called as mining of a block starts. Returns whether the player was switched to another slot right away, which
	 * only happens with no delay; otherwise the switch waits for {@link #tick}.
	 */
	public static boolean startMining(LocalPlayer player, BlockState state, BlockPos pos) {
		lastMined = ticks;
		int slot = slotFor(player, state);

		if (slot < 0) {
			pendingPos = null;
			return false;
		}

		if (JuiceClient.CONFIG.smartToolDelay <= 0) {
			pendingPos = null;
			switchTo(player, slot);
			return true;
		}

		// Mining on from one block to the next keeps counting from the first.
		if (pendingPos == null) {
			pendingSince = ticks;
		}

		pendingPos = pos.immutable();
		return false;
	}

	/**
	 * Called as the player hits an entity: a boat is broken with an axe and a minecart with a pickaxe, switched to
	 * right away since each click
	 * is a hit of its own.
	 */
	public static void attack(LocalPlayer player, Entity target) {
		// Planks stand in for a boat, so the axe is chosen as it would be for wood, and stone for a minecart.
		BlockState standIn;

		if (target instanceof AbstractBoat) {
			standIn = Blocks.OAK_PLANKS.defaultBlockState();
		} else if (target instanceof AbstractMinecart) {
			standIn = Blocks.STONE.defaultBlockState();
		} else {
			return;
		}

		int slot = slotFor(player, standIn);
		pendingPos = null;

		if (slot >= 0) {
			switchTo(player, slot);
		}

		if (isHoldingTool()) {
			lastBoatHit = ticks;
		}
	}

	/**
	 * Called each tick mining goes on. Returns whether to hold the block's progress until the switch, when the tool in
	 * hand would waste the block: glass breaks by hand before the delay is up, and a gold pickaxe gets ore but no drops.
	 */
	public static boolean continueMining(LocalPlayer player, BlockState state, BlockPos pos) {
		lastMined = ticks;

		if (pendingPos == null) {
			return false;
		}

		boolean wasted = wantsSilkTouch(state) || (state.requiresCorrectToolForDrops() && !player.getInventory().getSelectedItem().isCorrectToolForDrops(state));
		return pos.equals(pendingPos) && wasted;
	}

	/** Called at the end of each client tick: switches once mining has gone on long enough, or drops a misclick. */
	public static void tick(Minecraft client) {
		if (pendingPos != null) {
			LocalPlayer player = client.player;

			if (player == null || client.level == null || lastMined < ticks) {
				pendingPos = null;
			} else if (ticks - pendingSince >= JuiceClient.CONFIG.smartToolDelay) {
				// The server is told of the new slot as mining goes on next tick, which then starts over with the tool.
				int slot = slotFor(player, client.level.getBlockState(pendingPos));

				if (slot >= 0) {
					switchTo(player, slot);
				}

				pendingPos = null;
			}
		}

		if (returnSlot >= 0) {
			LocalPlayer player = client.player;

			if (player == null || player.getInventory().getSelectedSlot() != toolSlot) {
				// The player picked another slot themselves, which is kept.
				returnSlot = -1;
			} else if (!client.options.keyAttack.isDown() && !client.options.keyUse.isDown() && ticks - lastMined > RETURN_DELAY_TICKS && ticks - lastBoatHit > BOAT_HOLD_TICKS) {
				// Released for half a second: back to what was in hand, unless a mining tool was switched to from another
				// one or from an empty hand, as from a pickaxe to a shovel: the next block that needs the pickaxe switches
				// back to it anyway. The server is told as the game mode ticks next.
				ItemStack before = player.getInventory().getItem(returnSlot);

				if (!(isMiningTool(before) || before.isEmpty()) || !isMiningTool(player.getInventory().getItem(toolSlot))) {
					player.getInventory().setSelectedSlot(returnSlot);
				}

				returnSlot = -1;
			}
		}

		ticks++;
	}

	/** Which right-clicks an activation is for: the block clicked, and where and on which side. */
	private interface Target {
		boolean test(Level level, BlockHitResult hit, BlockState state);
	}

	/** A kind of block a right-click activates with the right item in hand, and those items, best first. */
	private record Activation(Target target, List<Item> items) {
	}

	private static final List<Item> IGNITERS = List.of(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE);

	/**
	 * Right Click Activate: TNT is lit with flint and steel, or else a fire charge, as is a nether portal frame, and an
	 * end portal frame without an eye gets an eye of ender.
	 */
	private static final List<Activation> ACTIVATIONS = List.of(
			new Activation((level, hit, state) -> state.is(Blocks.TNT), IGNITERS),
			new Activation(SmartTool::lightsPortal, IGNITERS),
			new Activation((level, hit, state) -> state.is(Blocks.END_PORTAL_FRAME) && !state.getValue(EndPortalFrameBlock.HAS_EYE), List.of(Items.ENDER_EYE)));

	/**
	 * Whether fire on the clicked side of this obsidian would light a nether portal: inside a finished, empty frame, in
	 * the Overworld or the Nether. Only then, so that building with obsidian doesn't bring out the flint and steel.
	 */
	private static boolean lightsPortal(Level level, BlockHitResult hit, BlockState state) {
		if (!state.is(Blocks.OBSIDIAN) || (level.dimension() != Level.OVERWORLD && level.dimension() != Level.NETHER)) {
			return false;
		}

		BlockPos fire = hit.getBlockPos().relative(hit.getDirection());

		if (!level.getBlockState(fire).isAir()) {
			return false;
		}

		return PortalShape.findEmptyPortalShape(level, fire, Direction.Axis.X).isPresent()
				|| PortalShape.findEmptyPortalShape(level, fire, Direction.Axis.Z).isPresent();
	}

	/**
	 * Called as the player right-clicks a block, before the server is told: a block in {@link #ACTIVATIONS} gets its
	 * item, from the hotbar, or else brought down from the inventory while standing still. Not while sneaking, so that
	 * a block can still be placed against it. Returns whether the slot was changed.
	 */
	public static boolean useOn(Minecraft client, LocalPlayer player, InteractionHand hand, BlockHitResult hit) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (hand != InteractionHand.MAIN_HAND || !config.enabled || !config.smartTool || !config.rightClickActivate || player.isSpectator()
				|| player.isSecondaryUseActive() || HeldUse.isActive()) {
			return false;
		}

		Activation activation = activationFor(player.level(), hit);

		if (activation == null) {
			return false;
		}

		return bringToHand(client, player, config, stack -> activation.items().indexOf(stack.getItem()));
	}

	/**
	 * Right Click Activate on water or ice: right-clicking water, or the top of ice, with nothing nearer in the way,
	 * switches to a boat, a plain one before one with a chest, so the click places it. Called as the use key is
	 * pressed, before the game handles it, since the crosshair looks through water and a click on it would otherwise
	 * not reach a block. Not while sneaking, riding, or holding something that does its own thing with water, such as a
	 * bucket or lily pad; on ice, not while holding a block, which is placed there instead.
	 */
	public static boolean useOnWater(Minecraft client, LocalPlayer player) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (!config.enabled || !config.smartTool || !config.rightClickActivate || player.isSpectator() || player.isSecondaryUseActive()
				|| player.isPassenger() || HeldUse.isActive() || client.hitResult == null || client.hitResult.getType() == HitResult.Type.ENTITY
				|| usesWater(player.getMainHandItem()) || usesWater(player.getOffhandItem())
				|| !aimsAtWater(player) && (player.getMainHandItem().getItem() instanceof BlockItem || !aimsAtIce(player))) {
			return false;
		}

		return bringToHand(client, player, config, SmartTool::boatRank);
	}

	/** Whether the player looks at the top of ice, packed ice or blue ice, within reach. */
	public static boolean aimsAtIce(LocalPlayer player) {
		if (!(player.pick(player.blockInteractionRange(), 1F, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
				|| hit.getDirection() != Direction.UP) {
			return false;
		}

		return player.level().getBlockState(hit.getBlockPos()).is(BlockTags.ICE);
	}

	/** Whether the player looks at the top of water, within reach, before any block. */
	public static boolean aimsAtWater(LocalPlayer player) {
		if (!(player.pick(player.blockInteractionRange(), 1F, true) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return false;
		}

		Level level = player.level();
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		return level.getFluidState(pos).is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty();
	}

	/** Plain boats and rafts first, then boats with a chest, or -1 for anything else. */
	private static int boatRank(ItemStack stack) {
		return stack.is(ItemTags.CHEST_BOATS) ? 1 : stack.is(ItemTags.BOATS) || stack.getItem() instanceof BoatItem ? 0 : -1;
	}

	/** Items that do something of their own when used on water, left in hand. */
	private static boolean usesWater(ItemStack stack) {
		return boatRank(stack) >= 0 || stack.getItem() instanceof BucketItem || stack.is(Items.GLASS_BOTTLE) || stack.is(Items.LILY_PAD)
				|| stack.is(Items.FROGSPAWN);
	}

	/**
	 * Switches to the best item by {@code rank} (lowest first, -1 for none): from the hotbar, or else brought down from
	 * the inventory while standing still. Already in hand, nothing changes. Returns whether the slot was changed.
	 */
	private static boolean bringToHand(Minecraft client, LocalPlayer player, JuiceClientConfig config, ToIntFunction<ItemStack> rank) {
		Inventory inventory = player.getInventory();

		if (rank.applyAsInt(inventory.getSelectedItem()) >= 0 || rank.applyAsInt(player.getOffhandItem()) >= 0) {
			// Already in hand: what was in hand before stays to go back to.
			lastMined = ticks;
			return false;
		}

		int slot = best(rank, inventory, 0, Inventory.getSelectionSize());

		if (slot < 0) {
			int stored = best(rank, inventory, Inventory.getSelectionSize(), Inventory.INVENTORY_SIZE);

			// Moving items while running gets the player held back by anticheats, so only standing still.
			if (stored < 0 || client.gui.screen() != null || !player.inventoryMenu.getCarried().isEmpty() || AutoTotem.isMoving(player)) {
				return false;
			}

			slot = AutoEat.freeHotbarSlot(inventory, config, inventory.getItem(stored));

			if (slot < 0) {
				return false;
			}

			client.gameMode.handleContainerInput(player.inventoryMenu.containerId, stored, slot, ContainerInput.SWAP, player);
			InventoryClicks.finish(client, player);
		}

		pendingPos = null;
		switchTo(player, slot);
		lastMined = ticks;
		return true;
	}

	private static Activation activationFor(Level level, BlockHitResult hit) {
		BlockState state = level.getBlockState(hit.getBlockPos());

		for (Activation activation : ACTIVATIONS) {
			if (activation.target().test(level, hit, state)) {
				return activation;
			}
		}

		return null;
	}

	/** The slot between {@code from} and {@code to} with the best ranked item that won't break, or -1. */
	private static int best(ToIntFunction<ItemStack> ranking, Inventory inventory, int from, int to) {
		int best = -1;
		int bestRank = Integer.MAX_VALUE;

		for (int slot = from; slot < to; slot++) {
			ItemStack stack = inventory.getItem(slot);
			int rank = stack.isEmpty() ? -1 : ranking.applyAsInt(stack);

			if (rank >= 0 && rank < bestRank && !nearlyBroken(stack)) {
				best = slot;
				bestRank = rank;
			}
		}

		return best;
	}

	/** Mining on from one block to another keeps the slot from before the first switch to go back to. */
	private static void switchTo(LocalPlayer player, int slot) {
		if (returnSlot < 0) {
			returnSlot = player.getInventory().getSelectedSlot();
		}

		toolSlot = slot;
		player.getInventory().setSelectedSlot(slot);
	}

	/** A pickaxe, shovel, axe, hoe or shears: tools Smart Tool switches between, unlike a sword or anything else. */
	public static boolean isMiningTool(ItemStack stack) {
		return stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.HOES) || stack.is(Items.SHEARS);
	}

	/** Whether a tool is in hand only until mining stops. */
	public static boolean isHoldingTool() {
		return returnSlot >= 0;
	}

	/** Whether a switch is waiting on the delay, for tests. */
	public static boolean isPending() {
		return pendingPos != null;
	}
}
