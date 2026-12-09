package com.juiceclient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Saves the area round the player as vanilla structure files, and places them back in a single player world.
 * <p>
 * Everything the game has been sent is saved: every block, air too, so that placing it clears what's in the way, and
 * what's in signs, banners and the like; item frames, glow item frames, paintings and armor stands, but no mobs. A
 * server doesn't send what's in a chest until it's opened, so what's in each container is remembered while its screen
 * is open, and put in when the area is saved. Parts in chunks that aren't loaded are left out, so they leave what's
 * there when placed.
 * <p>
 * So that the game doesn't stop while a big area is saved, its blocks are read a batch each tick, and the files are
 * made and written away from the game. Each copy is a folder in juiceclient-world-copies, in pieces of at most
 * {@link #PIECE} blocks each way, named by where they start, with area.nbt saying where the player stood. Each piece
 * can be placed with /place template too, at that offset.
 */
public final class AreaSave {
	public static final int MAX_RADIUS = 96;
	/** The most below or above the player's feet: the whole height of any world. */
	public static final int MAX_HEIGHT = 384;
	/** The biggest piece each way, as a file vanilla's tools handle easily. */
	public static final int PIECE = 64;
	/** How many blocks are read each tick, at most. */
	private static final int BLOCKS_PER_TICK = 150_000;
	/** The things kept from the area besides blocks: decorations, never mobs. */
	private static final Set<EntityType<?>> KEPT = Set.of(EntityTypes.ITEM_FRAME, EntityTypes.GLOW_ITEM_FRAME, EntityTypes.PAINTING, EntityTypes.ARMOR_STAND);
	/** How long after a block is clicked the screen it opens can follow, in ticks. */
	private static final int OPEN_TICKS = 20;
	private static final String INFO_FILE = "area.nbt";
	private static final String INFO_TAG = "juiceclient";

	/** The size of the pieces saved, smaller in tests to make several. */
	public static int pieceSize = PIECE;

	/** What's in containers that have been opened, by where they are, in the world they're in. */
	private static final Map<BlockPos, List<ItemStack>> contents = new HashMap<>();
	private static @Nullable ClientLevel contentsLevel;
	private static @Nullable BlockPos clicked;
	private static long clickedTick;
	private static long ticks;
	/** The open menu and the container it belongs to, or null when it belongs to none clicked. */
	private static int menuId = -1;
	private static @Nullable BlockPos menuPos;

	/** The save under way, being read, or being written. */
	private static @Nullable Job job;
	private static @Nullable CompletableFuture<Saved> writing;
	private static @Nullable Saved lastSaved;

	private AreaSave() {
	}

	public static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) {
				clicked = hit.getBlockPos().immutable();
				clickedTick = ticks;
			}

			return InteractionResult.PASS;
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			dispatcher.register(ClientCommands.literal("copyworld")
					.executes(context -> {
						JuiceClientConfig config = JuiceClient.CONFIG;
						return saveCommand(context, config.saveAreaRadius, config.saveAreaBelow, config.saveAreaAbove, config.saveAreaFullHeight);
					})
					.then(ClientCommands.literal("full")
							.executes(context -> saveCommand(context, JuiceClient.CONFIG.saveAreaRadius, 0, 0, true))
							.then(ClientCommands.argument("radius", IntegerArgumentType.integer(1, MAX_RADIUS))
									.executes(context -> saveCommand(context, IntegerArgumentType.getInteger(context, "radius"), 0, 0, true))))
					.then(ClientCommands.argument("radius", IntegerArgumentType.integer(1, MAX_RADIUS))
							.executes(context -> {
								int radius = IntegerArgumentType.getInteger(context, "radius");
								return saveCommand(context, radius, radius, radius, false);
							})
							.then(ClientCommands.argument("below", IntegerArgumentType.integer(0, MAX_HEIGHT))
									.then(ClientCommands.argument("above", IntegerArgumentType.integer(0, MAX_HEIGHT))
											.executes(context -> saveCommand(context, IntegerArgumentType.getInteger(context, "radius"),
													IntegerArgumentType.getInteger(context, "below"), IntegerArgumentType.getInteger(context, "above"), false))))));
			dispatcher.register(ClientCommands.literal("pasteworld")
					.then(ClientCommands.argument("name", StringArgumentType.word())
							.suggests((context, builder) -> {
								for (Path area : list()) {
									builder.suggest(name(area));
								}

								return builder.buildFuture();
							})
							.executes(context -> {
								String name = StringArgumentType.getString(context, "name");
								Path area = list().stream().filter(path -> name(path).equals(name)).findFirst().orElse(null);

								if (area == null) {
									context.getSource().sendError(Component.translatable("message.juiceclient.area.missing", name));
									return 0;
								}

								context.getSource().sendFeedback(load(Minecraft.getInstance(), area));
								return 1;
							})));
		});
	}

	private static int saveCommand(CommandContext<FabricClientCommandSource> context, int radius, int below, int above, boolean fullHeight) {
		Component started = start(Minecraft.getInstance(), radius, below, above, fullHeight);
		context.getSource().sendFeedback(started);
		return 1;
	}

	/**
	 * Starts saving the blocks within the radius of the player across, and the heights below and above their feet, or the
	 * world's whole height. Returns what to show: that it's started, or why it can't.
	 */
	public static Component start(Minecraft client, int radius, int below, int above, boolean fullHeight) {
		LocalPlayer player = client.player;
		ClientLevel level = client.level;

		if (player == null || level == null) {
			return Component.translatable("message.juiceclient.area.saveFailed", "not in a world").withStyle(ChatFormatting.RED);
		}

		if (isSaving()) {
			return Component.translatable("message.juiceclient.area.busy").withStyle(ChatFormatting.RED);
		}

		radius = Math.clamp(radius, 1, MAX_RADIUS);
		BlockPos feet = player.blockPosition();
		int minY = fullHeight ? level.getMinY() : Math.max(feet.getY() - Math.clamp(below, 0, MAX_HEIGHT), level.getMinY());
		int maxY = fullHeight ? level.getMaxY() : Math.min(feet.getY() + Math.clamp(above, 0, MAX_HEIGHT), level.getMaxY());
		job = new Job(level, feet, new BlockPos(feet.getX() - radius, minY, feet.getZ() - radius), new BlockPos(feet.getX() + radius, maxY, feet.getZ() + radius));
		lastSaved = null;
		return Component.translatable("message.juiceclient.area.saving", job.total);
	}

	public static boolean isSaving() {
		return job != null || writing != null;
	}

	/** The last save finished, for tests. */
	public static @Nullable Saved lastSaved() {
		return lastSaved;
	}

	public static void tick(Minecraft client) {
		ticks++;

		if (client.level != contentsLevel) {
			contents.clear();
			contentsLevel = client.level;
			menuId = -1;
		}

		rememberOpenContainer(client);
		tickSave(client);
	}

	/** Reads the next batch of the save under way, and says when it's done. */
	private static void tickSave(Minecraft client) {
		if (writing != null && writing.isDone()) {
			Component message;

			try {
				lastSaved = writing.join();
				message = lastSaved.message();
			} catch (RuntimeException e) {
				JuiceClient.LOGGER.error("Failed to save the area", e);
				message = Component.translatable("message.juiceclient.area.saveFailed", String.valueOf(e.getCause() != null ? e.getCause().getMessage() : e.getMessage()))
						.withStyle(ChatFormatting.RED);
			}

			writing = null;

			if (client.player != null) {
				client.player.sendSystemMessage(message);
			}
		}

		Job current = job;

		if (current == null) {
			return;
		}

		if (client.level != current.level || client.player == null) {
			job = null;
			return;
		}

		if (current.read()) {
			job = null;
			writing = CompletableFuture.supplyAsync(() -> {
				try {
					return current.write();
				} catch (IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
			});
			client.player.sendOverlayMessage(Component.translatable("message.juiceclient.area.writing"));
		} else if (ticks % 5 == 0) {
			client.player.sendOverlayMessage(Component.translatable("message.juiceclient.area.progress", current.done * 100L / Math.max(1, current.total)));
		}
	}

	/** Remembers what's in the container whose screen is open, when it was opened by clicking it. */
	private static void rememberOpenContainer(Minecraft client) {
		if (client.player == null || client.level == null || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)
				|| screen.getMenu() == client.player.inventoryMenu) {
			menuId = -1;
			return;
		}

		AbstractContainerMenu menu = screen.getMenu();

		if (menu.containerId != menuId) {
			menuId = menu.containerId;
			menuPos = clicked != null && ticks - clickedTick <= OPEN_TICKS ? clicked : null;
			clicked = null;
		}

		if (menuPos != null) {
			remember(client.level, client.player, menu, menuPos);
		}
	}

	private static void remember(ClientLevel level, LocalPlayer player, AbstractContainerMenu menu, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof BaseContainerBlockEntity container)) {
			return;
		}

		List<ItemStack> items = new ArrayList<>();

		for (Slot slot : menu.slots) {
			if (slot.container != player.getInventory()) {
				items.add(slot.getItem().copy());
			}
		}

		BlockState state = level.getBlockState(pos);
		int size = container.getContainerSize();

		// A double chest's screen has both halves: the right-hand one's first.
		if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE && items.size() == size * 2) {
			BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
			boolean right = state.getValue(ChestBlock.TYPE) == ChestType.RIGHT;
			contents.put(right ? pos : other, List.copyOf(items.subList(0, size)));
			contents.put(right ? other : pos, List.copyOf(items.subList(size, size * 2)));
		} else if (items.size() == size) {
			contents.put(pos.immutable(), List.copyOf(items));
		}
	}

	/** What's remembered in a container, for tests. */
	public static @Nullable List<ItemStack> remembered(BlockPos pos) {
		return contents.get(pos);
	}

	/** A saved area: its folder, its pieces, and how many blocks, things and containers' contents went in. */
	public record Saved(Path folder, int pieces, int blocks, int entities, int containers, int missingChunks) {
		Component message() {
			Component name = Component.literal(AreaSave.name(this.folder)).withStyle(ChatFormatting.YELLOW);
			Component message = Component.translatable("message.juiceclient.area.saved", name, this.blocks, this.entities, this.containers, this.pieces);
			return this.missingChunks == 0 ? message
					: message.copy().append(" ").append(Component.translatable("message.juiceclient.area.missingChunks", this.missingChunks).withStyle(ChatFormatting.GOLD));
		}
	}

	/** A save under way: the blocks, read a batch a tick into a compact form, then made into files away from the game. */
	private static final class Job {
		final ClientLevel level;
		final BlockPos feet;
		final BlockPos min;
		final int sizeX;
		final int sizeY;
		final int sizeZ;
		final int total;
		/** For each block, one more than its index in the palette, or 0 where its chunk isn't loaded. */
		final int[] states;
		final List<BlockState> palette = new ArrayList<>();
		final Map<BlockState, Integer> paletteIndex = new HashMap<>();
		/** The block entities' data, by index. */
		final Map<Integer, CompoundTag> blockEntities = new HashMap<>();
		final List<SavedEntity> entities = new ArrayList<>();
		final String name;
		final String dimension;
		int containers;
		int missingChunks;
		/** The next column to read, and how many blocks have been. */
		int column;
		int done;

		Job(ClientLevel level, BlockPos feet, BlockPos min, BlockPos max) {
			this.level = level;
			this.feet = feet;
			this.min = min;
			this.sizeX = max.getX() - min.getX() + 1;
			this.sizeY = max.getY() - min.getY() + 1;
			this.sizeZ = max.getZ() - min.getZ() + 1;
			this.total = this.sizeX * this.sizeY * this.sizeZ;
			this.states = new int[this.total];
			this.dimension = level.dimension().identifier().toString();
			String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
			this.name = (level.dimension().identifier().getPath() + "_" + feet.getX() + "_" + feet.getY() + "_" + feet.getZ() + "_" + stamp)
					.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");

			for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
				for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
					this.missingChunks += level.getChunkSource().getChunk(cx, cz, false) == null ? 1 : 0;
				}
			}

			// Things are few: taken all at once, as they are now.
			for (Entity entity : level.getEntitiesOfClass(Entity.class, AABB.encapsulatingFullBlocks(min, max), entity -> KEPT.contains(entity.getType()))) {
				TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());

				if (entity.save(output)) {
					Vec3 relative = entity.position().subtract(min.getX(), min.getY(), min.getZ());
					BlockPos blockPos = entity instanceof Painting painting ? painting.getPos().subtract(min) : BlockPos.containing(relative);
					this.entities.add(new SavedEntity(relative, blockPos, output.buildResult()));
				}
			}
		}

		/** Reads the next columns, as many as fit in a tick. Returns whether every one has been. */
		boolean read() {
			int columns = this.sizeX * this.sizeZ;
			int end = Math.min(columns, this.column + Math.max(1, BLOCKS_PER_TICK / this.sizeY));
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

			for (; this.column < end; this.column++) {
				int x = this.column % this.sizeX;
				int z = this.column / this.sizeX;
				int worldX = this.min.getX() + x;
				int worldZ = this.min.getZ() + z;
				LevelChunk chunk = this.level.getChunkSource().getChunk(worldX >> 4, worldZ >> 4, false);
				this.done += this.sizeY;

				if (chunk == null) {
					continue;
				}

				for (int y = 0; y < this.sizeY; y++) {
					pos.set(worldX, this.min.getY() + y, worldZ);
					BlockState state = chunk.getBlockState(pos);
					int index = (y * this.sizeZ + z) * this.sizeX + x;
					Integer id = this.paletteIndex.get(state);

					if (id == null) {
						id = this.palette.size();
						this.palette.add(state);
						this.paletteIndex.put(state, id);
					}

					this.states[index] = id + 1;

					if (state.hasBlockEntity()) {
						BlockEntity blockEntity = chunk.getBlockEntity(pos);

						if (blockEntity != null) {
							this.blockEntities.put(index, this.blockEntityData(blockEntity, pos));
						}
					}
				}
			}

			return this.column >= columns;
		}

		private CompoundTag blockEntityData(BlockEntity blockEntity, BlockPos pos) {
			TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, this.level.registryAccess());
			blockEntity.saveWithId(output);
			CompoundTag nbt = output.buildResult();
			List<ItemStack> items = contents.get(pos);

			if (items != null && blockEntity instanceof BaseContainerBlockEntity) {
				ListTag list = new ListTag();
				var ops = this.level.registryAccess().createSerializationContext(NbtOps.INSTANCE);

				for (int slot = 0; slot < items.size(); slot++) {
					if (!items.get(slot).isEmpty()) {
						ItemStackWithSlot.CODEC.encodeStart(ops, new ItemStackWithSlot(slot, items.get(slot))).result().ifPresent(list::add);
					}
				}

				nbt.put("Items", list);
				this.containers++;
			}

			return nbt;
		}

		/** Makes the files, a piece at a time so that only one is ever held whole. */
		Saved write() throws IOException {
			Path folder = folder().resolve(this.name);
			Files.createDirectories(folder);
			int piece = Math.max(1, pieceSize);
			int pieces = 0;
			int blocks = 0;

			for (int py = 0; py < this.sizeY; py += piece) {
				for (int pz = 0; pz < this.sizeZ; pz += piece) {
					for (int px = 0; px < this.sizeX; px += piece) {
						int count = this.writePiece(folder, px, py, pz, Math.min(piece, this.sizeX - px), Math.min(piece, this.sizeY - py), Math.min(piece, this.sizeZ - pz));

						if (count > 0) {
							pieces++;
							blocks += count;
						}
					}
				}
			}

			CompoundTag info = new CompoundTag();
			info.put("player", ints(this.feet.getX() - this.min.getX(), this.feet.getY() - this.min.getY(), this.feet.getZ() - this.min.getZ()));
			info.put("origin", ints(this.min.getX(), this.min.getY(), this.min.getZ()));
			info.put("size", ints(this.sizeX, this.sizeY, this.sizeZ));
			info.putString("dimension", this.dimension);
			CompoundTag tag = new CompoundTag();
			tag.put(INFO_TAG, info);
			NbtUtils.addCurrentDataVersion(tag);
			NbtIo.writeCompressed(tag, folder.resolve(INFO_FILE));
			return new Saved(folder, pieces, blocks, this.entities.size(), this.containers, this.missingChunks);
		}

		/** Writes one piece, named by where it starts in the area. Returns how many blocks went in, none for a piece not loaded. */
		private int writePiece(Path folder, int px, int py, int pz, int sx, int sy, int sz) throws IOException {
			Map<Integer, Integer> local = new LinkedHashMap<>();
			// In the order the game places a structure's blocks: full blocks, then the rest, then those with block entities.
			ListTag full = new ListTag();
			ListTag other = new ListTag();
			ListTag withEntities = new ListTag();

			for (int y = 0; y < sy; y++) {
				for (int x = 0; x < sx; x++) {
					for (int z = 0; z < sz; z++) {
						int index = ((py + y) * this.sizeZ + pz + z) * this.sizeX + px + x;
						int id = this.states[index] - 1;

						if (id < 0) {
							continue;
						}

						BlockState state = this.palette.get(id);
						CompoundTag block = new CompoundTag();
						block.put("pos", ints(x, y, z));
						block.putInt("state", local.computeIfAbsent(id, key -> local.size()));
						CompoundTag nbt = this.blockEntities.get(index);

						if (nbt != null) {
							block.put("nbt", nbt);
							withEntities.add(block);
						} else if (!state.getBlock().hasDynamicShape() && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
							full.add(block);
						} else {
							other.add(block);
						}
					}
				}
			}

			int count = full.size() + other.size() + withEntities.size();

			if (count == 0) {
				return 0;
			}

			ListTag blocks = new ListTag();
			blocks.addAll(full);
			blocks.addAll(other);
			blocks.addAll(withEntities);
			ListTag palette = new ListTag();
			local.keySet().forEach(id -> palette.add(NbtUtils.writeBlockState(this.palette.get(id))));
			ListTag entities = new ListTag();

			for (SavedEntity entity : this.entities) {
				BlockPos at = entity.blockPos();

				if (inPiece(at.getX(), px, sx, this.sizeX) && inPiece(at.getY(), py, sy, this.sizeY) && inPiece(at.getZ(), pz, sz, this.sizeZ)) {
					CompoundTag entry = new CompoundTag();
					ListTag entityPos = new ListTag();
					entityPos.add(DoubleTag.valueOf(entity.pos().x - px));
					entityPos.add(DoubleTag.valueOf(entity.pos().y - py));
					entityPos.add(DoubleTag.valueOf(entity.pos().z - pz));
					entry.put("pos", entityPos);
					entry.put("blockPos", ints(at.getX() - px, at.getY() - py, at.getZ() - pz));
					entry.put("nbt", entity.nbt());
					entities.add(entry);
				}
			}

			CompoundTag tag = new CompoundTag();
			tag.put("size", ints(sx, sy, sz));
			tag.put("palette", palette);
			tag.put("blocks", blocks);
			tag.put("entities", entities);
			NbtUtils.addCurrentDataVersion(tag);
			NbtIo.writeCompressed(tag, folder.resolve(px + "_" + py + "_" + pz + ".nbt"));
			return count;
		}

		/** Whether a spot is in the piece; one just outside the area, as a painting's can be, goes in the piece at that edge. */
		private static boolean inPiece(int at, int start, int size, int areaSize) {
			int clamped = Math.clamp(at, 0, areaSize - 1);
			return clamped >= start && clamped < start + size;
		}
	}

	private record SavedEntity(Vec3 pos, BlockPos blockPos, CompoundTag nbt) {
	}

	private static ListTag ints(int... values) {
		ListTag list = new ListTag();

		for (int value : values) {
			list.add(IntTag.valueOf(value));
		}

		return list;
	}

	/** A piece to place: its file and where it starts in the area. */
	private record Piece(Path file, BlockPos offset) {
	}

	/**
	 * Places a saved area in the single player world, so that the spot the player stood on when it was saved is where
	 * they stand now: a piece at a time, as the server has time. Returns what happened, to show; on a server it can't be
	 * done, as only the server places blocks.
	 */
	public static Component load(Minecraft client, Path area) {
		MinecraftServer server = client.getSingleplayerServer();
		LocalPlayer player = client.player;

		if (server == null || player == null || client.level == null) {
			return Component.translatable("message.juiceclient.area.singleplayer").withStyle(ChatFormatting.RED);
		}

		CompoundTag info;
		Deque<Piece> pieces = new ArrayDeque<>();

		try {
			if (Files.isDirectory(area)) {
				info = NbtIo.readCompressed(area.resolve(INFO_FILE), NbtAccounter.unlimitedHeap()).getCompoundOrEmpty(INFO_TAG);

				try (Stream<Path> files = Files.list(area)) {
					for (Path file : files.toList()) {
						String[] parts = name(file).split("_");

						if (file.toString().endsWith(".nbt") && parts.length == 3) {
							pieces.add(new Piece(file, new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]))));
						}
					}
				}
			} else {
				// A single file, as the first saves were.
				info = NbtIo.readCompressed(area, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty(INFO_TAG);
				pieces.add(new Piece(area, BlockPos.ZERO));
			}
		} catch (IOException | RuntimeException e) {
			JuiceClient.LOGGER.error("Failed to read the area {}", area, e);
			return Component.translatable("message.juiceclient.area.loadFailed", String.valueOf(e.getMessage())).withStyle(ChatFormatting.RED);
		}

		int[] stood = info.getListOrEmpty("player").stream().mapToInt(value -> value.asInt().orElse(0)).toArray();
		BlockPos feet = player.blockPosition();
		BlockPos origin = stood.length == 3 ? feet.offset(-stood[0], -stood[1], -stood[2]) : feet;
		ResourceKey<Level> dimension = client.level.dimension();
		int count = pieces.size();
		server.execute(new Runnable() {
			@Override
			public void run() {
				ServerLevel level = server.getLevel(dimension);
				Piece piece = pieces.poll();

				if (level == null || piece == null) {
					return;
				}

				try {
					StructureTemplate template = new StructureTemplate();
					template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), NbtIo.readCompressed(piece.file(), NbtAccounter.unlimitedHeap()));
					BlockPos at = origin.offset(piece.offset());
					template.placeInWorld(level, at, at, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
				} catch (IOException | RuntimeException e) {
					JuiceClient.LOGGER.error("Failed to place {}", piece.file(), e);
				}

				// The next piece when the server next has time, so that a big area doesn't hold it up all at once.
				if (!pieces.isEmpty()) {
					server.execute(this);
				}
			}
		});
		return Component.translatable("message.juiceclient.area.loaded", Component.literal(name(area)).withStyle(ChatFormatting.YELLOW), count);
	}

	/** Where copies go: the folder they went in before World Copy had its name is moved there. */
	public static Path folder() {
		Path folder = FabricLoader.getInstance().getGameDir().resolve("juiceclient-world-copies");
		Path old = FabricLoader.getInstance().getGameDir().resolve("juiceclient-areas");

		if (Files.isDirectory(old) && !Files.exists(folder)) {
			try {
				Files.move(old, folder);
			} catch (IOException e) {
				JuiceClient.LOGGER.warn("Couldn't move {} to {}", old, folder, e);
			}
		}

		return folder;
	}

	/** The saved areas, newest first: folders of pieces, and single files from before. */
	public static List<Path> list() {
		if (!Files.isDirectory(folder())) {
			return List.of();
		}

		try (Stream<Path> files = Files.list(folder())) {
			return files.filter(file -> Files.isRegularFile(file.resolve(INFO_FILE)) || file.getFileName().toString().endsWith(".nbt"))
					.sorted((a, b) -> Long.compare(modified(b), modified(a)))
					.toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	private static long modified(Path file) {
		try {
			return Files.getLastModifiedTime(file).toMillis();
		} catch (IOException e) {
			return 0;
		}
	}

	public static String name(Path file) {
		String name = file.getFileName().toString();
		return name.endsWith(".nbt") ? name.substring(0, name.length() - 4) : name;
	}

	/** The size of a saved area on disk, all its pieces. */
	public static long size(Path area) {
		if (!Files.isDirectory(area)) {
			try {
				return Files.size(area);
			} catch (IOException e) {
				return 0;
			}
		}

		try (Stream<Path> files = Files.list(area)) {
			return files.mapToLong(file -> {
				try {
					return Files.size(file);
				} catch (IOException e) {
					return 0;
				}
			}).sum();
		} catch (IOException e) {
			return 0;
		}
	}
}
