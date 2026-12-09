package com.juiceclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Assigns each hotbar slot what Hotbar Fill keeps in it: a kind of thing, such as the best sword or any food, or one
 * item chosen from the list. The hotbar as it is can be taken as the starting point. There are two bars, A and B, that
 * the Hotbar Swap key switches between; the one shown first is the one in use.
 */
public class HotbarFillScreen extends OptionsSubScreen {
	/** The bar being edited. */
	private final int bar;

	public HotbarFillScreen(Screen lastScreen) {
		this(lastScreen, JuiceClient.CONFIG.hotbarBar);
	}

	private HotbarFillScreen(Screen lastScreen, int bar) {
		super(lastScreen, Minecraft.getInstance().options, Component.translatable("options.juiceclient.hotbarSlots.title"));
		this.bar = bar;
	}

	/**
	 * The same screen afresh, showing this bar. Rebuilding the widgets in place would leave the old list under the new
	 * one, still taking the clicks.
	 */
	private HotbarFillScreen refreshed(int bar) {
		return new HotbarFillScreen(this.lastScreen, bar);
	}

	private void refresh(int bar) {
		this.minecraft.gui.setScreen(this.refreshed(bar));
	}

	@Override
	protected void addOptions() {
		JuiceClientConfig config = JuiceClient.CONFIG;
		this.list.addBig(CycleButton.<Integer>builder(HotbarFillScreen::barLabel, this.bar)
				.withValues(JuiceClientConfig.BAR_A, JuiceClientConfig.BAR_B)
				.withTooltip(value -> Tooltip.create(Component.translatable("options.juiceclient.hotbarBar.tooltip")))
				.create(Component.translatable("options.juiceclient.hotbarBar"), (button, value) -> this.refresh(value)));
		int bar = this.bar;

		for (int slot = 0; slot < JuiceClientConfig.HOTBAR_SLOTS; slot++) {
			int index = slot;
			Item item = config.hotbarSlotItem(bar, slot);
			Component itemLabel = config.hotbarSlotKind(bar, slot) == HotbarSlotKind.ITEM && item != null
					? Component.translatable(item.getDescriptionId())
					: Component.translatable("options.juiceclient.hotbarSlots.chooseItem");
			this.list.addSmall(
					CycleButton.builder(HotbarSlotKind::label, config.hotbarSlotKind(bar, slot))
							.withValues(HotbarSlotKind.values())
							.create(Component.translatable("options.juiceclient.hotbarSlots.slot", slot + 1), (button, value) -> {
								config.setHotbarSlotKind(bar, index, value);
								this.refresh(bar);
							}),
					// Back to a fresh screen after picking, so the button shows the item picked.
					Button.builder(itemLabel, button -> this.minecraft.gui.setScreen(new ItemPickScreen(this.refreshed(bar),
							picked -> config.setHotbarSlotItem(bar, index, picked)))).build()
			);
		}
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		Button fromHotbar = footer.addChild(Button.builder(Component.translatable("options.juiceclient.hotbarSlots.fromHotbar"), button -> {
			fromHotbar(this.minecraft.player.getInventory(), JuiceClient.CONFIG, this.bar);
			this.refresh(this.bar);
		}).width(100).tooltip(Tooltip.create(Component.translatable("options.juiceclient.hotbarSlots.fromHotbar.tooltip"))).build());
		fromHotbar.active = this.minecraft.player != null;
		footer.addChild(Button.builder(Component.translatable("options.juiceclient.putAllItems.clear"), button -> {
			for (int slot = 0; slot < JuiceClientConfig.HOTBAR_SLOTS; slot++) {
				JuiceClient.CONFIG.setHotbarSlotKind(this.bar, slot, HotbarSlotKind.NONE);
			}

			this.refresh(this.bar);
		}).width(100).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(100).build());
	}

	/**
	 * Assigns each slot what's in it now: the kind it is, such as a sword or food, or else that one item. Empty slots are
	 * left unassigned.
	 */
	public static void fromHotbar(Inventory inventory, JuiceClientConfig config) {
		fromHotbar(inventory, config, config.hotbarBar);
	}

	public static void fromHotbar(Inventory inventory, JuiceClientConfig config, int bar) {
		for (int slot = 0; slot < JuiceClientConfig.HOTBAR_SLOTS; slot++) {
			ItemStack stack = inventory.getItem(slot);
			config.setHotbarSlotKind(bar, slot, HotbarSlotKind.NONE);

			if (stack.isEmpty()) {
				continue;
			}

			HotbarSlotKind kind = HotbarSlotKind.guess(stack);

			if (kind == HotbarSlotKind.ITEM) {
				config.setHotbarSlotItem(bar, slot, stack.getItem());
			} else {
				config.setHotbarSlotKind(bar, slot, kind);
			}
		}
	}

	private static Component barLabel(int bar) {
		Component name = HotbarSwap.barName(bar);
		return bar == JuiceClient.CONFIG.hotbarBar ? Component.translatable("options.juiceclient.hotbarBar.inUse", name) : name;
	}

	@Override
	public void removed() {
		super.removed();
		JuiceClient.CONFIG.save();
	}

	/** Picks one item, from everything in the registry including modded items. */
	private static class ItemPickScreen extends SearchListScreen<Item> {
		private final Consumer<Item> onPick;

		ItemPickScreen(Screen lastScreen, Consumer<Item> onPick) {
			super(lastScreen, Component.translatable("options.juiceclient.hotbarSlots.pickTitle"), allItems());
			this.onPick = onPick;
		}

		private static List<Item> allItems() {
			List<Item> items = new ArrayList<>();

			for (Item item : BuiltInRegistries.ITEM) {
				if (item != Items.AIR) {
					items.add(item);
				}
			}

			items.sort(Comparator.comparing(item -> Component.translatable(item.getDescriptionId()).getString()));
			return items;
		}

		@Override
		protected Component name(Item item) {
			return Component.translatable(item.getDescriptionId());
		}

		@Override
		protected AbstractWidget createRow(Component name, Item item) {
			return Button.builder(name, button -> {
				this.onPick.accept(item);
				this.onClose();
			}).build();
		}

		@Override
		protected void addFooter() {
			this.layout.addToFooter(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).build());
		}
	}
}
