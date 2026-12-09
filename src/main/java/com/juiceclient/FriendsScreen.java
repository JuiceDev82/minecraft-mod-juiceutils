package com.juiceclient;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * The friends, then everyone else on the server's player list, each with a button to make them a friend or not. A
 * name typed in the search box that isn't listed, such as someone offline, is added with the Add button.
 */
public class FriendsScreen extends SearchListScreen<String> {
	private static final Component FRIEND = Component.translatable("options.juiceclient.friends.friend").withStyle(ChatFormatting.GREEN);
	private static final Component NOT_FRIEND = Component.translatable("options.juiceclient.friends.notFriend").withStyle(ChatFormatting.GRAY);

	private final List<String> names;
	private Button add;

	public FriendsScreen(Screen lastScreen) {
		this(lastScreen, new ArrayList<>());
	}

	private FriendsScreen(Screen lastScreen, List<String> names) {
		super(lastScreen, Component.translatable("options.juiceclient.friends.title"), names);
		this.names = names;
		this.refreshNames();
	}

	/** Friends first, then the others online, each sorted by name. */
	private void refreshNames() {
		TreeSet<String> others = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		others.addAll(Friends.onlineNames(Minecraft.getInstance()));
		List<String> friends = JuiceClient.CONFIG.friends();
		others.removeIf(JuiceClient.CONFIG::isFriend);
		this.names.clear();
		this.names.addAll(friends);
		this.names.addAll(others);
	}

	@Override
	protected Component name(String name) {
		return Component.literal(name);
	}

	@Override
	protected AbstractWidget createRow(Component label, String name) {
		return CycleButton.booleanBuilder(FRIEND, NOT_FRIEND, JuiceClient.CONFIG.isFriend(name))
				.create(label, (button, value) -> JuiceClient.CONFIG.setFriend(name, value));
	}

	@Override
	protected void showRows(String filter) {
		super.showRows(filter);

		if (this.add != null) {
			this.add.active = canAdd(filter);
		}
	}

	private static boolean canAdd(String name) {
		return name.matches("\\w{3,16}") && !JuiceClient.CONFIG.isFriend(name);
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		this.add = footer.addChild(Button.builder(Component.translatable("options.juiceclient.friends.add"), button -> {
			String name = this.search.getValue().trim();

			if (canAdd(name)) {
				JuiceClient.CONFIG.setFriend(name, true);
				this.refreshNames();
				this.search.setValue("");
			}
		}).build());
		this.add.active = false;
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).build());
	}

	@Override
	public void removed() {
		super.removed();
		JuiceClient.CONFIG.save();
	}
}
