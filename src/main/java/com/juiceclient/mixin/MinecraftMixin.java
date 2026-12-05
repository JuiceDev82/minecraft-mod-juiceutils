package com.juiceclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import com.juiceclient.JuiceClientRenderer;
import com.juiceclient.QuickUse;
import com.juiceclient.SmartTool;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	// Highlighted mobs get the same outline as the glowing effect, which follows the mob's shape and shows through walls.
	@ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
	private boolean juiceclient$outlineMobs(boolean glowing, Entity entity) {
		return glowing || JuiceClientRenderer.isOutlined(entity);
	}

	// Quick Use on the Pick Block key comes first outside creative: picking would make the server reset the slot in hand.
	@Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
	private void juiceclient$quickUseOverPick(CallbackInfo ci) {
		if (QuickUse.takesPickKey((Minecraft) (Object) this)) {
			ci.cancel();
		}
	}

	// Before the right-click is handled: a boat for water is in hand by the time the game uses what's held.
	@Inject(method = "startUseItem", at = @At("HEAD"))
	private void juiceclient$boatOnWater(CallbackInfo ci) {
		Minecraft client = (Minecraft) (Object) this;

		if (client.player != null && client.gameMode != null && !client.gameMode.isDestroying()) {
			SmartTool.useOnWater(client, client.player);
		}
	}
}
