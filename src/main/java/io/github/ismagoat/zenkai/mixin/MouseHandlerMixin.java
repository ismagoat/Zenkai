package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a cut is being drawn, the mouse moves the pen instead of the view. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Shadow private double accumulatedDX;
	@Shadow private double accumulatedDY;

	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void zenkai$draw(double time, CallbackInfo ci) {
		if (ZenkaiClient.draw(accumulatedDX, accumulatedDY)) ci.cancel();
	}
}
