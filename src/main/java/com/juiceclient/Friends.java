package com.juiceclient;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/**
 * The friends list: friends are highlighted in their own color and can be left out of the player range alerts. Kept by
 * name, matched ignoring case, and changed on the Friends screen or with {@code /jfriend add|remove|list}. The command
 * has its own name so it doesn't hide a server's {@code /friend}.
 */
public final class Friends {
	private Friends() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(ClientCommands.literal("jfriend")
				.executes(Friends::list)
				.then(ClientCommands.literal("list").executes(Friends::list))
				.then(ClientCommands.literal("add")
						.then(ClientCommands.argument("name", StringArgumentType.word())
								.suggests((context, builder) -> {
									for (String name : onlineNames(Minecraft.getInstance())) {
										if (!JuiceClient.CONFIG.isFriend(name)) {
											builder.suggest(name);
										}
									}

									return builder.buildFuture();
								})
								.executes(context -> change(context, true))))
				.then(ClientCommands.literal("remove")
						.then(ClientCommands.argument("name", StringArgumentType.word())
								.suggests((context, builder) -> {
									for (String name : JuiceClient.CONFIG.friends()) {
										builder.suggest(name);
									}

									return builder.buildFuture();
								})
								.executes(context -> change(context, false))))));
	}

	private static int change(CommandContext<FabricClientCommandSource> context, boolean friend) {
		String name = StringArgumentType.getString(context, "name");
		boolean changed = JuiceClient.CONFIG.setFriend(name, friend);

		if (changed) {
			JuiceClient.CONFIG.save();
		}

		String key = friend ? changed ? "message.juiceclient.friend.added" : "message.juiceclient.friend.already"
				: changed ? "message.juiceclient.friend.removed" : "message.juiceclient.friend.notFriend";
		context.getSource().sendFeedback(Component.translatable(key, Component.literal(name).withStyle(ChatFormatting.GREEN)));
		return changed ? 1 : 0;
	}

	private static int list(CommandContext<FabricClientCommandSource> context) {
		List<String> friends = JuiceClient.CONFIG.friends();
		context.getSource().sendFeedback(friends.isEmpty() ? Component.translatable("message.juiceclient.friend.none")
				: Component.translatable("message.juiceclient.friend.list", friends.size(), Component.literal(String.join(", ", friends)).withStyle(ChatFormatting.GREEN)));
		return friends.size();
	}

	/** The names on the server's player list, sorted, leaving out the player's own. */
	public static List<String> onlineNames(Minecraft client) {
		ClientPacketListener connection = client.getConnection();
		TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

		if (connection != null) {
			String self = client.player != null ? client.player.getGameProfile().name() : "";

			for (PlayerInfo info : connection.getOnlinePlayers()) {
				String name = info.getProfile().name();

				// Servers fill their tab list with fake entries for decoration, which aren't valid player names.
				if (!name.equalsIgnoreCase(self) && name.matches("\\w{3,16}")) {
					names.add(name);
				}
			}
		}

		return new ArrayList<>(names);
	}
}
