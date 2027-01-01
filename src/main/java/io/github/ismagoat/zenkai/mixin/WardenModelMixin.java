package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.model.monster.warden.WardenModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Its blows, when it fights with energy. */
@Mixin(WardenModel.class)
public abstract class WardenModelMixin {
	@Shadow @Final protected ModelPart rightArm;
	@Shadow @Final protected ModelPart leftArm;

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/WardenRenderState;)V", at = @At("TAIL"))
	private void zenkai$pose(WardenRenderState state, CallbackInfo ci) {
		Anims.Pose gesture = state.getData(ZenkaiClient.GESTURE);
		boolean guard = state.getData(ZenkaiClient.HOLD) == FxKind.GUARD;
		if (gesture == null && !guard) return;
		Anims.arms(rightArm, leftArm, gesture);
	}
}
