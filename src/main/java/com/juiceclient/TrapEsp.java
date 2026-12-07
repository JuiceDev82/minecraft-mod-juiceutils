package com.juiceclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Finds fall traps around the player: holes one to three blocks across that drop a long way below the ground around
 * them, such as a 1x1 shaft dug down and left open. Two ways of finding the ground are used. Out in the open, the height
 * of each column that the game already keeps, leaves left out, finds traps on any hill or under a tree. Under a roof,
 * as in the Nether or a cave, that height is the roof, so the floor near the player's own level is looked for as well.
 * Water, cobwebs, powder snow or something to climb in the drop, or slime at the bottom, make a hole safe, so it isn't
 * marked; lava at the bottom is.
 */
public final class TrapEsp {
	/** The widest a hole can be, across either way, to count as a trap rather than a pit or ravine. */
	public static final int MAX_WIDTH = 3;
	/** How far round the player the floor near their level is looked for: it reads many more blocks than the heights. */
	public static final int MAX_LEVEL_RANGE = 40;
	/** How far above the player's feet the floor is looked for, as a path climbs. */
	private static final int LEVEL_UP = 8;
	/** How far below the deepest a trap must be that the floor is looked for, as a path goes down. */
	private static final int LEVEL_DOWN = 8;
	/** How often the area is gone through again, in ticks. */
	private static final int SCAN_TICKS = 10;
	private static final int MAX_TRAPS = 64;
	private static final int UNLOADED = Integer.MIN_VALUE;
	/** A column that's solid through the part looked at: a wall, with no floor in it, never part of a hole or its ground. */
	private static final int WALL = Integer.MAX_VALUE;
	/** A column of the hole that something breaks a fall down. */
	private static final int SAFE = Integer.MIN_VALUE;

	/** A trap: the hole's columns, from the lowest point of its bottom up to the ground around it. */
	public record Trap(int minX, int minZ, int maxX, int maxZ, int bottomY, int groundY, int depth) {
		public AABB box() {
			return new AABB(this.minX, this.bottomY, this.minZ, this.maxX + 1, this.groundY, this.maxZ + 1);
		}

		public double distanceSqr(double x, double z) {
			double dx = Math.max(Math.max(this.minX - x, x - (this.maxX + 1)), 0);
			double dz = Math.max(Math.max(this.minZ - z, z - (this.maxZ + 1)), 0);
			return dx * dx + dz * dz;
		}

		boolean overlaps(Trap other) {
			return this.minX <= other.maxX && other.minX <= this.maxX && this.minZ <= other.maxZ && other.minZ <= this.maxZ;
		}
	}

	private List<Trap> traps = List.of();
	private @Nullable ClientLevel level;
	/** The scan under way: its blocks are read a few rows a tick, so that no one tick does all the work. */
	private @Nullable WalkInScan scan;

	public void tick(Minecraft client) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (client.level == null || client.player == null || !config.enabled || !config.trapEsp) {
			this.traps = List.of();
			this.level = null;
			this.scan = null;
			return;
		}

		// A new world: the old one's traps are somewhere else.
		if (client.level != this.level) {
			this.traps = List.of();
			this.level = client.level;
			this.scan = null;
		}

		if (this.scan == null) {
			this.scan = new WalkInScan(client.level, client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ(),
					Math.min(config.trapEspRange, MAX_LEVEL_RANGE), config.trapEspDepth);
		}

		WalkInScan scan = this.scan;

