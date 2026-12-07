package com.juiceclient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * The saved areas, newest first: clicking one places it round the player, in a single player world only, as only a
 * server places blocks.
 */
public class AreaListScreen extends SearchListScreen<Path> {
	public AreaListScreen(Screen lastScreen) {
		super(lastScreen, Component.translatable("options.juiceclient.loadArea.title"), AreaSave.list());
	}

	@Override
	protected Component name(Path file) {
		long size = AreaSave.size(file);
		return Component.literal(AreaSave.name(file)).append(Component.literal("  " + Math.max(1, size / 1024) + " KB").withStyle(ChatFormatting.GRAY));
	}

	@Override
	protected AbstractWidget createRow(Component name, Path file) {
		boolean singleplayer = this.minecraft.getSingleplayerServer() != null && this.minecraft.player != null;
		Button button = Button.builder(name, pressed -> {
			Component result = AreaSave.load(this.minecraft, file);
			this.minecraft.gui.setScreen(null);

			if (this.minecraft.player != null) {
				this.minecraft.player.sendSystemMessage(result);
			}
		}).tooltip(Tooltip.create(Component.translatable(singleplayer ? "options.juiceclient.loadArea.place" : "message.juiceclient.area.singleplayer"))).build();
		button.active = singleplayer;
		return button;
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("options.juiceclient.loadArea.folder"), button -> {
			try {
				Files.createDirectories(AreaSave.folder());
			} catch (IOException e) {
				JuiceClient.LOGGER.error("Failed to make the areas folder", e);
			}

			Util.getPlatform().openPath(AreaSave.folder());
		}).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).build());
	}
}
