package com.juiceclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Stops a block from being broken when lava would flow out at the player through the hole: lava above it, behind it
 * or beside it, or below it when it's the block the player stands on. Nothing is sent to the server for a stopped
 * block, as if it was never clicked. Letting go of the attack key and clicking the same block again soon after breaks
 * it anyway, so lava can still be let out on purpose; holding the key down never does.
 * <p>
 * Fall Guard works the same way for the block the player stands on, when there's a long drop under it, and for the
 * floor a few blocks ahead, which the player would run into the hole of.
 */
public final class LavaGuard {
	/** How long after the first click a second click on the same block breaks it. */
	public static final int CONFIRM_TICKS = 40;
	/** How far down to look, through air, for lava to fall into from the block stood on. */
	private static final int FALL_DEPTH = 8;
	/** How many blocks of air under the block stood on make Fall Guard stop it. */
	public static final int FALL_GUARD_DEPTH = 10;
	/** How far ahead, from the player's middle to the block's, the floor is watched by Fall Guard. */
	public static final double FALL_GUARD_AHEAD = 3.5;
	/** Ahead means within about 60 degrees either side of where the player faces. */
	private static final double AHEAD_COSINE = 0.5;

	private static BlockPos blockedPos;
	private static int blockedAt;
	/** Whether the attack key was let go since the block was stopped. */
	private static boolean released;
	private static int ticks;

	private LavaGuard() {
	}

	public static void tick(Minecraft client) {
		ticks++;

		if (!client.options.keyAttack.isDown()) {
			released = true;
		}

		if (blockedPos != null && ticks - blockedAt > CONFIRM_TICKS) {
			blockedPos = null;
		}
	}

	/** Whether breaking the block at {@code pos}, clicked on its {@code face}, should be stopped, warning when it is. */
	public static boolean blocks(Minecraft client, BlockPos pos, Direction face) {
		LocalPlayer player = client.player;
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (player == null || client.level == null || !config.enabled || player.isCreative() || player.isSpectator()) {
			return false;
		}

		String where = config.lavaGuard ? lavaNear(client.level, player, pos, face) : null;
		String message;

		if (where != null) {
			message = "message.juiceclient.lavaGuard." + where;
		} else if (config.fallGuard && fallBelow(client.level, player, pos)) {
			message = "message.juiceclient.fallGuard";
		} else if (config.fallGuard && fallAhead(client.level, player, pos)) {
			message = "message.juiceclient.fallGuard.ahead";
		} else {
			return false;
		}

		if (pos.equals(blockedPos)) {
			if (released) {
				// Clicked again: the player means it.
				blockedPos = null;
				return false;
			}

			// Still held from the first click.
			blockedAt = ticks;
			return true;
		}

		blockedPos = pos.immutable();
		blockedAt = ticks;
		released = false;
		player.sendOverlayMessage(Component.translatable(message));
		client.getSoundManager().play(where != null ? SimpleSoundInstance.forUI(SoundEvents.LAVA_POP, 1.0F, 1.0F)
				: SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5F, 1.0F));
		return true;
	}

	/**
	 * Where lava next to the block would come from, as {@code above}, {@code behind}, {@code beside} or {@code below},
	 * or null when there's none. Lava doesn't flow upwards, so lava below only matters when the player would fall in.
	 */
	public static String lavaNear(Level level, LocalPlayer player, BlockPos pos, Direction face) {
		if (isLava(level, pos.above())) {
			return "above";
		}

		if (face.getAxis().isHorizontal() && isLava(level, pos.relative(face.getOpposite()))) {
			return "behind";
		}

		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (isLava(level, pos.relative(side))) {
				return "beside";
			}
		}

		if (wouldDrop(level, player, pos)) {
			BlockPos below = pos.below();

			for (int i = 0; i < FALL_DEPTH; i++, below = below.below()) {
				if (isLava(level, below)) {
					return "below";
				}

				if (!level.getBlockState(below).isAir()) {
					break;
				}
			}
		}

		return null;
	}

	/**
	 * Whether breaking the block the player stands on would drop them at least {@link #FALL_GUARD_DEPTH} blocks, through
	 * air or anything else without a collision shape. Water, cobwebs and powder snow in the drop break the fall, as
	 * does any block within it. Below the bottom of the world counts as a fall.
	 */
	public static boolean fallBelow(Level level, LocalPlayer player, BlockPos pos) {
		return wouldDrop(level, player, pos) && longDrop(level, pos);
	}

	/**
	 * Whether the block is part of the floor ahead, up to {@link #FALL_GUARD_AHEAD} blocks away in the direction the
	 * player faces and at the height they stand on, with a long drop under it: running on, they'd fall into the hole.
	 * A block the player stands on is left to {@link #fallBelow}.
	 */
	public static boolean fallAhead(Level level, LocalPlayer player, BlockPos pos) {
		if (new AABB(pos).intersects(feet(player)) || pos.getY() != Mth.floor(player.getY() - 0.5)) {
			return false;
		}

		double dx = pos.getX() + 0.5 - player.getX();
		double dz = pos.getZ() + 0.5 - player.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);

		if (distance > FALL_GUARD_AHEAD || distance < 1.0E-4) {
			return false;
		}

		Vec3 facing = Vec3.directionFromRotation(0F, player.getYRot());
		return (dx * facing.x + dz * facing.z) / distance >= AHEAD_COSINE && longDrop(level, pos);
	}

	/** Whether there are at least {@link #FALL_GUARD_DEPTH} blocks to fall under the block, nothing breaking the fall. */
	private static boolean longDrop(Level level, BlockPos pos) {
		BlockPos below = pos.below();

		for (int i = 0; i < FALL_GUARD_DEPTH; i++, below = below.below()) {
			if (below.getY() < level.getMinY()) {
				return true;
			}

			BlockState state = level.getBlockState(below);

			if (!state.getCollisionShape(level, below).isEmpty() || !state.getFluidState().isEmpty()
					|| state.is(Blocks.COBWEB) || state.is(Blocks.POWDER_SNOW)) {
				return false;
			}
		}

		return true;
	}

	private static boolean isLava(Level level, BlockPos pos) {
		return level.getFluidState(pos).is(FluidTags.LAVA);
	}

	/**
	 * Whether the player is on top of the block and would drop once it's gone: standing over the edge of another block
	 * too, they'd stay up.
	 */
	private static AABB feet(LocalPlayer player) {
		AABB box = player.getBoundingBox();
		return new AABB(box.minX, box.minY - 0.1, box.minZ, box.maxX, box.minY, box.maxZ);
	}

	private static boolean wouldDrop(Level level, LocalPlayer player, BlockPos pos) {
		AABB feet = feet(player);

		if (!new AABB(pos).intersects(feet)) {
			return false;
		}

		for (BlockPos other : BlockPos.betweenClosed(BlockPos.containing(feet.minX, feet.minY, feet.minZ),
				BlockPos.containing(feet.maxX - 1.0E-7, feet.maxY - 1.0E-7, feet.maxZ - 1.0E-7))) {
			if (!other.equals(pos) && !level.getBlockState(other).getCollisionShape(level, other).isEmpty()
					&& new AABB(other).intersects(feet)) {
				return false;
			}
		}

		return true;
	}
}
