package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.SceneScreen;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In first person the eyes go with a roll and with a sweep; and a scene has a camera of its own. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow private Entity entity;
	@Shadow private Vec3 position;
	@Shadow @Final private Quaternionf rotation;
	@Shadow @Final private Vector3f forwards;
	@Shadow @Final private Vector3f up;
	@Shadow @Final private Vector3f left;
	@Shadow private int matrixPropertiesDirty;
	@Shadow private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void zenkai$roll(float pt, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		double[] view = SceneScreen.camera(pt);
		if (view != null) {
			setRotation((float) view[3], (float) view[4]);
			setPosition(new Vec3(view[0], view[1], view[2]));
			detached = true;
			return;
		}
		if (entity == null || entity != mc.player || !mc.options.getCameraType().isFirstPerson()) return;
		float[] e = Anims.eyes(entity.getId(), pt, mc.options.screenEffectScale().get().floatValue());
		if (e == null) return;
		setPosition(position.add(0, -Math.min(e[0], entity.getEyeHeight() - 0.35F), 0));
		if (e[1] == 0 && e[2] == 0) return;
		rotation.rotateX(e[1]).rotateZ(e[2]);
		new Vector3f(0, 0, -1).rotate(rotation, forwards);
		new Vector3f(0, 1, 0).rotate(rotation, up);
		new Vector3f(-1, 0, 0).rotate(rotation, left);
		matrixPropertiesDirty |= 3;
	}
}
