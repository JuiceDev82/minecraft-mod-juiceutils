package com.juiceclient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * A list with one row per named entry, and a box to search those names. Lists whose rows are a choice also get a
 * button per choice beside the box, which makes that choice for every row the search found.
 */
abstract class SearchListScreen<T> extends OptionsSubScreen {
	private static final Component SEARCH_HINT = Component.translatable("options.juiceclient.search").withStyle(EditBox.SEARCH_HINT_STYLE);
	private static final int SEARCH_BOX_HEIGHT = 15;
	private static final int SEARCH_BOX_WIDTH = 200;
	private static final int MIN_SEARCH_BOX_WIDTH = 50;
	private static final int SPACING = 4;
	private static final int MARGIN = 8;

	private final Collection<T> entries;
	private final List<T> shown = new ArrayList<>();
	private final List<Button> setAllButtons = new ArrayList<>();
	private List<Choice<T>> choices = List.of();
	private EntryList entryList;
	protected EditBox search;

	SearchListScreen(Screen lastScreen, Component title, Collection<T> entries) {
		super(lastScreen, Minecraft.getInstance().options, title);
		this.entries = entries;
	}

	protected abstract Component name(T entry);

	protected abstract AbstractWidget createRow(Component name, T entry);

	/** What a row can be set to, each offered as a button that sets every row found by the search. None by default. */
	protected List<Choice<T>> choices() {
		return List.of();
	}

	/** The choices of a list whose rows are on or off. */
	protected static <T> List<Choice<T>> onOrOff(Component on, Component off, BiConsumer<T, Boolean> set) {
		return List.of(new Choice<>(on, entry -> set.accept(entry, true)), new Choice<>(off, entry -> set.accept(entry, false)));
	}

	@Override
	protected void addTitle() {
		LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(this.title, this.font));
		LinearLayout searchRow = header.addChild(LinearLayout.horizontal().spacing(SPACING));
		this.search = searchRow.addChild(new EditBox(this.font, 0, 0, SEARCH_BOX_WIDTH, SEARCH_BOX_HEIGHT, Component.empty()));
		this.search.setHint(SEARCH_HINT);
		this.choices = this.choices();
		this.setAllButtons.clear();

		for (Choice<T> choice : this.choices) {
			Component label = Component.translatable("options.juiceclient.setAll", choice.buttonLabel());
			this.setAllButtons.add(searchRow.addChild(Button.builder(label, button -> this.setAllShown(choice))
					.size(0, SEARCH_BOX_HEIGHT).build()));
		}

		this.fitSearchBox();
		this.layout.setHeaderHeight(12 + 9 + SEARCH_BOX_HEIGHT);
	}

	// The box gives up the width the buttons need on a narrow screen, and then the buttons get narrower, scrolling their text.
	private void fitSearchBox() {
		int room = this.width - 2 * MARGIN - this.setAllButtons.size() * SPACING;
		int wanted = this.setAllButtons.stream().mapToInt(this::wantedWidth).sum();
		int allowed = Math.min(wanted, room - MIN_SEARCH_BOX_WIDTH);
		this.setAllButtons.forEach(button -> button.setWidth(this.wantedWidth(button) * allowed / wanted));
		this.search.setWidth(Math.min(room - allowed, SEARCH_BOX_WIDTH));
	}

	private int wantedWidth(Button button) {
		return this.font.width(button.getMessage()) + 10;
	}

	@Override
	protected void repositionElements() {
		this.fitSearchBox();
		super.repositionElements();
	}

	private void setAllShown(Choice<T> choice) {
		this.shown.forEach(choice.set());
		double scroll = this.entryList.scrollAmount();
		this.showRows(this.search.getValue());
		this.entryList.setScrollAmount(scroll);
	}

	@Override
	protected void setInitialFocus() {
		this.setInitialFocus(this.search);
	}

	@Override
	protected void addContents() {
		this.entryList = this.layout.addToContents(new EntryList(this.minecraft, this.width, this));
		this.list = this.entryList;
		this.addOptions();
		this.search.setResponder(this::showRows);
	}

	@Override
	protected void addOptions() {
		this.showRows("");
	}

	protected void showRows(String filter) {
		String lowerCaseFilter = filter.toLowerCase(Locale.ROOT);
		this.entryList.clear();
		this.shown.clear();

		for (T entry : this.entries) {
			Component name = this.name(entry);

			if (name.getString().toLowerCase(Locale.ROOT).contains(lowerCaseFilter)) {
				this.entryList.addBig(this.createRow(name, entry));
				this.shown.add(entry);
			}
		}

		// Only for a search, so that one click can't set the whole registry, such as having Auto Drop throw out everything.
		boolean searching = !filter.isBlank();

		for (int i = 0; i < this.setAllButtons.size(); i++) {
			Button button = this.setAllButtons.get(i);
			button.active = searching && !this.shown.isEmpty();
			button.setTooltip(Tooltip.create(searching
					? Component.translatable("options.juiceclient.setAll.tooltip", this.shown.size(), this.choices.get(i).label())
					: Component.translatable("options.juiceclient.setAll.searchFirst")));
		}
	}

	/** The button can have a shorter label than the rows. */
	protected record Choice<T>(Component label, Component buttonLabel, Consumer<T> set) {
		Choice(Component label, Consumer<T> set) {
			this(label, label, set);
		}
	}

	private static class EntryList extends OptionsList {
		EntryList(Minecraft minecraft, int width, OptionsSubScreen screen) {
			super(minecraft, width, screen);
		}

		void clear() {
			this.clearEntries();
			this.setScrollAmount(0.0);
		}
	}
}
