package com.juiceclient;

import java.util.List;
import java.util.Optional;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Shows a picture of a filled map in its tooltip, wherever the tooltip shows: the inventory, a chest, a shulker box and
 * any other storage screen. The game only knows what a map looks like once the server has sent it, which happens while
 * the map is in your inventory or in an item frame you can see; a map that hasn't been sent yet says so instead.
 */
public final class MapPreview {
	/** Half the map's 128 pixels, so at GUI scale 2 each map pixel is one screen pixel. */
	public static final int SIZE = 64;
	private static final int MAP_PIXELS = 128;
	private static final int MARGIN = 2;

	private MapPreview() {
	}

	public static void register() {
		ClientTooltipComponentCallback.EVENT.register(component -> component instanceof Preview preview ? new ClientPreview(preview) : null);
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addNotLoaded(stack, lines));
	}

	/** The map picture for the stack's tooltip, if it's a map the game knows and the preview is on. */
	public static Optional<TooltipComponent> tooltipImage(ItemStack stack) {
		MapId id = stack.get(DataComponents.MAP_ID);
		if (id == null || !shown() || data(id) == null) {
			return Optional.empty();
		}
		return Optional.of(new Preview(id));
	}

	private static void addNotLoaded(ItemStack stack, List<Component> lines) {
		MapId id = stack.get(DataComponents.MAP_ID);
		if (id != null && shown() && data(id) == null && Minecraft.getInstance().level != null) {
			lines.add(Component.translatable("message.juiceclient.mapPreview.notLoaded").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static boolean shown() {
		return JuiceClient.CONFIG.enabled && JuiceClient.CONFIG.mapPreview;
	}

	private static MapItemSavedData data(MapId id) {
		Minecraft client = Minecraft.getInstance();
		return client.level == null ? null : client.level.getMapData(id);
	}

	public record Preview(MapId id) implements TooltipComponent {
	}

	private record ClientPreview(Preview preview) implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return SIZE + MARGIN * 2;
		}

		@Override
		public int getWidth(Font font) {
			return SIZE;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
			MapItemSavedData data = data(this.preview.id());
			if (data == null) {
				return;
			}
			Identifier texture = Minecraft.getInstance().getMapTextureManager().prepareMapTexture(this.preview.id(), data);
			graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + MARGIN, 0F, 0F, SIZE, SIZE, MAP_PIXELS, MAP_PIXELS, MAP_PIXELS, MAP_PIXELS);
		}
	}
}
