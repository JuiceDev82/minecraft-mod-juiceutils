package com.juiceclient.mixin;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;

import com.juiceclient.ChatFilter;
import com.juiceclient.JuiceClient;
import com.juiceclient.JuiceClientConfig;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;
	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;
	@Unique
	private boolean juiceclient$adding;
	/** The last message added, while it's still the newest, with its text before any changes and how many times it came. */
	@Unique
	private @Nullable GuiMessage juiceclient$last;
	@Unique
	private String juiceclient$lastText = "";
	@Unique
	private int juiceclient$count;

	@Shadow
	protected abstract void addMessage(Component contents, @Nullable MessageSignature signature, GuiMessageSource source, @Nullable GuiMessageTag tag);

	@Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
	private void juiceclient$filter(Component contents, @Nullable MessageSignature signature, GuiMessageSource source, @Nullable GuiMessageTag tag, CallbackInfo ci) {
		JuiceClientConfig config = JuiceClient.CONFIG;

		if (this.juiceclient$adding || !config.enabled || !(config.chatFilter || config.chatStack || config.chatTimestamps)) {
			return;
		}

		String text = contents.getString();

		if (ChatFilter.hides(text, config)) {
			ChatFilter.countHidden();
			ci.cancel();
			return;
		}

		boolean repeat = config.chatStack && this.juiceclient$last != null && text.equals(this.juiceclient$lastText)
				&& !this.allMessages.isEmpty() && this.allMessages.getFirst() == this.juiceclient$last;

		if (repeat) {
			// The earlier copy goes, and this one comes in its place with the count.
			GuiMessage earlier = this.allMessages.removeFirst();
			this.trimmedMessages.removeIf(line -> line.parent() == earlier);
			this.juiceclient$count++;
		} else {
			this.juiceclient$count = 1;
		}

		Component shown = ChatFilter.shown(contents, this.juiceclient$count, config);
		this.juiceclient$adding = true;

		try {
			this.addMessage(shown, signature, source, tag);
		} finally {
			this.juiceclient$adding = false;
		}

		ci.cancel();
		boolean added = !this.allMessages.isEmpty() && this.allMessages.getFirst().content() == shown;
		this.juiceclient$last = added ? this.allMessages.getFirst() : null;
		this.juiceclient$lastText = text;
		ChatFilter.setLastShown(shown);
	}
}
