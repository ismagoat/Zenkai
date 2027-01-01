package io.github.ismagoat.zenkai.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.ismagoat.zenkai.client.Anims;
import io.github.ismagoat.zenkai.client.SceneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Close combat as the player sees it: both arms, and the leg that strikes. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void zenkai$gesture(AbstractClientPlayer player, float pt, float xRot, InteractionHand hand, float attack, ItemStack item, float height, PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (SceneScreen.on()) { ci.cancel(); return; }
		if (!item.isEmpty() || player.isScoping() || player.isInvisible() || !Anims.own(player.getId(), pt)) return;
		ci.cancel();
		boolean main = hand == InteractionHand.MAIN_HAND, right = (main ? player.getMainArm() : player.getMainArm().getOpposite()) == HumanoidArm.RIGHT;
		PlayerModel model = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player).getModel();
		(right ? model.rightSleeve : model.leftSleeve).visible = player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
		zenkai$draw(player, right ? model.rightArm : model.leftArm, Anims.arm(player.getId(), pt, right), 10, right ? -1 : 1, pose, out, light);
		Anims.Limb leg = main ? Anims.leg(player.getId(), pt) : null;
		if (leg == null) return;
		model.rightPants.visible = player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
		zenkai$draw(player, model.rightLeg, leg, 12, 0, pose, out, light);
	}

	/** The limb hangs down its own y axis: it is turned to point where asked, its end where asked. */
	private static void zenkai$draw(AbstractClientPlayer player, ModelPart part, Anims.Limb limb, float length, float middle, PoseStack pose, SubmitNodeCollector out, int light) {
		part.resetPose();
		part.visible = true;
		Vec3 dir = limb.dir().normalize(), end = limb.end();
		pose.pushPose();
		pose.translate(end.x, end.y, end.z);
		pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) dir.x, (float) dir.y, (float) dir.z)));
		pose.mulPose(Axis.YP.rotationDegrees(180));
		pose.scale(1, 1.25F, 1);
		pose.translate(-(part.x + middle) / 16, -(part.y + length) / 16, -part.z / 16);
		out.submitModelPart(part, pose, RenderTypes.entityTranslucent(player.getSkin().body().texturePath()), light, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}
}
