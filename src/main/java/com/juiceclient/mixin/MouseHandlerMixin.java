package com.juiceclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;

import com.juiceclient.AutoClicker;
import com.juiceclient.JuiceClient;
import com.juiceclient.Zoom;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	// Only real clicks come through here, not the ones Auto Clicker makes.
	@Inject(method = "onButton", at = @At("HEAD"))
	private void juiceclient$stopAutoClicker(long handle, MouseButtonInfo button, int action, CallbackInfo ci) {
		if (action == InputConstants.PRESS && handle == this.minecraft.getWindow().handle() && this.minecraft.gui.screen() == null) {
			AutoClicker.onMousePressed(this.minecraft, button.button());
		}
	}

	// While zooming, the wheel zooms in and out rather than changing the hotbar slot.
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void juiceclient$zoomScroll(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (Zoom.isZooming() && JuiceClient.CONFIG.zoomScroll && handle == this.minecraft.getWindow().handle() && this.minecraft.gui.screen() == null) {
			Zoom.scroll(yoffset);
			ci.cancel();
		}
	}

	// Zoomed in, the mouse turns slower to match, so aiming stays as steady as without.
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void juiceclient$zoomSensitivity(LocalPlayer player, double x, double y, Operation<Void> original) {
		double scale = Zoom.sensitivity();
		original.call(player, x * scale, y * scale);
	}
}
