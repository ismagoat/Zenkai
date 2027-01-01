package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A beaten keeper gets up again. A screen, so that the keys and the mouse do nothing meanwhile; the camera is moved by
 * CameraMixin. The moments are those of Duel.
 */
public final class SceneScreen extends Screen {
	private static final int RISE = 26, BURST = 72;
	private final Net.Scene scene;
	private int age;
	/** From the keeper to the player, as the scene begins. */
	private Vec3 front;

	SceneScreen(Net.Scene scene) {
		super(CommonComponents.EMPTY);
		this.scene = scene;
	}

	private static SceneScreen now() {
		return Minecraft.getInstance().screen instanceof SceneScreen s ? s : null;
	}

	public static boolean on() {
		return now() != null;
	}

	/** On its knees, at the start. */
	static boolean kneels(int entity) {
		SceneScreen s = now();
		return s != null && s.scene.entity() == entity && s.age < RISE;
	}

	/** x, y, z, yaw, pitch of the camera; null = the usual one. */
	public static double[] camera(float pt) {
		SceneScreen s = now();
		return s == null ? null : s.view(pt);
	}

	private double[] view(float pt) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || !(mc.level.getEntity(scene.entity()) instanceof LivingEntity boss)) return null;
		Vec3 at = boss.getPosition(pt);
		if (front == null) {
			front = mc.player.position().subtract(at).horizontal();
			front = front.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : front.normalize();
		}
		double t = age + pt, turn, far, high, look;
		if (t < RISE) {
			// close to the ground, slowly nearer
			double k = t / RISE;
			turn = 0.5; far = 3.4 - 0.9 * k; high = 0.45; look = 1;
		} else if (t < BURST) {
			double k = (t - RISE) / (BURST - RISE), s = k * k * (3 - 2 * k);
			turn = 0.5 + 5.4 * s; far = 2.5 + 2.2 * s; high = 0.45 + 1.1 * s; look = 1.1;
		} else {
			// thrown back by the burst, to where the player stands
			double k = Math.min(1, (t - BURST) / 12), s = 1 - (1 - k) * (1 - k) * (1 - k);
			turn = 5.9 + (Math.PI * 2 - 5.9) * s; far = 4.7 + 5.3 * s; high = 1.55 + 0.1 * s; look = 1.1 + 0.4 * s;
		}
		Vec3 out = new Vec3(front.x * Math.cos(turn) - front.z * Math.sin(turn), 0, front.x * Math.sin(turn) + front.z * Math.cos(turn));
		Vec3 eye = at.add(0, look, 0), cam = at.add(out.scale(far)).add(0, high, 0);
		var wall = mc.level.clip(new ClipContext(eye, cam, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
		if (wall.getType() != HitResult.Type.MISS) cam = eye.lerp(wall.getLocation(), 0.9);
		if (t > BURST && t < BURST + 14) {
			double shake = 0.16 * (1 - (t - BURST) / 14);
			cam = cam.add(Math.sin(t * 7.1) * shake, Math.sin(t * 9.3) * shake, Math.cos(t * 8.2) * shake);
		}
		Vec3 d = eye.subtract(cam);
		return new double[] {cam.x, cam.y, cam.z, Math.toDegrees(Math.atan2(-d.x, d.z)), -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))};
	}

	@Override
	public void tick() {
		if (++age >= scene.ticks()) onClose();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		double t = age + pt, in = Math.min(1, t / 6) * Math.min(1, (scene.ticks() - t) / 5);
		// the lower one hides what is usually written there
		int band = (int) (Math.max(48, height / 7) * Mth.clamp(in, 0, 1));
		g.fill(0, 0, width, band, 0xFF000000);
		g.fill(0, height - band, width, height, 0xFF000000);
		Art a = Art.ALL[Mth.clamp(scene.art(), 0, Art.ALL.length - 1)];
		if (t > RISE && minecraft.level != null && minecraft.level.getEntity(scene.entity()) instanceof LivingEntity boss) {
			int half = 90, y = height - band / 2 + 4;
			g.fill(width / 2 - half - 1, y - 1, width / 2 + half + 1, y + 4, 0xFF303038);
			g.fill(width / 2 - half, y, width / 2 - half + (int) (2 * half * Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0, 1)), y + 3, a.color);
		}
		if (t > BURST) g.centeredText(font, Component.translatable("zenkai.boss." + a.id), width / 2, height - band / 2 - 10, 0xFF000000 | Draw.mix(a.color, -1, 0.35));
		if (t > BURST && t < BURST + 8) g.fill(0, band, width, height - band, (int) (220 * (1 - (t - BURST) / 8)) << 24 | 0xFFFFFF);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
