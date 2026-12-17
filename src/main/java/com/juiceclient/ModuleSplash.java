package com.juiceclient;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * Briefly shows what's switched on, as one list down the right side of the screen, section by section, when joining a
 * world with the mod on, and when the mod is turned on. Changing a module or Free Look doesn't show it. Fades like the
 * game's own overlay messages. Turning the mod on in the settings shows it once they close.
 */
public final class ModuleSplash {
	private static final long SHOW_MILLIS = 5000L;
	private static final long FADE_MILLIS = 1000L;
	/** From the screen's right edge, and its top and bottom. */
	private static final int SIDE_MARGIN = 6;
	private static final int LINE_HEIGHT = 11;
	/** The sections are drawn smaller than the title, and smaller still when they wouldn't fit the screen's height. */
	private static final float SCALE = 0.65F;
	/** Unscaled, between one section and the next. */
	private static final int GROUP_GAP = 5;
	private static final int TITLE_GAP = 3;
	private static final int PADDING = 5;
	private static final int BACKGROUND_ALPHA = 0x90;
	private static final Component TITLE = Component.translatable("options.juiceclient.splash.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
	private static final Component NONE = Component.translatable("options.juiceclient.splash.none").withStyle(ChatFormatting.GRAY);

	/** Null outside a world, so that joining one counts as turning the mod on. */
	private Boolean lastEnabled;
	private List<Group> shown = List.of();
	private boolean showing;
	private long shownAt;

	public void tick(Minecraft client) {
		// Starts over outside a world, so that joining one shows what's on.
		if (client.level == null) {
			this.lastEnabled = null;
			this.shown = List.of();
			this.showing = false;
			return;
		}

		if (client.gui.screen() != null) {
			return;
		}

		JuiceClientConfig config = JuiceClient.CONFIG;

		// Waits for the loading screen to close on joining, as for any other screen.
		if (config.enabled && !Boolean.TRUE.equals(this.lastEnabled)) {
			this.shown = groups(config, FreeLook.isActive());
			this.showing = true;
			this.shownAt = Util.getMillis();
		} else if (!config.enabled) {
			this.shown = List.of();
			this.showing = false;
		}

		this.lastEnabled = config.enabled;
	}

	public boolean isShowing() {
		return this.showing && Util.getMillis() - this.shownAt < SHOW_MILLIS;
	}

	/** A column of the splash: a section's title over what's on in it. */
	public record Group(Component title, List<Component> entries) {
	}

	/** What's on, by section, leaving out sections with nothing on. Empty when nothing at all is on. */
	public static List<Group> groups(JuiceClientConfig config, boolean freeLook) {
		List<Group> groups = new ArrayList<>();

		List<Component> bases = new ArrayList<>();
		boolean esp = config.espEnabled;
		addIf(bases, esp && config.showChunkHighlights, Component.translatable("options.juiceclient.showChunkHighlights"));
		addIf(bases, esp && config.showBlockHighlights, Component.translatable("options.juiceclient.showBlockHighlights"));
		addIf(bases, esp && config.showTracers, Component.translatable("options.juiceclient.showTracers"));
		addIf(bases, esp && config.showLabels, Component.translatable("options.juiceclient.showLabels"));
		addGroup(groups, "bases", bases, ChatFormatting.GREEN);

		if (!bases.isEmpty()) {
			List<Component> rules = new ArrayList<>();

			for (BaseRule rule : config.rules) {
				// A rule with nothing chosen yet, like Custom at first, isn't looking for anything.
				if (rule.enabled && (rule.lightSources || !rule.blocks().isEmpty() || rule.hasEntities())) {
					rules.add(Component.literal(rule.name).withColor(rule.colorArgb() & 0xFFFFFF));
				}
			}

			if (rules.isEmpty()) {
				rules.add(Component.translatable("options.juiceclient.splash.noRules").withStyle(ChatFormatting.GRAY));
			}

			addGroup(groups, "rules", rules, null);
		}

		List<Component> mobs = new ArrayList<>();
		addIf(mobs, config.showHostileMobs, Component.translatable("options.juiceclient.showHostileMobs"));
		addIf(mobs, config.mobWarning, Component.translatable("options.juiceclient.mobWarning"));
		addIf(mobs, config.mobTracers && config.hasMobTracers(), Component.translatable("options.juiceclient.mobTracers"));
		addIf(mobs, config.showPlayers, Component.translatable(config.showPlayerTracers ? "options.juiceclient.splash.playersAndTracers" : "options.juiceclient.showPlayers"));
		addIf(mobs, config.playerAlerts, Component.translatable("options.juiceclient.playerAlerts"));
		addIf(mobs, config.autoLogout, Component.translatable("options.juiceclient.autoLogout"));
		addIf(mobs, config.logoutSpots, Component.translatable("options.juiceclient.logoutSpots"));
		addIf(mobs, config.trapEsp, Component.translatable("options.juiceclient.trapEsp"));
		addIf(mobs, config.enemyInfo && (config.enemyInfoPlayers || config.enemyInfoMobs), Component.translatable("options.juiceclient.enemyInfo"));
		addGroup(groups, "mobs", mobs, ChatFormatting.GREEN);

		List<Component> items = new ArrayList<>();
		addIf(items, config.showItems, Component.translatable("options.juiceclient.showItems").append(" (").append(config.itemMode.label()).append(")"));
		addIf(items, config.nameTags && (!config.nameTagEntities().isEmpty() || !config.nameTagBlocks().isEmpty()),
				Component.translatable("options.juiceclient.section.nameTags"));
		addGroup(groups, "items", items, ChatFormatting.GREEN);

		List<Component> view = new ArrayList<>();
		addIf(view, config.xrayEnabled, Component.translatable("options.juiceclient.section.xray"));
		addIf(view, freeLook, Component.translatable("options.juiceclient.section.freeLook"));
		addIf(view, config.stackBossBars, Component.translatable("options.juiceclient.stackBossBars"));
		addIf(view, config.armorStatus, Component.translatable("options.juiceclient.armorStatus"));
		addIf(view, config.fullBright, Component.translatable("options.juiceclient.fullBright"));
		addIf(view, config.chatFilter && !ChatFilter.words(config.chatFilterWords).isEmpty(), Component.translatable("options.juiceclient.chatFilter"));
		addIf(view, config.chatStack, Component.translatable("options.juiceclient.chatStack"));
		addIf(view, config.soundMute && config.mutedSoundCount() > 0, Component.translatable("options.juiceclient.splash.soundMute", config.mutedSoundCount()));
		addGroup(groups, "view", view, ChatFormatting.GREEN);

		List<Component> tools = new ArrayList<>();
		addIf(tools, config.smartTool, Component.translatable("options.juiceclient.smartTool"));
		addIf(tools, config.lavaGuard, Component.translatable("options.juiceclient.lavaGuard"));
		addIf(tools, config.fallGuard, Component.translatable("options.juiceclient.fallGuard"));
		addIf(tools, config.hotbarFill && config.hasHotbarSlots(), Component.translatable("options.juiceclient.hotbarFill"));
		addIf(tools, config.autoEat, Component.translatable("options.juiceclient.autoEat"));
		addIf(tools, config.autoTotem, Component.translatable("options.juiceclient.autoTotem"));
		addIf(tools, config.autoArmor, Component.translatable("options.juiceclient.autoArmor"));
		addIf(tools, config.autoGap, Component.translatable("options.juiceclient.autoGap"));
		addIf(tools, config.autoDrop && config.hasAutoDropItems(), Component.translatable("options.juiceclient.autoDrop"));
		addIf(tools, config.antiDrop && config.hasAntiDropItems(), Component.translatable("options.juiceclient.antiDrop"));
		addIf(tools, config.autoWeapon, Component.translatable("options.juiceclient.autoWeapon"));
		addIf(tools, config.sortButtons, Component.translatable("options.juiceclient.sort.button"));
		addIf(tools, config.trajectories, Component.translatable("options.juiceclient.trajectories"));
		addIf(tools, config.autoClutch, Component.translatable("options.juiceclient.autoClutch"));
		addIf(tools, config.elytraSwap, Component.translatable("options.juiceclient.elytraSwap"));
		addIf(tools, config.autoSwim, Component.translatable("options.juiceclient.autoSwim"));
		addGroup(groups, "tools", tools, ChatFormatting.GREEN);

		return groups;
	}

	private static void addIf(List<Component> entries, boolean on, Component entry) {
		if (on) {
			entries.add(entry);
		}
	}

	private static void addGroup(List<Group> groups, String id, List<Component> entries, ChatFormatting style) {
		if (entries.isEmpty()) {
			return;
		}

		List<Component> styled = entries.stream().map(entry -> style == null ? entry : (Component) entry.copy().withStyle(style)).toList();
		groups.add(new Group(Component.translatable("options.juiceclient.splash.group." + id).withStyle(ChatFormatting.YELLOW, ChatFormatting.UNDERLINE), styled));
	}

	public void render(GuiGraphicsExtractor graphics) {
		if (!this.isShowing()) {
			return;
		}

		long remaining = SHOW_MILLIS - (Util.getMillis() - this.shownAt);
		float opacity = Math.min(1F, remaining / (float) FADE_MILLIS);
		// Text below a small alpha isn't drawn at all, so it fades to that rather than to nothing.
		int color = Math.max(5, Math.round(255 * opacity)) << 24 | 0xFFFFFF;
		Font font = Minecraft.getInstance().font;

		// One list: each section's title over what's on in it. Sizes here are unscaled.
		int listWidth = 0;
		int listHeight = 0;

		for (Group group : this.shown) {
			listWidth = Math.max(listWidth, columnWidth(font, group));
			listHeight += (group.entries().size() + 1) * LINE_HEIGHT + GROUP_GAP;
		}

		listHeight = Math.max(0, listHeight - GROUP_GAP);
		int titleHeight = LINE_HEIGHT + TITLE_GAP;
		float available = graphics.guiHeight() - SIDE_MARGIN * 2 - PADDING * 2 - titleHeight;
		float scale = listHeight * SCALE > available ? Math.max(0.3F, available / listHeight) : SCALE;

		int blockWidth = font.width(TITLE);
		int blockHeight = titleHeight;

		if (this.shown.isEmpty()) {
			blockWidth = Math.max(blockWidth, font.width(NONE));
			blockHeight += LINE_HEIGHT;
		} else {
			blockWidth = Math.max(blockWidth, Mth.ceil(listWidth * scale));
			blockHeight += Mth.ceil(listHeight * scale);
		}

		// On the right, halfway down, clear of the hotbar and chat on the left.
		int right = graphics.guiWidth() - SIDE_MARGIN - PADDING;
		int left = right - blockWidth;
		int top = Math.max(SIDE_MARGIN + PADDING, (graphics.guiHeight() - blockHeight) / 2);
		int backgroundAlpha = Math.round(BACKGROUND_ALPHA * opacity);
		graphics.fill(left - PADDING, top - PADDING, right + PADDING, top + blockHeight + PADDING, backgroundAlpha << 24);

		graphics.text(font, TITLE, left, top, color);
		int y = top + titleHeight;

		if (this.shown.isEmpty()) {
			graphics.text(font, NONE, left, y, color);
			return;
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(left, y);
		graphics.pose().scale(scale);
		int lineY = 0;

		for (Group group : this.shown) {
			graphics.text(font, group.title(), 0, lineY, color);
			lineY += LINE_HEIGHT;

			for (Component entry : group.entries()) {
				graphics.text(font, entry, 0, lineY, color);
				lineY += LINE_HEIGHT;
			}

			lineY += GROUP_GAP;
		}

		graphics.pose().popMatrix();
	}

	private static int columnWidth(Font font, Group group) {
		int width = font.width(group.title());

		for (Component entry : group.entries()) {
			width = Math.max(width, font.width(entry));
		}

		return width;
	}
}
