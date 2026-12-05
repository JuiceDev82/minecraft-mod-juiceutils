package com.juiceclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;

import com.juiceclient.SoundMute;

@Mixin(SoundEngine.class)
public class SoundEngineMixin {
	// Every sound comes through here, delayed ones too, once it's due.
	@Inject(method = "play", at = @At("HEAD"), cancellable = true)
	private void juiceclient$mute(SoundInstance instance, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (SoundMute.onPlay(instance)) {
			cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
		}
	}
}
