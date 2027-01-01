package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Boss;
import io.github.ismagoat.zenkai.ZenkaiMod;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * A keeper has the body and the gestures of a player, and a face of its own. The game draws such a state with
 * its renderer for players: only the skin has to be right.
 */
final class BossRenderer extends HumanoidMobRenderer<Boss, AvatarRenderState, PlayerModel> {
	private static final Map<Art, PlayerSkin> SKINS = new EnumMap<>(Art.class);

	static {
		for (Art a : Art.ALL) if (a.guarded()) SKINS.put(a, PlayerSkin.insecure(new ClientAsset.ResourceTexture(ZenkaiMod.id("entity/boss/" + a.id)), null, null, PlayerModelType.WIDE));
	}

	BossRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PlayerModel(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
	}

	/** Its name is already written above its portrait. */
	@Override
	protected boolean shouldShowName(Boss b, double distance) {
		return !(Minecraft.getInstance().screen instanceof MeetScreen || SceneScreen.on()) && super.shouldShowName(b, distance);
	}

	@Override
	public AvatarRenderState createRenderState() {
		return new AvatarRenderState();
	}

	@Override
	public void extractRenderState(Boss b, AvatarRenderState s, float pt) {
		super.extractRenderState(b, s, pt);
		s.skin = SKINS.get(b.art());
		if (SceneScreen.kneels(b.getId())) {
			s.isCrouching = true;
			s.walkAnimationSpeed = 0;
			s.xRot = 40;
			s.yRot = 0;
		}
		// the arm poses of the casters look it up (PlayerModelMixin)
		s.id = b.getId();
		s.showHat = s.showJacket = s.showLeftPants = s.showRightPants = s.showLeftSleeve = s.showRightSleeve = true;
	}

	@Override
	public Identifier getTextureLocation(AvatarRenderState s) {
		return s.skin.body().texturePath();
	}
}
