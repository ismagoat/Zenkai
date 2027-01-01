package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What the crosshair points at, which is not where the body looks once the camera leaves the head (F5, camera
 * mods), and the cut drawn on the screen for Dismantle.
 */
final class Aim {
	private static final double RANGE = 128;
	/** Shorter than this, in interface pixels, a stroke is only a shaky hand. */
	private static final double MIN = 10;

	/** Where the pen went, from the centre of the screen, in interface pixels; the last point is the pen. */
	private static final List<double[]> PATH = new ArrayList<>();
	private static double penX, penY;

	private Aim() {}

	// ---- crosshair ----

	/** The camera is behind the player and theirs, so the crosshair is what they aim with. */
	private static boolean behind(Minecraft mc) {
		var view = mc.options.getCameraType();
		return !view.isFirstPerson() && !view.isMirrored() && mc.getCameraEntity() == mc.player;
	}

	/** Turns the body to the crosshair and tells the server; nothing to do in first person. */
	static void follow(Minecraft mc) {
		if (!behind(mc)) return;
		LocalPlayer p = mc.player;
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 dir = fromEye(p, cam, new Vec3(cam.forwardVector()), distance(p, cam, new Vec3(cam.forwardVector())));
		float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)), pitch = (float) -Math.toDegrees(Math.atan2(dir.y, dir.horizontalDistance()));
		p.setYRot(p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot()));
		p.setXRot(pitch);
		p.setYHeadRot(p.getYRot());
		send(dir, null);
	}

	/** Where the crosshair points, which a camera mod may tell apart from where the head is turned. */
	static Vec3 sight(Minecraft mc) {
		return behind(mc) ? new Vec3(mc.gameRenderer.getMainCamera().forwardVector()) : mc.player.getViewVector(1);
	}

	private static void send(Vec3 a, Vec3 b) {
		if (ClientPlayNetworking.canSend(Net.Aim.TYPE)) ClientPlayNetworking.send(new Net.Aim(a, b));
	}

	/** How far along a camera ray the first enemy or block is. What stands between the camera and the player is skipped. */
	private static double distance(LocalPlayer p, Camera cam, Vec3 dir) {
		double skip = Math.max(0, p.getEyePosition().subtract(cam.position()).dot(dir));
		Vec3 from = cam.position().add(dir.scale(skip)), to = from.add(dir.scale(RANGE));
		HitResult h = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double best = h.getLocation().distanceTo(from);
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, h.getLocation()).inflate(1), e -> e != p && e.isAlive() && !e.isSpectator())) {
			var hit = e.getBoundingBox().inflate(0.3).clip(from, h.getLocation());
			if (hit.isPresent()) best = Math.min(best, hit.get().distanceTo(from));
		}
		return skip + best;
	}

	/** The same point, seen from the eyes. Against a wall it would be off to the side: then the camera's own direction is used. */
	private static Vec3 fromEye(LocalPlayer p, Camera cam, Vec3 dir, double distance) {
		Vec3 d = cam.position().add(dir.scale(distance)).subtract(p.getEyePosition());
		return d.lengthSqr() < 1 || d.normalize().dot(dir) < 0.7 ? dir : d.normalize();
	}

	// ---- stroke ----

	static void restart(boolean centre) {
		if (centre) penX = penY = 0;
		PATH.clear();
		PATH.add(new double[] {penX, penY});
	}

	/** Mouse movement in screen pixels, while the view is held still. */
	static void draw(double dx, double dy) {
		var w = Minecraft.getInstance().getWindow();
		double maxX = w.getGuiScaledWidth() / 2.0 - 4, maxY = w.getGuiScaledHeight() / 2.0 - 4;
		penX = Mth.clamp(penX + dx * w.getGuiScaledWidth() / w.getScreenWidth(), -maxX, maxX);
		penY = Mth.clamp(penY + dy * w.getGuiScaledHeight() / w.getScreenHeight(), -maxY, maxY);
		double[] last = PATH.isEmpty() ? null : PATH.getLast();
		if (last != null && Math.hypot(last[0] - penX, last[1] - penY) < 2) return;
		if (PATH.size() > 400) for (int i = PATH.size() - 2; i > 0; i -= 2) PATH.remove(i);
		PATH.add(new double[] {penX, penY});
	}

	/** The straight cut: from the farthest point the pen went through, to the pen. {x0, y0, x1, y1}, or null if too short. */
	static double[] stroke() {
		double[] far = null;
		double best = MIN;
		for (double[] q : PATH) {
			double d = Math.hypot(q[0] - penX, q[1] - penY);
			if (d >= best) { best = d; far = q; }
		}
		return far == null ? null : new double[] {far[0], far[1], penX, penY};
	}

	/** Sends the drawn cut, as two directions from the eyes. */
	static void cut(Minecraft mc) {
		double[] s = stroke();
		if (s == null) return;
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 a = ray(mc, cam, s[0], s[1]), b = ray(mc, cam, s[2], s[3]);
		if (!behind(mc)) { send(a, b); return; }
		// the camera is off to the side: the cut has to line up at the distance of what it crosses
		double depth = Double.MAX_VALUE;
		Vec3 front = new Vec3(cam.forwardVector());
		for (int i = 0; i <= 8; i++) {
			Vec3 d = ray(mc, cam, Mth.lerp(i / 8.0, s[0], s[2]), Mth.lerp(i / 8.0, s[1], s[3]));
			depth = Math.min(depth, distance(mc.player, cam, d) * d.dot(front));
		}
		send(fromEye(mc.player, cam, a, depth / a.dot(front)), fromEye(mc.player, cam, b, depth / b.dot(front)));
	}

	private static Vec3 ray(Minecraft mc, Camera cam, double x, double y) {
		var w = mc.getWindow();
		return cam.getNearPlane(cam.getFov()).getPointOnPlane((float) (2 * x / w.getGuiScaledWidth()), (float) (-2 * y / w.getGuiScaledHeight())).normalize();
	}
}
