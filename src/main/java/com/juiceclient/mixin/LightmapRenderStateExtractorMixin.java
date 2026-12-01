package com.juiceclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;

import com.juiceclient.FullBright;

/**
 * Full Bright: a white ambient light lifts every light level to full, as the lightmap takes the brighter of that and
 * the sky and block light. The Darkness effect's pulsing and a boss fight's darkening are left out.
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin {
	@Inject(method = "extract", at = @At("RETURN"))
	private void juiceclient$fullBright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
		if (FullBright.isActive()) {
			state.ambientColor = LightmapRenderStateExtractor.WHITE;
			state.darknessEffectScale = 0F;
			state.bossOverlayWorldDarkening = 0F;
		}
	}
}
