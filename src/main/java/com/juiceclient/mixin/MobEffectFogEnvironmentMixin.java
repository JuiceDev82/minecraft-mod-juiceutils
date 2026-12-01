package com.juiceclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.fog.environment.MobEffectFogEnvironment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;

import com.juiceclient.FullBright;

/** Full Bright: no closing-in fog from Blindness or Darkness. */
@Mixin(MobEffectFogEnvironment.class)
public abstract class MobEffectFogEnvironmentMixin {
	@Inject(method = "isApplicable", at = @At("HEAD"), cancellable = true)
	private void juiceclient$fullBright(FogType fogType, Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (FullBright.isActive()) {
			cir.setReturnValue(false);
		}
	}
}
