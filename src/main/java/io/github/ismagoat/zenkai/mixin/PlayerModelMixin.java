package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arm poses of the casters, and gestures of close combat. Last of all: other mods move the arms too. */
@Mixin(value = PlayerModel.class, priority = 1500)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
	private PlayerModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void zenkai$pose(AvatarRenderState state, CallbackInfo ci) {
		Anims.Pose gesture = state.getData(ZenkaiClient.GESTURE);
		if (gesture != null) {
			Anims.apply(this, gesture);
			return;
		}
		FxKind pose = ZenkaiClient.pose(state.id);
		if (pose == null) return;
		float px = head.xRot, py = head.yRot;
		switch (pose) {
			case KAME_BEAM, BLACK_BEAM, PURPLE_CHARGE, MAGIC_CHARGE -> { arm(rightArm, px - 1.57F, py - 0.35F, 0); arm(leftArm, px - 1.57F, py + 0.35F, 0); }
			case KAME_CHARGE -> { arm(rightArm, 0.35F, -0.2F, 0.35F); arm(leftArm, -0.75F, 0.95F, 0.2F); body.yRot = 0.35F; }
			case SHURIKEN_CHARGE -> arm(rightArm, -3.0F, 0, 0.1F);
			case KIRIN_CHARGE -> { arm(rightArm, -2.9F, 0, 0.15F); arm(leftArm, 0.2F, 0, -0.35F); }
			case GENKI_CHARGE, SUN_CHARGE -> { arm(rightArm, -3.0F, 0, 0.25F); arm(leftArm, -3.0F, 0, -0.25F); }
			case HAND_CHARGE, FLAME, GRAB, BLUE_ORB, RASENGAN, CHIDORI, RED_CHARGE -> arm(rightArm, px - 1.57F, py, 0);
			case KATON_CHARGE, SEAL, DOMAIN_VOID -> { arm(rightArm, -1.5F, -0.6F, 0); arm(leftArm, -1.5F, 0.6F, 0); }
			case CHARGE -> { arm(rightArm, -0.35F, 0, 0.55F); arm(leftArm, -0.35F, 0, -0.55F); }
			case GUARD -> Anims.guard(this);
			default -> { }
		}
	}

	private static void arm(ModelPart arm, float x, float y, float z) {
		arm.xRot = x;
		arm.yRot = y;
		arm.zRot = z;
	}
}
