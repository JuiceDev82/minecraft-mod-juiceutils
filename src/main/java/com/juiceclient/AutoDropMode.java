package com.juiceclient;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** What Auto Drop does with an item: leaves it alone, throws out what's over one or two full stacks, or throws out all of it. */
public enum AutoDropMode {
	KEEP("keep", ChatFormatting.GRAY, 0),
	KEEP_1_STACK("keep1Stack", ChatFormatting.YELLOW, 1),
	KEEP_2_STACKS("keep2Stacks", ChatFormatting.GOLD, 2),
	DROP("drop", ChatFormatting.RED, 0);

	private final Component label;
	private final Component shortLabel;
	private final int stacks;

	AutoDropMode(String key, ChatFormatting color, int stacks) {
		this.label = Component.translatable("options.juiceclient.autoDropItems." + key).withStyle(color);
		this.shortLabel = stacks == 0 ? this.label : Component.translatable("options.juiceclient.autoDropItems." + key + ".short").withStyle(color);
		this.stacks = stacks;
	}

	public Component label() {
		return this.label;
	}

	/** For where there's little room. */
	public Component shortLabel() {
		return this.shortLabel;
	}

	/** How many full stacks stay before the rest is thrown out, or 0 when it isn't about stacks. */
	public int stacks() {
		return this.stacks;
	}
}
