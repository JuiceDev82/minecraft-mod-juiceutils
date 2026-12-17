package com.juiceclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/**
 * Chooses which sounds are muted, from every sound the game knows, resource packs' and other mods' too. Sounds heard
 * in the last two minutes come first, the latest at the top, then the muted ones, then the rest by name. Each is named
 * by its subtitle where it has one, with its id, so searching either finds it.
 */
public class SoundMuteScreen extends SearchListScreen<Identifier> {
	private static final Component MUTED = Component.translatable("options.juiceclient.sound.muted").withStyle(ChatFormatting.RED);
	private static final Component PLAYING = Component.translatable("options.juiceclient.sound.playing").withStyle(ChatFormatting.GRAY);

	public SoundMuteScreen(Screen lastScreen) {
		super(lastScreen, Component.translatable("options.juiceclient.mutedSounds.title"), ordered());
	}

	// Sorted once on opening, so that rows don't jump around while they're being clicked.
	private static List<Identifier> ordered() {
		JuiceClientConfig config = JuiceClient.CONFIG;
		List<Identifier> sounds = new ArrayList<>(Minecraft.getInstance().getSoundManager().getAvailableSounds());
		sounds.sort(Comparator.<Identifier>comparingLong(id -> -SoundMute.lastHeard(id))
				.thenComparing(id -> !config.isSoundMuted(id))
				.thenComparing(Identifier::toString));
		return sounds;
	}

	@Override
	protected Component name(Identifier id) {
		Component subtitle = SoundMute.subtitle(id);
		String path = id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? id.getPath() : id.toString();
		MutableComponent name = subtitle == null ? Component.literal(path) : subtitle.copy().append(Component.literal(" (" + path + ")").withStyle(ChatFormatting.GRAY));
		long heard = SoundMute.lastHeard(id);

		if (heard > 0) {
			long seconds = Math.max(0, (System.currentTimeMillis() - heard) / 1000);
			name = Component.empty().append(Component.translatable("options.juiceclient.sound.heard", seconds).withStyle(ChatFormatting.YELLOW)).append(" ").append(name);
		}

		return name;
	}

	@Override
	protected List<Choice<Identifier>> choices() {
		return onOrOff(MUTED, PLAYING, JuiceClient.CONFIG::setSoundMuted);
	}

	@Override
	protected AbstractWidget createRow(Component name, Identifier id) {
		JuiceClientConfig config = JuiceClient.CONFIG;
		return CycleButton.booleanBuilder(MUTED, PLAYING, config.isSoundMuted(id))
				.create(name, (button, value) -> config.setSoundMuted(id, value));
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("options.juiceclient.putAllItems.clear"), button -> {
			JuiceClient.CONFIG.clearMutedSounds();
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
