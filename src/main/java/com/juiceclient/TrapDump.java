package com.juiceclient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The /trapdump command, run only on this computer: saves the blocks round the player, down to well below their feet,
 * to config/juiceclient-trapdump.txt, with the traps Trap ESP finds there, so that a hole it gets wrong can be built
 * again exactly and looked into.
 */
public final class TrapDump {
	private static final int RADIUS = 8;
	private static final int UP = 4;
	private static final int DOWN = 130;

	private TrapDump() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(ClientCommands.literal("trapdump")
				.executes(context -> {
					try {
						Path path = dump(Minecraft.getInstance());
						context.getSource().sendFeedback(Component.literal("Saved the blocks round you to " + path));
						return 1;
					} catch (IOException | RuntimeException e) {
						context.getSource().sendError(Component.literal("Couldn't save the blocks: " + e));
						return 0;
					}
				})));
	}

	/**
	 * Writes each column round the player as "x z" followed by runs of "fromY toY block", top down, where air is left
	 * out, then the traps found from where the player stands.
	 */
	public static Path dump(Minecraft client) throws IOException {
		LocalPlayer player = client.player;
		ClientLevel level = client.level;

		if (player == null || level == null) {
			throw new IllegalStateException("not in a world");
		}

		int px = player.getBlockX();
		int py = player.getBlockY();
		int pz = player.getBlockZ();
		int top = Math.min(py + UP, level.getMaxY());
		int bottom = Math.max(py - DOWN, level.getMinY());
		List<String> lines = new ArrayList<>();
		lines.add("player " + px + " " + py + " " + pz + " dimension " + level.dimension().identifier() + " range " + JuiceClient.CONFIG.trapEspRange
				+ " depth " + JuiceClient.CONFIG.trapEspDepth + " from " + top + " to " + bottom);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (int x = px - RADIUS; x <= px + RADIUS; x++) {
			for (int z = pz - RADIUS; z <= pz + RADIUS; z++) {
				StringBuilder line = new StringBuilder().append(x).append(' ').append(z);
				int runTop = top;
				String runBlock = null;

				for (int y = top; y >= bottom - 1; y--) {
					String block = y < bottom ? "end" : name(level.getBlockState(pos.set(x, y, z)));

					if (!block.equals(runBlock)) {
						if (runBlock != null && !runBlock.equals("minecraft:air")) {
							line.append(" | ").append(runTop).append(' ').append(y + 1).append(' ').append(runBlock);
						}

						runBlock = block;
						runTop = y;
					}
				}

				lines.add(line.toString());
			}
		}

		for (TrapEsp.Trap trap : TrapEsp.find(level, px, py, pz, JuiceClient.CONFIG.trapEspRange, JuiceClient.CONFIG.trapEspDepth)) {
			lines.add("trap " + trap);
		}

		Path path = FabricLoader.getInstance().getConfigDir().resolve("juiceclient-trapdump.txt");
		Files.write(path, lines, StandardCharsets.UTF_8);
		return path;
	}

	private static String name(BlockState state) {
		return BlockStateParser.serialize(state);
	}
}
