package com.juiceclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

import com.juiceclient.FullBright;

/**
 * Full Bright brightens the fog and sky color the way Night Vision does, at full strength, so that the horizon and far
 * terrain don't fade into black at night. Darkness is left out, as Full Bright takes that away.
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@WrapOperation(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"))
	private boolean juiceclient$fullBrightEffects(LivingEntity entity, Holder<MobEffect> effect, Operation<Boolean> original) {
		if (FullBright.isActive()) {
			if (effect == MobEffects.NIGHT_VISION) {
				return true;
			}

			if (effect == MobEffects.DARKNESS) {
				return false;
			}
		}

		return original.call(entity, effect);
	}

	// Without a real effect there's no time left to fade by, so it's at full strength.
	@WrapOperation(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;nightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"))
	private float juiceclient$fullBrightScale(LivingEntity entity, float partialTick, Operation<Float> original) {
		return FullBright.isActive() ? 1F : original.call(entity, partialTick);
	}
}
