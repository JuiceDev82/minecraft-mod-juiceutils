package com.juiceclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Options;

import com.juiceclient.KeyBackup;

@Mixin(Options.class)
public class OptionsMixin {
	// Each time the game saves its options, the mod's keys are copied too, for putting back should they be dropped.
	@Inject(method = "save", at = @At("TAIL"))
	private void juiceclient$backUpKeys(CallbackInfo ci) {
		KeyBackup.save((Options) (Object) this);
	}
}
