package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Six Eyes: enemies outlined through walls, for the caster alone. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
	private void zenkai$sixEyes(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValue() && ZenkaiClient.sees(entity)) cir.setReturnValue(true);
	}
}
