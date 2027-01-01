package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.model.monster.illager.IllagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Its blows, when it fights with energy. */
@Mixin(IllagerModel.class)
public abstract class IllagerModelMixin {
	@Shadow @Final private ModelPart rightArm;
	@Shadow @Final private ModelPart leftArm;
	@Shadow @Final private ModelPart arms;

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/IllagerRenderState;)V", at = @At("TAIL"))
	private void zenkai$pose(IllagerRenderState state, CallbackInfo ci) {
		Anims.Pose gesture = state.getData(ZenkaiClient.GESTURE);
		boolean guard = state.getData(ZenkaiClient.HOLD) == FxKind.GUARD;
		if (gesture == null && !guard) return;
		// its hands leave its sleeves
		arms.visible = false;
		rightArm.visible = leftArm.visible = true;
		Anims.arms(rightArm, leftArm, gesture);
	}
}
