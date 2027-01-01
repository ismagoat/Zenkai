package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Colour of the summoned: black shadows, pale spirits, golden holograms. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void zenkai$tint(LivingEntity entity, LivingEntityRenderState state, float pt, CallbackInfo ci) {
		state.setData(ZenkaiClient.TINT, ZenkaiClient.tint(entity.getId()));
		state.setData(ZenkaiClient.GESTURE, Anims.of(entity.getId(), pt));
		state.setData(ZenkaiClient.HOLD, ZenkaiClient.pose(entity.getId()));
	}

	@Inject(method = "getModelTint", at = @At("RETURN"), cancellable = true)
	private void zenkai$tinted(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
		Integer tint = state.getData(ZenkaiClient.TINT);
		if (tint != null) cir.setReturnValue(tint);
	}
}
