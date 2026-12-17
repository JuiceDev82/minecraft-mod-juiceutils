package com.juiceclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

/** Chooses which mobs get a tracer, from everything in the registry including modded mobs. */
public class MobTracerScreen extends SearchListScreen<EntityType<?>> {
	private static final Component TRACED = Component.translatable("options.juiceclient.mob.traced").withStyle(ChatFormatting.RED);
	private static final Component NOT_TRACED = Component.translatable("options.juiceclient.mob.notTraced").withStyle(ChatFormatting.GRAY);

	public MobTracerScreen(Screen lastScreen) {
		super(lastScreen, Component.translatable("options.juiceclient.mobTracerMobs.title"), tracedFirst());
	}

	// Sorted once on opening, so that rows don't jump around while they're being clicked.
	private static List<EntityType<?>> tracedFirst() {
		JuiceClientConfig config = JuiceClient.CONFIG;
		List<EntityType<?>> mobs = new ArrayList<>(JuiceClientMobsScreen.mobTypes());
		mobs.sort(Comparator.<EntityType<?>, Boolean>comparing(type -> !config.isMobTraced(type))
				.thenComparing(type -> type.getDescription().getString()));
		return mobs;
	}

	@Override
	protected Component name(EntityType<?> type) {
		return type.getDescription();
	}

	@Override
	protected List<Choice<EntityType<?>>> choices() {
		return onOrOff(TRACED, NOT_TRACED, JuiceClient.CONFIG::setMobTraced);
	}

	@Override
	protected AbstractWidget createRow(Component name, EntityType<?> type) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		return CycleButton.booleanBuilder(TRACED, NOT_TRACED, config.isMobTraced(type))
				.create(name, (button, value) -> config.setMobTraced(type, value));
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("options.juiceclient.putAllItems.clear"), button -> {
			JuiceClient.CONFIG.clearMobTracers();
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
