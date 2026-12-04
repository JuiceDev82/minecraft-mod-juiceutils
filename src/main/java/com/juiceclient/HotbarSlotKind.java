package com.juiceclient;

import java.util.Locale;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;

/** What a hotbar slot is kept filled with by Hotbar Fill. {@link #ITEM} is one item the player chose. */
public enum HotbarSlotKind {
	NONE(stack -> false),
	SWORD(stack -> stack.is(ItemTags.SWORDS)),
	AXE(stack -> stack.is(ItemTags.AXES)),
	PICKAXE(stack -> stack.is(ItemTags.PICKAXES)),
	SHOVEL(stack -> stack.is(ItemTags.SHOVELS)),
	HOE(stack -> stack.is(ItemTags.HOES)),
	MACE(stack -> stack.is(Items.MACE)),
	SPEAR(stack -> stack.is(ItemTags.SPEARS)),
	BOW(stack -> stack.is(Items.BOW)),
	CROSSBOW(stack -> stack.is(Items.CROSSBOW)),
	TRIDENT(stack -> stack.is(Items.TRIDENT)),
	FOOD(stack -> stack.has(DataComponents.FOOD) && !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE)),
	GOLDEN_APPLE(stack -> stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)),
	ENDER_PEARL(stack -> stack.is(Items.ENDER_PEARL)),
	WIND_CHARGE(stack -> stack.is(Items.WIND_CHARGE)),
	FIREWORK_ROCKET(stack -> stack.is(Items.FIREWORK_ROCKET)),
	WATER_BUCKET(stack -> stack.is(Items.WATER_BUCKET)),
	COBWEB(stack -> stack.is(Items.COBWEB)),
	POTION(stack -> stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)),
	TOTEM(stack -> stack.is(Items.TOTEM_OF_UNDYING)),
	BLOCKS(HotbarSlotKind::isBuildingBlock),
	TORCH(stack -> stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH)),
	ITEM(stack -> false);

	private final Predicate<ItemStack> matches;
	private final Component label = Component.translatable("options.juiceclient.hotbarSlotKind." + this.name().toLowerCase(Locale.ROOT));

	HotbarSlotKind(Predicate<ItemStack> matches) {
		this.matches = matches;
	}

	public Component label() {
		return this.label;
	}

	/** Whether the stack is of this kind. {@link #ITEM} is matched against the chosen item instead. */
	public boolean matches(ItemStack stack) {
		return !stack.isEmpty() && this.matches.test(stack);
	}

	/** The kind a stack in the hotbar belongs to, or {@link #ITEM} for just that item when it's of none. */
	public static HotbarSlotKind guess(ItemStack stack) {
		for (HotbarSlotKind kind : values()) {
			if (kind.matches(stack)) {
				return kind;
			}
		}

		return ITEM;
	}

	/**
	 * Plain full blocks to build and bridge with: no sand or gravel that falls, nothing with contents such as chests or
	 * shulker boxes, and no ore or mineral blocks worth keeping.
	 */
	private static boolean isBuildingBlock(ItemStack stack) {
		if (!(stack.getItem() instanceof BlockItem blockItem)) {
			return false;
		}

		Block block = blockItem.getBlock();
		return !(block instanceof FallingBlock) && !(block instanceof EntityBlock)
				&& block.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
				&& ItemGroup.of(stack) != ItemGroup.MINERALS && ItemGroup.of(stack) != ItemGroup.REDSTONE && ItemGroup.of(stack) != ItemGroup.UTILITY;
	}
}
