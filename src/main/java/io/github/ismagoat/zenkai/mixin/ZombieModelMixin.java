package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.ZenkaiClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.zombie.AbstractZombieModel;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gestures of the zombies that learnt to fight. */
@Mixin(value = AbstractZombieModel.class, priority = 1500)
public abstract class ZombieModelMixin<S extends ZombieRenderState> extends HumanoidModel<S> {
	private ZombieModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/ZombieRenderState;)V", at = @At("TAIL"))
	private void zenkai$pose(ZombieRenderState state, CallbackInfo ci) {
		Anims.Pose gesture = state.getData(ZenkaiClient.GESTURE);
		if (gesture != null) Anims.apply(this, gesture);
		else if (state.getData(ZenkaiClient.HOLD) == FxKind.GUARD) Anims.guard(this);
	}
}
