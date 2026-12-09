package com.juiceclient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Puts a short description under each enchantment in the tooltip of enchanted books and enchanted gear. The text is
 * the {@code enchantment.<namespace>.<name>.desc} line of the language files, the key the Enchantment Descriptions mod
 * uses too, so a resource pack or another mod can describe enchantments this mod doesn't know.
 */
public final class EnchantDescriptions {
	/** How wide a description line may get before it wraps, in pixels. */
	private static final int WRAP_WIDTH = 200;
	private static final Style STYLE = Style.EMPTY.withColor(ChatFormatting.DARK_GRAY);

	private EnchantDescriptions() {
	}

	public static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> addTo(stack, lines));
	}

	public static void addTo(ItemStack stack, List<Component> lines) {
		if (!JuiceClient.CONFIG.enabled || !JuiceClient.CONFIG.enchantDescriptions) {
			return;
		}
		addAll(stack.get(DataComponents.STORED_ENCHANTMENTS), lines);
		addAll(stack.get(DataComponents.ENCHANTMENTS), lines);
	}

	private static void addAll(ItemEnchantments enchantments, List<Component> lines) {
		if (enchantments == null || enchantments.isEmpty()) {
			return;
		}
		for (var entry : enchantments.entrySet()) {
			Holder<Enchantment> enchantment = entry.getKey();
			// Only under the enchantment's own line, so nothing shows when the tooltip hides the enchantments.
			int index = lines.indexOf(Enchantment.getFullname(enchantment, entry.getIntValue()));
			String key = descriptionKey(enchantment);
			if (index < 0 || key == null || !Language.getInstance().has(key)) {
				continue;
			}
			lines.addAll(index + 1, wrap(Component.translatable(key)));
		}
	}

	/** The language key of the enchantment's description, or null for an enchantment without an id. */
	public static String descriptionKey(Holder<Enchantment> enchantment) {
		Optional<ResourceKey<Enchantment>> key = enchantment.unwrapKey();
		return key.map(k -> "enchantment." + k.identifier().getNamespace() + "." + k.identifier().getPath().replace('/', '.') + ".desc").orElse(null);
	}

	private static List<Component> wrap(Component text) {
		List<Component> wrapped = new ArrayList<>();
		Minecraft client = Minecraft.getInstance();
		if (client.font == null) {
			wrapped.add(Component.literal(" ").append(text).withStyle(STYLE));
			return wrapped;
		}
		for (FormattedText line : client.font.getSplitter().splitLines(text, WRAP_WIDTH, STYLE)) {
			wrapped.add(Component.literal(" " + line.getString()).withStyle(STYLE));
		}
		return wrapped;
	}
}
