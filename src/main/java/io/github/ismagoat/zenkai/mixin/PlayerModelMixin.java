package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arm poses of the casters. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
	private PlayerModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void zenkai$pose(AvatarRenderState state, CallbackInfo ci) {
		FxKind pose = ZenkaiClient.pose(state.id);
		if (pose == null) return;
		float px = head.xRot, py = head.yRot;
		switch (pose) {
			case KAME_BEAM, PURPLE_CHARGE -> { arm(rightArm, px - 1.57F, py - 0.35F, 0); arm(leftArm, px - 1.57F, py + 0.35F, 0); }
			case KAME_CHARGE -> { arm(rightArm, 0.35F, -0.2F, 0.35F); arm(leftArm, -0.75F, 0.95F, 0.2F); body.yRot = 0.35F; }
			case GENKI_CHARGE -> { arm(rightArm, -3.0F, 0, 0.25F); arm(leftArm, -3.0F, 0, -0.25F); }
			case HAND_CHARGE, RASENGAN, CHIDORI, RED_CHARGE -> arm(rightArm, px - 1.57F, py, 0);
			case KATON_CHARGE, DOMAIN_VOID, DOMAIN_SHRINE -> { arm(rightArm, -1.5F, -0.6F, 0); arm(leftArm, -1.5F, 0.6F, 0); }
			case CHARGE -> { arm(rightArm, -0.35F, 0, 0.55F); arm(leftArm, -0.35F, 0, -0.55F); }
			default -> { }
		}
	}

	private static void arm(ModelPart arm, float x, float y, float z) {
		arm.xRot = x;
		arm.yRot = y;
		arm.zRot = z;
	}
}
