package com.juiceclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.LoggedPrintStream;

@Mixin(LoggedPrintStream.class)
public class LoggedPrintStreamMixin {
	// Iris prints a bare "WHY" many times a second alongside Distant Horizons, which floods the log; that line is dropped.
	@Inject(method = "println(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
	private void juiceclient$dropWhy(String line, CallbackInfo ci) {
		if ("WHY".equals(line)) {
			ci.cancel();
		}
	}
}