		if (scan.read((scan.size + SCAN_TICKS - 1) / SCAN_TICKS)) {
			this.traps = withOpenTraps(client.level, scan.centerX, scan.centerZ, config.trapEspRange, config.trapEspDepth, scan.finish());
			this.scan = null;
		}
	}

	public List<Trap> traps() {
		return this.traps;
	}

	/** Forces the next tick to scan, for tests. */
	public void rescan() {
		this.scan = null;
	}

	/** The traps within range of a column, nearest first, for a player whose feet are at the given height. */
	public static List<Trap> find(ClientLevel level, int centerX, int feetY, int centerZ, int range, int minDepth) {
		WalkInScan scan = new WalkInScan(level, centerX, feetY, centerZ, Math.min(range, MAX_LEVEL_RANGE), minDepth);
		scan.read(Integer.MAX_VALUE);
		return withOpenTraps(level, centerX, centerZ, range, minDepth, scan.finish());
	}

	/** The traps found under the open sky, joined with those found from where a player can walk, nearest first. */
	private static List<Trap> withOpenTraps(ClientLevel level, int centerX, int centerZ, int range, int minDepth, List<Trap> nearTraps) {
		List<Trap> traps = new ArrayList<>();
		Area open = new Area(centerX, centerZ, range);
		open.heights = openHeights(level, open);
		open.findHoles(level, minDepth, traps);

		// Out in the open, both find the same holes.
		for (Trap trap : nearTraps) {
			if (traps.stream().noneMatch(trap::overlaps)) {
				traps.add(trap);
			}
		}

		traps.removeIf(trap -> trap.distanceSqr(centerX + 0.5, centerZ + 0.5) > (double) range * range);
		traps.sort(Comparator.comparingDouble(trap -> trap.distanceSqr(centerX + 0.5, centerZ + 0.5)));
		return traps.size() > MAX_TRAPS ? List.copyOf(traps.subList(0, MAX_TRAPS)) : traps;
	}

	/** The columns round the player, with one hole's width of margin all round, so that every hole in range has its whole rim. */
	private static final class Area {
		final int size;
		final int originX;
		final int originZ;
		/** For each column, the height of the first block above its floor, or {@link #WALL} or {@link #UNLOADED}. */
		int[] heights;

		Area(int centerX, int centerZ, int range) {
			this.size = range * 2 + 1 + 2 * (MAX_WIDTH + 1);
			this.originX = centerX - range - (MAX_WIDTH + 1);
			this.originZ = centerZ - range - (MAX_WIDTH + 1);
		}

		void findHoles(ClientLevel level, int minDepth, List<Trap> traps) {
			int size = this.size;
			int[] heights = this.heights;
			boolean[] visited = new boolean[size * size];

			for (int z = 1; z < size - 1; z++) {
				for (int x = 1; x < size - 1; x++) {
					int index = z * size + x;
					int height = heights[index];

					if (visited[index] || height == UNLOADED || height == WALL) {
						continue;
					}

					// Only a column with ground well above it beside it can be part of a hole.
					int ground = Math.max(Math.max(floor(heights[index - 1]), floor(heights[index + 1])), Math.max(floor(heights[index - size]), floor(heights[index + size])));

					if (ground == UNLOADED || ground - height < minDepth) {
						continue;
					}

					Trap trap = this.hole(level, visited, x, z, ground - minDepth, minDepth);

					if (trap != null) {
						traps.add(trap);
					}
				}
			}
		}

		/** A column's height as ground beside a hole: a wall isn't ground to fall from. */
		private static int floor(int height) {
			return height == WALL ? UNLOADED : height;
		}

		/**
		 * Gathers the columns of the hole that a column is in: those next to each other lower than the ground by the
		 * depth. Returns null when they spread wider than a trap, the ground around isn't high enough above all of them,
		 * or something in the drop breaks a fall.
		 */
		private @Nullable Trap hole(ClientLevel level, boolean[] visited, int startX, int startZ, int below, int minDepth) {
			int size = this.size;
			int[] heights = this.heights;
			int minX = startX, maxX = startX, minZ = startZ, maxZ = startZ;
			int count = 0;
			int top = 0;
			int[] columns = new int[MAX_WIDTH * MAX_WIDTH];
			int[] stack = new int[MAX_WIDTH * MAX_WIDTH + 1];
			int start = startZ * size + startX;
			stack[top++] = start;
			visited[start] = true;

			while (top > 0) {
				int index = stack[--top];
				int x = index % size;
				int z = index / size;
				minX = Math.min(minX, x);
				maxX = Math.max(maxX, x);
				minZ = Math.min(minZ, z);
				maxZ = Math.max(maxZ, z);

				if (maxX - minX >= MAX_WIDTH || maxZ - minZ >= MAX_WIDTH || x == 0 || z == 0 || x == size - 1 || z == size - 1) {
					return null;
				}

				columns[count++] = index;

				for (int next : new int[] {index - 1, index + 1, index - size, index + size}) {
					int height = heights[next];

					if (!visited[next] && height != UNLOADED && height != WALL && height <= below) {
						if (top == stack.length) {
							return null;
						}

						visited[next] = true;
						stack[top++] = next;
					}
				}
			}

			// The ground around: the lowest of the columns beside the hole that aren't walls, from which the fall starts.
			int ground = Integer.MAX_VALUE;

			for (int i = 0; i < count; i++) {
				int index = columns[i];

				for (int next : new int[] {index - 1, index + 1, index - size, index + size}) {
					if (contains(columns, count, next) || heights[next] == WALL) {
						continue;
					}

					if (heights[next] == UNLOADED) {
						return null;
					}

					ground = Math.min(ground, heights[next]);
				}
			}

			if (ground == Integer.MAX_VALUE) {
				return null;
			}

			// The real bottom of each column, which the heights may only reach part of the way down to; and closed in all
			// round at the entrance, as a hole dug in a floor.
			int[] fall = deadlyFall(level, this.originX, this.originZ, size, columns, count, ground, minDepth);

			if (fall == null || !enclosed(level, this.originX, this.originZ, size, columns, count, ground)) {
				return null;
			}

			return new Trap(this.originX + minX, this.originZ + minZ, this.originX + maxX, this.originZ + maxZ, fall[1], ground, fall[0]);
		}
	}

	private static boolean contains(int[] columns, int count, int index) {
		for (int i = 0; i < count; i++) {
			if (columns[i] == index) {
				return true;
			}
		}

		return false;
	}

	/**
	 * The falls into a hole's columns that hurt: those at least the depth, with nothing to break them. Returns the
	 * shortest of them and the lowest bottom, or null for none. One column with water at the bottom doesn't make the
	 * rest of the hole safe to fall into.
	 */
	private static int @Nullable [] deadlyFall(ClientLevel level, int areaX, int areaZ, int size, int[] columns, int count, int ground, int minDepth) {
		int shortest = Integer.MAX_VALUE;
		int lowestBottom = Integer.MAX_VALUE;

		for (int i = 0; i < count; i++) {
			int bottom = bottom(level, areaX + columns[i] % size, areaZ + columns[i] / size, ground);

			if (bottom != SAFE && ground - bottom >= minDepth) {
				shortest = Math.min(shortest, ground - bottom);
				lowestBottom = Math.min(lowestBottom, bottom);
			}
		}

		return shortest == Integer.MAX_VALUE ? null : new int[] {shortest, lowestBottom};
	}

	/**
	 * How far down a fall from the ground goes in a column of a hole: the height of the first block above what's landed
	 * on, the bottom of the world for none, or {@link #SAFE} when something breaks the fall. Leaves are fallen through,
	 * as they're often laid over a trap to hide it.
	 */
	private static int bottom(ClientLevel level, int x, int z, int ground) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int y = ground - 1; y >= level.getMinY(); y--) {
			BlockState state = level.getBlockState(pos.set(x, y, z));

			if (state.is(BlockTags.CLIMBABLE) || state.is(Blocks.COBWEB) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SCAFFOLDING)
					|| state.getFluidState().is(FluidTags.WATER) || state.is(Blocks.SLIME_BLOCK)) {
				return SAFE;
			}

			if (!state.getFluidState().isEmpty() || !state.is(BlockTags.LEAVES) && !state.getCollisionShape(level, pos).isEmpty()) {
				return y + 1;
			}
		}

		return level.getMinY();
	}

	/** Each column's height from what the game keeps: the first block above the highest that blocks movement, leaves left out. */
	private static int[] openHeights(ClientLevel level, Area area) {
		int size = area.size;
		int[] heights = new int[size * size];
		LevelChunk chunk = null;

		for (int z = 0; z < size; z++) {
			for (int x = 0; x < size; x++) {
				int worldX = area.originX + x;
				int worldZ = area.originZ + z;

				if (chunk == null || chunk.getPos().x() != worldX >> 4 || chunk.getPos().z() != worldZ >> 4) {
					chunk = level.getChunkSource().getChunk(worldX >> 4, worldZ >> 4, false);
				}

				heights[z * size + x] = chunk == null ? UNLOADED : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ) + 1;
			}
		}

		return heights;
	}

	/**
	 * Under a roof, where the heights the game keeps are the roof's, traps are found from where a player can walk. A spot
	 * is walked into when it and the block above are open, which is anything without a collision box, and it's a drop
	 * when the blocks under it are open, with nothing to break a fall, for at least the depth. It's a trap when its
	 * opening is at most {@link #MAX_WIDTH} across, somewhere beside it can be stood on, and its entrance is closed in all
	 * round, however wide it gets further down: a hole in a path, with or without walls beside the path, but not the drop off a cliff or beside
	 * a bridge.
	 */
	private static final class WalkInScan {
		final ClientLevel level;
		final Area area;
		final int centerX;
		final int centerZ;
		final int size;
		final int feetY;
		final int minDepth;
		/** Bit b of each column's masks is the block at lowest + b, from the deepest a drop is followed to a head's height above the highest feet looked at. */
		final int lowest;
		final int top;
		final long all;
		final long[] open;
		final long[] fallOpen;
		final boolean[] loaded;
		/** The next row of columns to read. */
		int row;

		WalkInScan(ClientLevel level, int centerX, int feetY, int centerZ, int range, int minDepth) {
			this.level = level;
			this.area = new Area(centerX, centerZ, range);
			this.centerX = centerX;
			this.centerZ = centerZ;
			this.size = this.area.size;
			this.feetY = feetY;
			this.minDepth = minDepth;
			this.lowest = Math.max(feetY - LEVEL_DOWN - minDepth - 1, level.getMinY());
			this.top = Math.min(Math.max(feetY + LEVEL_UP + 1, this.lowest), level.getMaxY());
			this.all = this.top - this.lowest >= Long.SIZE - 1 ? 0 : (1L << (this.top - this.lowest + 1)) - 1;
			this.open = new long[this.size * this.size];
			this.fallOpen = new long[this.size * this.size];
			this.loaded = new boolean[this.size * this.size];
		}

		/** Reads the blocks of some more rows of columns. Returns whether every row has been read. */
		boolean read(int rows) {
			int size = this.size;
			int lowest = this.lowest;
			Area area = this.area;
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			LevelChunk chunk = null;
			int end = (int) Math.min((long) this.row + rows, size);

			for (int z = this.row; z < end; z++) {
				for (int x = 0; x < size; x++) {
					int worldX = area.originX + x;
					int worldZ = area.originZ + z;

					if (chunk == null || chunk.getPos().x() != worldX >> 4 || chunk.getPos().z() != worldZ >> 4) {
						chunk = this.level.getChunkSource().getChunk(worldX >> 4, worldZ >> 4, false);
					}

					if (chunk == null || this.all == 0) {
						continue;
					}

					int index = z * size + x;
					this.loaded[index] = true;
					long columnOpen = 0;
					long columnFallOpen = 0;
					net.minecraft.world.level.chunk.LevelChunkSection[] sections = chunk.getSections();

					for (int y = lowest; y <= this.top; y++) {
						int sectionIndex = chunk.getSectionIndex(y);
						BlockState state = sectionIndex < 0 || sectionIndex >= sections.length ? Blocks.AIR.defaultBlockState()
								: sections[sectionIndex].getBlockState(worldX & 15, y & 15, worldZ & 15);
						pos.set(worldX, y, worldZ);

						if (state.isAir() || state.getCollisionShape(this.level, pos).isEmpty()) {
							columnOpen |= 1L << (y - lowest);

							if (!breaksFall(state)) {
								columnFallOpen |= 1L << (y - lowest);
							}
						}
					}

					this.open[index] = columnOpen;
					this.fallOpen[index] = columnFallOpen;
				}
			}

			this.row = end;
			return end >= size;
		}

		/** The traps in what's been read. */
		List<Trap> finish() {
			if (this.all == 0) {
				return List.of();
			}

			ClientLevel level = this.level;
			Area area = this.area;
			int size = this.size;
			int feetY = this.feetY;
			int minDepth = this.minDepth;
			int lowest = this.lowest;
			int top = this.top;
			long all = this.all;
			long[] open = this.open;
			boolean[] loaded = this.loaded;
			long[] fallOpen = this.fallOpen;

		// Where feet can go, a drop of the depth under them, and somewhere to stand, for each column.
		int firstFeet = Math.max(feetY - LEVEL_DOWN, lowest + minDepth) - lowest;
		int lastFeet = top - 1 - lowest;

		if (firstFeet > lastFeet) {
			return List.of();
		}

		long feetLevels = ((1L << (lastFeet + 1)) - 1) & ~((1L << firstFeet) - 1);
		long[] drop = new long[size * size];
		long[] stand = new long[size * size];

		for (int index = 0; index < size * size; index++) {
			if (!loaded[index]) {
				continue;
			}

			long columnOpen = open[index];
			long solid = ~columnOpen & all;
			long below = fallOpen[index] << 1;
			long run = below;

			for (int j = 1; j < minDepth; j++) {
				run &= below << j;
			}

			drop[index] = columnOpen & (columnOpen >>> 1) & run & feetLevels;
			stand[index] = (solid << 1) & columnOpen & (columnOpen >>> 1) & feetLevels;
		}

		// A drop in a run of more than a trap's width, either way, is part of something wider, such as the drop off a
		// cliff or a lava sea: left out before anything is gathered, as it's most of the work otherwise.
		long[] wide = new long[size * size];

		for (int z = 0; z < size; z++) {
			for (int x = 0; x + MAX_WIDTH < size; x++) {
				markWide(drop, wide, z * size + x, 1);
			}
		}

		for (int z = 0; z + MAX_WIDTH < size; z++) {
			for (int x = 0; x < size; x++) {
				markWide(drop, wide, z * size + x, size);
			}
		}

		long[] narrow = new long[size * size];

		for (int index = 0; index < size * size; index++) {
			narrow[index] = drop[index] & ~wide[index];
		}

		// Openings of a drop, by feet height and column, that are narrow enough, walked into, and closed in at the entrance.
		List<Trap> traps = new ArrayList<>();
		// For each column, the feet heights it's been gathered at.
		long[] seen = new long[size * size];
		it.unimi.dsi.fastutil.ints.IntArrayList stack = new it.unimi.dsi.fastutil.ints.IntArrayList();

		for (int z = MAX_WIDTH + 1; z < size - MAX_WIDTH - 1; z++) {
			for (int x = MAX_WIDTH + 1; x < size - MAX_WIDTH - 1; x++) {
				int start = z * size + x;
				long bits = narrow[start] & ~seen[start];

				while (bits != 0) {
					int bit = Long.numberOfTrailingZeros(bits);
					bits &= bits - 1;

					if ((seen[start] & 1L << bit) == 0) {
						seen[start] |= 1L << bit;
						Trap trap = walkInHole(level, area, drop, narrow, stand, open, loaded, seen, stack, start, bit, lowest, minDepth);

						if (trap != null) {
							traps.add(trap);
						}
					}
				}
			}
		}

		return traps;
		}
	}

	/**
	 * Gathers the opening that a drop is in, at one feet height, and makes it a trap when it's at most
	 * {@link #MAX_WIDTH} across, somewhere beside it can be stood on, and its entrance is closed in all round, as a
	 * hole dug in a floor. The open drop off a cliff or beside a bridge has nothing round it.
	 */
	private static @Nullable Trap walkInHole(ClientLevel level, Area area, long[] drop, long[] narrow, long[] stand, long[] open, boolean[] loaded,
			long[] seen, it.unimi.dsi.fastutil.ints.IntArrayList stack, int start, int bit, int lowest, int minDepth) {
		int size = area.size;
		long mask = 1L << bit;
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		int[] columns = new int[MAX_WIDTH * MAX_WIDTH];
		int count = 0;
		boolean tooWide = false;
		stack.clear();
		stack.add(start);

		// Gathered in full even when too wide, so that the rest of a wide drop isn't gone through again.
		while (!stack.isEmpty()) {
			int index = stack.removeInt(stack.size() - 1);
			int x = index % size;
			int z = index / size;
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);

			if (maxX - minX >= MAX_WIDTH || maxZ - minZ >= MAX_WIDTH || x == 0 || z == 0 || x == size - 1 || z == size - 1) {
				tooWide = true;
			} else if (!tooWide) {
				columns[count++] = index;
			}

			if (x == 0 || z == 0 || x == size - 1 || z == size - 1) {
				continue;
			}

			for (int next : new int[] {index - 1, index + 1, index - size, index + size}) {
				if ((drop[next] & mask) == 0 || (seen[next] & mask) != 0) {
					continue;
				}

				seen[next] |= mask;

				// Joined to a wide drop: not a trap, and the wide drop isn't followed.
				if ((narrow[next] & mask) == 0) {
					tooWide = true;
				} else {
					stack.add(next);
				}
			}
		}

		if (tooWide) {
			return null;
		}

		boolean walkedInto = false;

		for (int i = 0; i < count; i++) {
			for (int next : new int[] {columns[i] - 1, columns[i] + 1, columns[i] - size, columns[i] + size}) {
				if (contains(columns, count, next)) {
					continue;
				}

				if (!loaded[next]) {
					return null;
				}

				walkedInto |= (stand[next] & mask) != 0;
			}
		}

		int ground = lowest + bit;

		if (!walkedInto || !enclosed(level, area.originX, area.originZ, size, columns, count, ground)) {
			return null;
		}
		int[] fall = deadlyFall(level, area.originX, area.originZ, size, columns, count, ground, minDepth);
		return fall == null ? null : new Trap(area.originX + minX, area.originZ + minZ, area.originX + maxX, area.originZ + maxZ, fall[1], ground, fall[0]);
	}

	/** Marks the drops at the heights where one more than a trap's width of them follow on from a column, one way. */
	private static void markWide(long[] drop, long[] wide, int index, int step) {
		long run = drop[index];

		for (int i = 1; i <= MAX_WIDTH && run != 0; i++) {
			run &= drop[index + i * step];
		}

		if (run != 0) {
			for (int i = 0; i <= MAX_WIDTH; i++) {
				wide[index + i * step] |= run;
			}
		}
	}

	/**
	 * Whether a hole's entrance is closed in all round: in the layer just under the ground, the open blocks joined to its
	 * columns stay within a trap's width, as a hole dug in a floor. Below that the drop can open out as wide as it likes.
	 * The drop off a cliff, or beside a bridge or ledge, spreads out in that layer, so it isn't a trap.
	 */
	private static boolean enclosed(ClientLevel level, int areaX, int areaZ, int size, int[] columns, int count, int ground) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int[] xs = new int[count];
		int[] zs = new int[count];
		int originX = Integer.MAX_VALUE, originZ = Integer.MAX_VALUE;

		for (int i = 0; i < count; i++) {
			xs[i] = areaX + columns[i] % size;
			zs[i] = areaZ + columns[i] / size;
			originX = Math.min(originX, xs[i]);
			originZ = Math.min(originZ, zs[i]);
		}

		// A grid round the opening, a trap's width out each way: reaching its edge means opening out.
		originX -= MAX_WIDTH;
		originZ -= MAX_WIDTH;
		int span = MAX_WIDTH * 3;
		boolean[] queued = new boolean[span * span];
		int[] stack = new int[span * span];
		int top = 0;
		int y = ground - 1;
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

		for (int i = 0; i < count; i++) {
			int cell = (zs[i] - originZ) * span + xs[i] - originX;
			queued[cell] = true;
			stack[top++] = cell;
		}

		while (top > 0) {
			int cell = stack[--top];
			int x = cell % span;
			int z = cell / span;

			if (!isOpen(level, pos.set(originX + x, y, originZ + z))) {
				continue;
			}

			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);

			if (maxX - minX >= MAX_WIDTH || maxZ - minZ >= MAX_WIDTH || x == 0 || z == 0 || x == span - 1 || z == span - 1) {
				return false;
			}

			for (int next : new int[] {cell - 1, cell + 1, cell - span, cell + span}) {
				if (!queued[next]) {
					queued[next] = true;
					stack[top++] = next;
				}
			}
		}

		return true;
	}

	private static boolean isOpen(ClientLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.getCollisionShape(level, pos).isEmpty();
	}

	/** Something that a fall through it stops at, or slows enough, to take no damage. */
	private static boolean breaksFall(BlockState state) {
		return state.is(BlockTags.CLIMBABLE) || state.is(Blocks.COBWEB) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SCAFFOLDING)
				|| state.getFluidState().is(FluidTags.WATER);
	}
}
