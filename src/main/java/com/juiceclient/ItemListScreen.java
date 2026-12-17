package com.juiceclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Sets what's done with each item, such as which ones Auto Drop throws out, for everything in the registry including
 * modded items. Clicking a row goes through the values in order.
 */
public class ItemListScreen<V> extends SearchListScreen<Item> {
	private final List<V> values;
	private final Function<V, Component> label;
	private final Function<V, Component> shortLabel;
	private final Function<Item, V> value;
	private final BiConsumer<Item, V> setValue;
	private final Runnable clear;

	private ItemListScreen(Screen lastScreen, Component title, List<V> values, V unchosen, Function<V, Component> label, Function<V, Component> shortLabel,
			Function<Item, V> value, BiConsumer<Item, V> setValue, Runnable clear) {
		super(lastScreen, title, chosenFirst(values, unchosen, value));
		this.values = values;
		this.label = label;
		this.shortLabel = shortLabel;
		this.value = value;
		this.setValue = setValue;
		this.clear = clear;
	}

	public static ItemListScreen<AutoDropMode> autoDrop(Screen lastScreen) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		return new ItemListScreen<>(lastScreen, Component.translatable("options.juiceclient.autoDropItems.title"),
				List.of(AutoDropMode.values()), AutoDropMode.KEEP, AutoDropMode::label, AutoDropMode::shortLabel,
				config::autoDropMode, config::setAutoDropMode, config::clearAutoDropItems);
	}

	public static ItemListScreen<Boolean> antiDrop(Screen lastScreen) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		Component protect = Component.translatable("options.juiceclient.antiDropItems.protect").withStyle(ChatFormatting.GREEN);
		Component allow = Component.translatable("options.juiceclient.antiDropItems.allow").withStyle(ChatFormatting.GRAY);
		Function<Boolean, Component> label = listed -> listed ? protect : allow;
		return new ItemListScreen<>(lastScreen, Component.translatable("options.juiceclient.antiDropItems.title"),
				List.of(true, false), false, label, label, config::isAntiDropListed, config::setAntiDropItem, config::clearAntiDropItems);
	}

	// Sorted once on opening, so that rows don't jump around while they're being clicked.
	private static <V> List<Item> chosenFirst(List<V> values, V unchosen, Function<Item, V> value) {
		List<Item> items = new ArrayList<>();

		for (Item item : BuiltInRegistries.ITEM) {
			if (item != Items.AIR) {
				items.add(item);
			}
		}

		items.sort(Comparator.comparing((Item item) -> value.apply(item).equals(unchosen))
				.thenComparingInt(item -> values.indexOf(value.apply(item)))
				.thenComparing(item -> itemName(item).getString()));
		return items;
	}

	// From the item's translation rather than an ItemStack, whose data components aren't there yet on the title screen.
	private static Component itemName(Item item) {
		return Component.translatable(item.getDescriptionId());
	}

	@Override
	protected Component name(Item item) {
		return itemName(item);
	}

	@Override
	protected List<Choice<Item>> choices() {
		return this.values.stream().map(value -> new Choice<Item>(this.label.apply(value), this.shortLabel.apply(value), item -> this.setValue.accept(item, value))).toList();
	}

	@Override
	protected AbstractWidget createRow(Component name, Item item) {
		return CycleButton.builder(this.label, this.value.apply(item))
				.withValues(this.values)
				.create(name, (button, value) -> this.setValue.accept(item, value));
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("options.juiceclient.putAllItems.clear"), button -> {
			this.clear.run();
			this.showRows(this.search.getValue());
		}).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).build());
	}

	@Override
	public void removed() {
		super.removed();
		JuiceClient.CONFIG.save();
	}
}
