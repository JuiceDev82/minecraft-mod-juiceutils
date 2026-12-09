package com.juiceclient.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.juiceclient.MapPreview;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

@Mixin(ItemStack.class)
public class ItemStackMixin {
	// A filled map has no tooltip picture of its own, so the map preview supplies one.
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
	private void juiceclient$mapPreview(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
		if (cir.getReturnValue().isEmpty()) {
			Optional<TooltipComponent> preview = MapPreview.tooltipImage((ItemStack) (Object) this);
			if (preview.isPresent()) {
				cir.setReturnValue(preview);
			}
		}
	}
}
