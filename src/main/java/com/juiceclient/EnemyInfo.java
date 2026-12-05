package com.juiceclient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Shows above other players, and the mobs on the Mobs list, their health and what they hold and wear, with each
 * item's durability bar.
 */
public final class EnemyInfo {
	/** How many at most, the nearest, so that a crowd doesn't bury the screen. */
	public static final int MAX_SHOWN = 16;
	/** Above a player's name tag; mobs mostly have none. */
	private static final double PLAYER_LABEL_GAP = 0.9;
	private static final double MOB_LABEL_GAP = 0.3;
	/** In hand first, then helmet to boots. */
	public static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
			EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** One entity's info: where its label goes, its name and health line, and what it holds and wears. */
	public record Info(LivingEntity entity, Vec3 anchor, String name, float health, float maxHealth, float absorption, List<ItemStack> items, double distance) {
	}

	private EnemyInfo() {
	}

	/** The nearest players and listed mobs within range of the camera, where they are this frame. */
	public static List<Info> collect(ClientLevel level, JuiceClientConfig config, Vec3 camera, float partialTick) {
		List<Info> found = new ArrayList<>();
		Entity self = Minecraft.getInstance().getCameraEntity();
		Entity player = Minecraft.getInstance().player;

		for (Entity entity : level.entitiesForRendering()) {
			if (entity == self || entity == player || !(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvisible() || !shows(living, config)) {
				continue;
			}

			Vec3 pos = living.getPosition(partialTick);
			double distance = pos.distanceTo(camera);

			if (distance > config.enemyInfoRange) {
				continue;
			}

			List<ItemStack> items = new ArrayList<>();

			for (EquipmentSlot slot : SLOTS) {
				ItemStack stack = living.getItemBySlot(slot);

				if (!stack.isEmpty()) {
					items.add(stack);
				}
			}

			found.add(new Info(living, pos.add(0, living.getBbHeight() + (living instanceof Player || living.hasCustomName() ? PLAYER_LABEL_GAP : MOB_LABEL_GAP), 0), living.getName().getString(), living.getHealth(),
					living.getMaxHealth(), living.getAbsorptionAmount(), items, distance));
		}

		found.sort(Comparator.comparingDouble(Info::distance));
		return found.size() > MAX_SHOWN ? List.copyOf(found.subList(0, MAX_SHOWN)) : found;
	}

	public static boolean shows(LivingEntity entity, JuiceClientConfig config) {
		return entity instanceof Player ? config.enemyInfoPlayers && !entity.isSpectator() : config.enemyInfoMobs && config.isMobHighlighted(entity.getType());
	}

	/** Health in hearts, such as "7.5❤", with any absorption after it, such as "+2❤". */
	public static String hearts(float health) {
		float hearts = Math.round(health) / 2F;
		return (hearts == (int) hearts ? String.valueOf((int) hearts) : String.format(Locale.ROOT, "%.1f", hearts)) + "❤";
	}

	/** Green when mostly healthy, yellow from two thirds down, red from a third down. */
	public static int healthColor(float health, float maxHealth) {
		float fraction = maxHealth <= 0 ? 0 : health / maxHealth;
		return fraction > 2F / 3F ? 0xFF55FF55 : fraction > 1F / 3F ? 0xFFFFFF55 : 0xFFFF5555;
	}
}
