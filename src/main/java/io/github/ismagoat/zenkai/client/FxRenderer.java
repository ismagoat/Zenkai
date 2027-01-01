package io.github.ismagoat.zenkai.client;

import static io.github.ismagoat.zenkai.client.Draw.*;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.Hit;
import io.github.ismagoat.zenkai.Shapes;
import io.github.ismagoat.zenkai.client.ClientFx.Fx;
import java.util.EnumSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Draws every running effect. */
final class FxRenderer {
	enum Hand { RIGHT, LEFT, HIP, FRONT, FINGER }

	static final int WHITE = 0xFFFFFFFF;
	private static final Set<FxKind> HELD = EnumSet.of(FxKind.HAND_CHARGE, FxKind.RED_CHARGE, FxKind.PURPLE_CHARGE, FxKind.KAME_CHARGE,
		FxKind.GENKI_CHARGE, FxKind.RASENGAN, FxKind.CHIDORI, FxKind.KATON_CHARGE, FxKind.CHARGE, FxKind.MAGIC_CHARGE,
		FxKind.SUN_CHARGE, FxKind.KIRIN_CHARGE, FxKind.SHURIKEN_CHARGE);

	private FxRenderer() {}

	static void render(LevelRenderContext ctx) {
		if (ClientFx.ACTIVE.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Draw.begin(mc.gameRenderer.getMainCamera().position());
		for (Fx f : ClientFx.ACTIVE.values()) {
			Entity owner = f.owner == 0 ? null : mc.level.getEntity(f.owner);
			draw(mc, f, owner, f.age + pt, pt);
		}
		SubmitNodeCollector out = ctx.submitNodeCollector();
		Draw.submit(out, ctx.poseStack());
	}

	/** Where a hand is, close enough to the arm poses of PlayerModelMixin. */
	static Vec3 hand(Entity e, float pt, Hand h) {
		Vec3 eye = e.getEyePosition(pt), look = e.getViewVector(pt);
		boolean first = ClientFx.firstPerson(e);
		Vec3 flat = Vec3.directionFromRotation(0, e.getViewYRot(pt)), right = Vec3.directionFromRotation(0, e.getViewYRot(pt) + 90);
		return switch (h) {
			case RIGHT -> first ? eye.add(look.scale(0.9)).add(right.scale(0.55)).add(0, -0.4, 0) : eye.add(look.scale(0.85)).add(right.scale(0.35)).add(0, -0.35, 0);
			case LEFT -> first ? eye.add(look.scale(0.9)).add(right.scale(-0.55)).add(0, -0.4, 0) : eye.add(look.scale(0.85)).add(right.scale(-0.35)).add(0, -0.35, 0);
			case HIP -> first ? eye.add(look.scale(0.9)).add(right.scale(0.5)).add(0, -0.5, 0) : eye.add(right.scale(0.55)).add(flat.scale(-0.1)).add(0, -0.75, 0);
			case FRONT -> eye.add(look.scale(first ? 1.3 : 1)).add(0, first ? -0.7 : -0.3, 0);
			case FINGER -> eye.add(look.scale(first ? 1.2 : 1)).add(right.scale(0.25)).add(0, first ? -0.2 : -0.25, 0);
		};
	}

	/** Around a fist, wherever the gesture has it. */
	private static Vec3 fist(Entity e, float pt, boolean right) {
		return ClientFx.firstPerson(e) ? seen(Anims.arm(e.getId(), pt, right).end()) : fist(e, pt, right, Math.max(0, Anims.reach(e, pt, right)));
	}

	private static boolean giant(Entity e) {
		return e instanceof net.minecraft.world.entity.animal.golem.IronGolem || e instanceof net.minecraft.world.entity.monster.warden.Warden;
	}

	/** Seen from outside: k = 0 hanging, 1 stretched out. */
	private static Vec3 fist(Entity e, float pt, boolean right, float k) {
		float yaw = e instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(pt);
		Vec3 side = Vec3.directionFromRotation(0, yaw + (right ? 90 : -90));
		// long arms, that reach the knees
		if (giant(e)) return e.getPosition(pt).add(side.scale(0.78)).add(0, 0.5, 0).lerp(e.getPosition(pt).add(side.scale(0.55)).add(Vec3.directionFromRotation(0, yaw).scale(1.8)).add(0, 1.85, 0), k);
		return e.getPosition(pt).add(side.scale(0.38)).add(0, e.isCrouching() ? 0.62 : 0.75, 0).lerp(hand(e, pt, right ? Hand.RIGHT : Hand.LEFT), k);
	}

	/** What a blow leaves behind it in the air: a line for a hand, a wider one for a foot, a circle for a sweep. */
	private static void trails(Entity e, float pt, int c) {
		Anims.Pose p = Anims.of(e.getId(), pt);
		if (p == null) return;
		boolean own = ClientFx.firstPerson(e);
		int in = mix(c, WHITE, 0.55);
		for (int i = -1; i <= 1; i += 2) {
			float k = Anims.reach(e, pt, i > 0);
			if (k < 0.2F) continue;
			Vec3 from = own ? seen(Anims.rest(i > 0)) : fist(e, pt, i > 0, 0), to = fist(e, pt, i > 0);
			ribbon(from.lerp(to, 0.25), to, 0.005, own ? 0.06 : 0.17, alpha(c, 0), alpha(in, 0.85 * k), true);
		}
		float kick = p.limb(Hit.KICK), low = p.limb(Hit.SWEEP);
		Vec3 o = e.getPosition(pt), flat = Vec3.directionFromRotation(0, e.getViewYRot(pt));
		if (kick > 0.2F) {
			Anims.Limb leg = own ? Anims.leg(e.getId(), pt) : null;
			Vec3 to = leg != null ? seen(leg.end()) : o.add(flat.scale(1.15 * kick)).add(0, 1.05, 0);
			ribbon(own ? to.add(0, -0.5, 0) : o.add(0, 0.7, 0), to, 0.01, own ? 0.12 : 0.26, alpha(c, 0), alpha(in, 0.9 * kick), true);
		}
		if (low > 0.1F || p.hit() == Hit.TATSU) {
			double r = p.hit() == Hit.TATSU ? 1.7 : 1.5, a = p.hit() == Hit.TATSU ? 0.7 : low;
			ring(o.add(0, p.hit() == Hit.TATSU ? 1 : 0.18, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * 0.7, r, alpha(c, 0), alpha(in, 0.8 * a), 30, true);
		}
	}

	/** Where a point of the hand, which has its own field of view, shows in the world. */
	private static Vec3 seen(Vec3 v) {
		Minecraft mc = Minecraft.getInstance();
		var cam = mc.gameRenderer.getMainCamera();
		double k = Math.tan(Math.toRadians(cam.getFov() / 2)) / Math.tan(Math.toRadians(35));
		return cam.position().add(new Vec3(cam.leftVector()).scale(-v.x * k)).add(new Vec3(cam.upVector()).scale(v.y * k)).add(new Vec3(cam.forwardVector()).scale(-v.z));
	}

	/** Three by five dots for each digit. */
	private static final int[] DIGITS = {0b111101101101111, 0b010110010010111, 0b111001111100111, 0b111001111001111, 0b101101111001001,
		0b111100111001111, 0b111100111101111, 0b111001010010010, 0b111101111101111, 0b111101111001111};

	/** A number turned to the camera: black, with a red edge. */
	private static void number(Vec3 at, int n, double dot, double a, int c) {
		Vec3 look = facing(at), right = new Vec3(0, 1, 0).cross(look);
		if (right.lengthSqr() < 1e-6) return;
		right = right.normalize();
		Vec3 up = look.cross(right), x = right, front = look.scale(0.01);
		String s = "" + n;
		for (int layer = 0; layer < 2; layer++) {
			double grow = layer == 0 ? dot * 0.95 : dot * 0.5;
			int color = layer == 0 ? alpha(c, a) : alpha(0x0A0004, a);
			Vec3 o = layer == 0 ? at : at.add(front);
			over(() -> {
				for (int i = 0; i < s.length(); i++) for (int k = 0; k < 15; k++) {
					if ((DIGITS[s.charAt(i) - '0'] >> 14 - k & 1) == 0) continue;
					double dx = (i * 4 + k % 3 - (s.length() * 4 - 2) / 2.0) * dot, dy = (2 - k / 3) * dot;
					Vec3 m = o.add(x.scale(dx)).add(up.scale(dy)), w = x.scale(grow), h = up.scale(grow);
					quad(m.subtract(w).subtract(h), color, m.add(w).subtract(h), color, m.add(w).add(h), color, m.subtract(w).add(h), color);
				}
			});
		}
	}

	/** In first person a big ball in the hand would hide everything. */
	static double near(Entity owner, double r) {
		return ClientFx.firstPerson(owner) ? Math.min(0.26, r) : r;
	}

	static double out(double t) {
		t = Mth.clamp(t, 0, 1);
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	private static void draw(Minecraft mc, Fx f, Entity owner, float t, float pt) {
		Vec3 at = f.pos.add(f.dir.scale(t));
		double life = Mth.clamp(t / f.duration, 0, 1), left = f.duration - t;
		long flick = f.age + f.id * 31L;
		int c = f.color;
		// what the player holds: k0 = power, 0 to 1; above 1 comes the destruction
		double stage = Mth.lerp(pt, f.showO, f.show), k0 = Math.min(1, stage);
		if (stage > 1.01 && owner != null && HELD.contains(f.kind)) unstable(owner, pt, stage - 1, t, flick);
		switch (f.kind) {
			// not over the screen the caster is drawing on
			case HAND_CHARGE -> { if (owner != null && !(ZenkaiClient.drawing() && ClientFx.firstPerson(owner))) {
				Vec3 h = hand(owner, pt, Hand.RIGHT);
				double r = near(owner, 0.06 + 0.4 * k0);
				ball(h, r, c, 1);
				swirl(h, r * 2.6, t * 0.5, c, 4, 1);
				if (k0 > 0.97) sparks(h, r * 2.2, 5, 0.015, alpha(mix(c, WHITE, 0.6), 0.9), flick, true);
			} }
			case BLUE_ORB -> {
				double r = f.size * Math.min(1, t / 6) * (left < 5 ? left / 5 : 1);
				Vec3 o = f.last.lerp(f.here, pt);
				ball(o, r, c, 1);
				over(() -> glow(o, r * 0.45, 0xFF050A30, 0x00050A30, false));
				swirl(o, r * 3.2, t * 0.35, c, 5, -1);
				sparks(o, r * 1.6, 4, 0.05, alpha(0x9FC4FF, 0.9), flick, true);
			}
			case RED_CHARGE -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.FINGER);
				double r = near(owner, 0.05 + 0.4 * k0);
				ball(h, r, c, 1);
				swirl(h, r * 2.6, -t * 0.6, c, 4, 1);
				sparks(h, r * 2, 3 + (int) (4 * k0), 0.015, alpha(0xFF8080, 0.9), flick, true);
			} }
			case RED_ORB -> {
				ball(at, f.size, c, 1);
				trail(at, f.dir, 7, f.size * 0.9, c, t);
				sparks(at, f.size * 2, 4, 0.05, alpha(0xFF7070, 0.9), flick, true);
			}
			case PURPLE_CHARGE -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.FRONT).add(owner.getViewVector(pt).scale(0.9));
				Vec3 right = Vec3.directionFromRotation(0, owner.getViewYRot(pt) + 90);
				double m = Math.min(1, k0 / 0.7), d = 1.5 * (1 - m * m), a = t * 0.25 * m;
				Vec3 off = right.scale(Math.cos(a) * d).add(0, Math.sin(a) * d, 0);
				if (m < 1) {
					ball(h.add(off), 0.35, 0xFFFF2B3A, 1);
					ball(h.subtract(off), 0.35, 0xFF3D7BFF, 1);
					bolt(h.add(off), h.subtract(off), 0.5, 0.05, alpha(0xD9A6FF, m), RandomSource.create(flick), true);
				} else {
					ball(h, 0.3 + 1.4 * (k0 - 0.7), c, 1);
					sparks(h, 1.2, 6, 0.05, alpha(0xE0B0FF, 1), flick, true);
				}
			} }
			case PURPLE_ORB -> {
				double r = f.size * Math.min(1, 0.4 + t / 8);
				ball(at, r, c, 1);
				glow(at, r * 0.6, 0xFFFFFFFF, 0x00FFD0FF, false);
				swirl(at, r * 1.9, t * 0.5, 0xFFE070FF, 6, 1);
				sparks(at, r * 1.7, 9, 0.12, alpha(0xE8B8FF, 1), flick, true);
				trail(at, f.dir, 12, r * 0.95, c, t);
			}
			case INFINITY -> { if (owner != null) {
				boolean first = ClientFx.firstPerson(owner);
				Vec3 o = owner.getPosition(pt).add(0, 1, 0);
				for (int i = 0; i < 3; i++) {
					double k = (t * 0.02 + i / 3.0) % 1, r = 2.6 - 1.5 * k;
					ring(o.add(0, first ? -0.95 : 0, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r - 0.06, r, alpha(c, (first ? 0.25 : 0.5) * Math.sin(k * Math.PI)), alpha(c, 0), 40, true);
				}
				if (!first) glow(o, 1.7, alpha(c, 0.02), alpha(c, 0.16), true);
			} }
			case SLASH -> {
				Vec3 dir = f.dir.normalize(), p = f.pos.add(f.dir.scale(Math.max(0, t)));
				Vec3 along = Shapes.blade(dir, f.id);
				crescent(p, along, dir, f.size, f.size * 0.5, 0.1 + 0.05 * f.size, 0xFF200508, 0xFFFFFFFF);
				crescent(p.subtract(dir.scale(0.12)), along, dir, f.size * 0.95, f.size * 0.5, 0.06 + 0.03 * f.size, WHITE, 0xFFFF9090);
			}
			case SLASH_HIT -> {
				RandomSource r = RandomSource.create(f.id * 991L);
				double a = 1 - life, len = f.size * (0.8 + 0.5 * out(t / 3));
				for (int i = 0; i < 2; i++) {
					// a drawn cut leaves its own direction on whoever it crossed
					Vec3 along = (i == 0 && f.side.lengthSqr() > 0 ? f.side : unit(r).multiply(1, 0.6, 1).normalize()).scale(len);
					over(() -> ribbon(f.pos.subtract(along), f.pos.add(along), 0.07 * a, 0.02, alpha(0x180004, a), alpha(0x180004, a), false));
					ribbon(f.pos.subtract(along), f.pos.add(along), 0.05 * a, 0.02, alpha(WHITE, a), alpha(c, a), true);
				}
			}
			case CUT -> {
				// flies along the line drawn on the screen, and opens with the distance
				double d = Math.max(1, f.dir.length() * t);
				Vec3 m = f.pos.add(f.dir.normalize().scale(d)), half = f.side.scale(d);
				double w = (0.012 + 0.014 * f.size) * d + 0.02;
				for (int i = -1; i <= 1; i += 2) {
					Vec3 tip = m.add(half.scale(i));
					ribbon(m, tip, w * 3, w * 0.4, alpha(0xFF2030, 0.75), alpha(0xFF2030, 0.2), true);
					over(() -> ribbon(m, tip, w * 1.3, 0.01, 0xFF200508, 0xFF200508, false));
					over(() -> ribbon(m, tip, w * 0.7, 0.01, WHITE, WHITE, false));
				}
			}
			case CLEAVE_READY -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.RIGHT);
				RandomSource r = RandomSource.create(mc.level.getGameTime() / 2 * 991L + f.id);
				for (int i = 0; i < 3; i++) {
					Vec3 along = unit(r).scale(0.16 + 0.14 * r.nextDouble()), o = h.add(unit(r).scale(0.1));
					ribbon(o.subtract(along), o.add(along), 0.03, 0.004, alpha(0xFF2030, 0.9), alpha(0xFF2030, 0.4), true);
					over(() -> ribbon(o.subtract(along), o.add(along), 0.012, 0.002, WHITE, WHITE, false));
				}
			} }
			case GUARD -> { if (owner != null) {
				// size 1 = braced, 2 = just took a blow
				Vec3 o = owner.getPosition(pt);
				double hit = Math.max(0, stage - 1);
				Vec3 u = new Vec3(1, 0, 0), v = new Vec3(0, 0, 1);
				ring(o.add(0, 0.04, 0), u, v, 0.55, 0.8 + 0.5 * hit, alpha(c, 0.35 + 0.6 * hit), alpha(c, 0), 28, true);
				if (!ClientFx.firstPerson(owner)) {
					glow(o.add(0, 0.8, 0), 1.15, alpha(c, 0.03 + 0.35 * hit), alpha(c, 0.2 + 0.6 * hit), true);
					for (int i = 0; i < 2; i++) {
						double k = (t * 0.03 + i * 0.5) % 1;
						ring(o.add(0, 0.1 + 1.4 * k, 0), u, v, 0.5, 0.58, alpha(c, 0.6 * Math.sin(Math.PI * k)), alpha(c, 0), 28, true);
					}
				}
			} }
			case FISTS -> { if (owner != null && !owner.isInvisible()) trails(owner, pt, c); if (owner != null && !owner.isInvisible()) for (int i = -1; i <= 1; i += 2) {
				Vec3 h = fist(owner, pt, i > 0);
				// seen from inside, it must not hide the fight
				boolean own = ClientFx.firstPerson(owner);
				double r = own ? 0.07 : (giant(owner) ? 2 : 1) * 0.17 + 0.02 * Math.sin(t * 0.7 + i), big = own ? 0.4 : 1;
				glow(h, r, alpha(c, 0.55 * big), alpha(c, 0), true);
				glow(h, r * 2.1, alpha(c, 0.4 * big), alpha(c, 0), true);
				RandomSource rnd = RandomSource.create(f.id * 31L + i);
				for (int j = 0; j < 5; j++) {
					double k = (t * 0.09 + rnd.nextDouble()) % 1, a = rnd.nextDouble() * 6.283;
					Vec3 o = h.add(Math.cos(a) * 0.1 * big, (-0.05 + 0.3 * k) * big, Math.sin(a) * 0.1 * big);
					ribbon(o, o.add(0, 0.16 * (1 - k) * big, 0), 0.045 * (1 - k) * big, 0.005, alpha(mix(c, WHITE, 0.4), 0.8 * (1 - k)), alpha(c, 0), true);
				}
			} }
			case SIGN -> { if (owner != null) {
				Vec3 h = ClientFx.firstPerson(owner) ? seen(new Vec3(0, -0.13, -0.8)) : hand(owner, pt, Hand.FRONT).add(0, -0.15, 0);
				double a = 1 - life, r = (ClientFx.firstPerson(owner) ? 0.16 : 0.42) * out(t / 5);
				Vec3[] b = basis(facing(h));
				glow(h, r * 1.3, alpha(c, 0.55 * a), alpha(c, 0), true);
				ring(h, b[0], b[1], r, r * 1.12, alpha(mix(c, WHITE, 0.6), 0.9 * a), alpha(c, 0), 28, true);
			} }
			case IMPACT -> {
				Vec3[] b = basis(facing(f.pos));
				// a hand is a stroke, a foot a ring, a sweep a circle on the ground; only the last blow of a chain bursts
				double a = 1 - life, r = f.size * out(t / 2.5);
				int look = (int) f.side.x, in = mix(c, WHITE, 0.7);
				glow(f.pos, r * (look < 2 ? 0.22 : 0.3), alpha(WHITE, a), alpha(c, 0), true);
				if (look < 2) {
					Vec3 s = b[0].scale(look == 0 ? 0.75 : -0.75).add(b[1].scale(0.65));
					ribbon(f.pos.subtract(s.scale(r * 1.3)), f.pos, 0.01, 0.1 * a, alpha(c, 0), alpha(in, a), true);
					ribbon(f.pos, f.pos.add(s.scale(r * 1.3)), 0.1 * a, 0.01, alpha(in, a), alpha(c, 0), true);
				} else if (look == 3) ring(f.pos, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * 1.1, r * 1.5, alpha(c, 0), alpha(in, 0.8 * a), 32, true);
				else ring(f.pos, b[0], b[1], r * 0.72, r * 0.8, alpha(c, 0), alpha(in, 0.7 * a), 28, true);
				if (look == 4) {
					ring(f.pos.add(f.dir.scale(0.5 * out(life))), b[0], b[1], r * 1.05, r * 1.12, alpha(c, 0), alpha(in, 0.5 * a), 32, true);
					rays(f.pos, r * 1.3, 8, c, 0.6 * a, f.id);
				}
			}
			case STREAK -> {
				// the number of the streak, thrown up like sparks
				RandomSource rnd = RandomSource.create(f.id * 77L);
				double a = Math.min(1, left / 10);
				for (int i = 0; i < 7; i++) {
					double an = i * 0.9 + rnd.nextDouble(), sp = i == 0 ? 0 : 0.05 + 0.07 * rnd.nextDouble(), up = 0.16 + 0.12 * rnd.nextDouble();
					Vec3 o = f.pos.add(Math.cos(an) * sp * t, up * t - 0.0042 * t * t, Math.sin(an) * sp * t);
					number(o, Math.round(f.size), i == 0 ? 0.09 : 0.045 + 0.02 * rnd.nextDouble(), a, c);
				}
			}
			case BLACK_FLASH_READY -> { if (owner != null) blackLightning(hand(owner, pt, Hand.RIGHT), 0.35, 4, 0.03, 1, mc.level.getGameTime()); }
			case BLACK_FLASH -> {
				double a = 1 - life * life, r = f.size * out(t / 4);
				glow(f.pos, r * 0.8, alpha(0x000000, 0.9 * a), alpha(0x30000A, 0), false);
				glow(f.pos, r * 1.2, alpha(0xFF0020, 0.7 * a), alpha(0xFF0020, 0), true);
				blackLightning(f.pos, r, 14, 0.12 * a, a, flick);
				Vec3[] b = basis(facing(f.pos));
				ring(f.pos, b[0], b[1], r * 1.1, r * 1.25, alpha(0xFF2040, a), alpha(0xFF2040, 0), 32, true);
			}
			case HEAL -> { if (owner != null) {
				Vec3 o = owner.getPosition(pt);
				for (int i = 0; i < 3; i++) {
					double y = (life * 2.4 + i * 0.8) % 2.4;
					ring(o.add(0, y, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.7, 0.95, alpha(c, 0.8 * (1 - life)), alpha(c, 0), 28, true);
				}
			} }
			case DOMAIN_VOID -> domainVoid(f, t, left);
			case DOMAIN_SHRINE -> domainShrine(f, t, left, flick);
			case CHARGE -> aura(owner, pt, t, c, 0.8);
			case MAX -> { if (owner != null) {
				aura(owner, pt, t, c, f.size > 2 ? 1 : 0.7);
				blackLightning(owner.getPosition(pt).add(0, 1, 0), f.size > 2 ? 1.5 : 1.1, f.size > 2 ? 5 : 2, 0.03, 0.9, flick);
			} }
			case KAME_CHARGE -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.HIP);
				double k = k0, r = 0.07 + 0.38 * k;
				ball(h, r * (1 + 0.08 * Math.sin(t)), c, 1);
				rays(h, r * 5, 8, c, 0.6, t);
				if (k > 0.97) sparks(h, 0.7, 4, 0.02, alpha(0xBFF0FF, 1), flick, true);
			} }
			case KAME_BEAM, BLACK_BEAM -> { if (owner != null) beam(mc, f, owner, t, pt, left); }
			case KI -> {
				ball(at, f.size * 0.8, c, 1);
				trail(at, f.dir, 2.5, f.size * 0.7, c, t);
			}
			case GENKI_CHARGE -> { if (owner != null) {
				double r = Shapes.genki((float) k0);
				genki(owner.getPosition(pt).add(0, 3.2 + r, 0), r, c, t, flick);
			} }
			case GENKI -> genki(at, f.size, c, t, flick);
			case BLINK -> {
				double a = 1 - life;
				for (int i = 0; i < 7; i++) {
					double y = 0.15 + i * 0.28, w = (0.7 + 0.5 * ((i * 37 + f.id) % 5) / 5.0) * a;
					Vec3 m = f.pos.add(0, y, 0), side = basis(facing(m))[0].scale(w);
					ribbon(m.subtract(side), m.add(side), 0.05, 0.05, alpha(WHITE, a), alpha(c, a), true);
				}
			}
			case RASENGAN -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.RIGHT);
				double r = near(owner, 0.12 + 0.6 * k0);
				ball(h, r, c, 1);
				RandomSource rnd = RandomSource.create(5);
				for (int i = 0; i < 5; i++) {
					Vec3[] b = basis(unit(rnd));
					double a = t * 1.1 + i;
					Vec3 u = b[0].scale(Math.cos(a)).add(b[1].scale(Math.sin(a))), v = b[1].scale(Math.cos(a)).subtract(b[0].scale(Math.sin(a)));
					arc(h, u, v, r * 1.15, 4, 0.03, alpha(WHITE, 0.9));
				}
				if (f.dir.lengthSqr() > 0) trail(h, owner.getViewVector(pt), 3, r, c, t);
			} }
			case CHIDORI -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.RIGHT);
				ball(h, 0.09 + 0.16 * k0, c, 1);
				sparks(h, 0.35 + 0.9 * k0, 5 + (int) (8 * k0), 0.014, alpha(0xA8D8FF, 1), flick, true);
				Vec3 back = owner.getViewVector(pt).scale(-1);
				RandomSource rnd = RandomSource.create(flick);
				if (f.dir.lengthSqr() > 0) for (int i = 0; i < 5; i++) bolt(h, h.add(back.scale(3)).add(unit(rnd).scale(0.8)), 0.4, 0.015, alpha(c, 0.9), rnd, true);
			} }
			case KATON_CHARGE -> { if (owner != null) ball(owner.getEyePosition(pt).add(owner.getViewVector(pt).scale(0.7)).add(0, -0.15, 0), 0.06 + 0.35 * k0, c, 0.9); }
			case FIREBALL -> {
				double r = f.size * Math.min(1, 0.4 + t / 6);
				ball(at, r, c, 1);
				glow(at, r * 0.7, 0xFFFFF0A0, 0x00FFB020, false);
				RandomSource rnd = RandomSource.create(flick / 2);
				Vec3 back = f.dir.normalize().scale(-1);
				for (int i = 0; i < 14; i++) {
					Vec3 b = at.add(unit(rnd).scale(r * 0.8));
					ribbon(b, b.add(back.scale(1.5 + rnd.nextDouble() * 3)).add(0, rnd.nextDouble(), 0), 0.5, 0.05, alpha(i % 2 == 0 ? 0xFFB020 : 0xFF4A00, 0.8), alpha(0xFF3000, 0), true);
				}
			}
			case SHOCKWAVE -> {
				double r = f.size * out(life), a = 1 - life;
				Vec3 u = new Vec3(1, 0, 0), v = new Vec3(0, 0, 1);
				dome(f.pos, r, alpha(c, 0.28 * a), alpha(c, 0.05 * a));
				ring(f.pos, u, v, r * 0.8, r, alpha(c, 0), alpha(c, 0.9 * a), 48, true);
				ring(f.pos, u, v, r, r * 1.06, alpha(c, 0.9 * a), alpha(c, 0), 48, true);
			}
			case BLAST -> {
				double r = f.size * out(life * 1.4), a = 1 - life;
				glow(f.pos, r, alpha(c, 0.8 * a), alpha(c, 0.1 * a), false);
				glow(f.pos, r * 1.3, alpha(WHITE, a), alpha(c, 0), true);
				rays(f.pos, r * 1.6, 12, c, 0.8 * a, f.id);
				Vec3[] b = basis(facing(f.pos));
				ring(f.pos, b[0], b[1], r * 1.05, r * 1.2, alpha(WHITE, 0.8 * a), alpha(c, 0), 36, true);
			}
			case POOF -> { }
			case AMATERASU -> {
				Vec3 o = owner != null ? owner.getPosition(pt) : f.pos;
				double w = owner != null ? owner.getBbWidth() * 0.65 : f.size, h = owner != null ? owner.getBbHeight() * 1.15 : 1.6;
				double a = Math.min(1, Math.min(t / 6, left / 10));
				int n = owner != null ? 16 : 46;
				RandomSource rnd = RandomSource.create(f.id);
				for (int i = 0; i < n; i++) {
					double ang = rnd.nextDouble() * 6.283, d = w * Math.sqrt(rnd.nextDouble()), sp = 0.05 + rnd.nextDouble() * 0.05;
					double k = (t * sp + rnd.nextDouble()) % 1, y = owner != null ? rnd.nextDouble() * h * 0.7 : 0;
					Vec3 b = o.add(Math.cos(ang) * d, y, Math.sin(ang) * d);
					Vec3 tip = b.add(Math.sin(t * 0.3 + i) * 0.15, h * 0.6 * Math.sin(k * Math.PI) + 0.1, Math.cos(t * 0.27 + i) * 0.15);
					ribbon(b, tip, 0.32, 0.03, alpha(0x5A0A2A, 0.8 * a), alpha(0x8A1040, 0), true);
					over(() -> ribbon(b, tip, 0.24, 0.02, alpha(0x050003, a), alpha(0x050003, 0.7 * a), false));
				}
			}
			default -> {
				if (f.kind.domain()) Scenes.draw(f, t, left, flick);
				else FxArts.draw(f, owner, t, pt, life, left, stage, flick);
			}
		}
	}

	// ---- composite drawings ----

	/** Two colours: the body and its heart, white or, for the black beam, darkness ringed with light. */
	private static void beam(Minecraft mc, Fx f, Entity owner, float t, float pt, double left) {
		boolean black = f.kind == FxKind.BLACK_BEAM;
		int c = f.color, core = black ? 0xFF050208 : WHITE;
		Vec3 a = hand(owner, pt, Hand.FRONT), look = owner.getViewVector(pt), eye = owner.getEyePosition(pt);
		double len = Math.min(90, 6 * (t + 1));
		Vec3 b = mc.level.clip(new ClipContext(eye, eye.add(look.scale(len)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
		double w = f.size * Math.min(1, left / 8) * (1 + 0.06 * Math.sin(t * 2.3)), s = Math.min(0.35, w);
		Vec3 neck = a.lerp(b, Math.min(1, (ClientFx.firstPerson(owner) ? 7.0 : 3.0) / Math.max(3, a.distanceTo(b))));
		tube(a, neck, s, w * 0.8, alpha(c, 0.75), alpha(c, 0.75), 16, false);
		tube(neck, b, w * 0.8, w * 0.8, alpha(c, 0.75), alpha(c, 0.75), 16, false);
		tube(a, neck, s * 0.5, w * 0.45, alpha(core, 0.9), alpha(core, 0.9), 12, false);
		tube(neck, b, w * 0.45, w * 0.45, alpha(core, 0.9), alpha(core, 0.9), 12, false);
		ribbon(a, neck, s * 2, w * 2.2, alpha(c, 0.7), alpha(c, 0.7), true);
		ribbon(neck, b, w * 2.2, w * 2.2, alpha(c, 0.7), alpha(c, 0.7), true);
		if (!ClientFx.firstPerson(owner)) ball(a, s * 1.5, c, 1);
		ball(b, w * 1.7, c, 0.9);
		rays(b, w * 5, 10, c, 0.6, t);
		double run = (t * 2.5) % 5;
		for (double d = run; d < a.distanceTo(b); d += 5) {
			Vec3[] u = basis(look);
			ring(a.add(b.subtract(a).normalize().scale(d)), u[0], u[1], w * 0.85, w * 1.35, alpha(mix(c, WHITE, 0.8), 0.6), alpha(c, 0), 20, true);
		}
		if (!black) return;
		over(() -> {
			tube(a, neck, s * 0.7, w * 0.6, 0xF0050208, 0xF0050208, 14, false);
			tube(neck, b, w * 0.6, w * 0.6, 0xF0050208, 0xF0050208, 14, false);
			glow(b, w * 1.3, 0xFF050208, 0x90050208, false);
		});
		blackLightning(b, w * 3, 8, 0.05, 1, f.age);
	}

	static void swirl(Vec3 at, double r, double spin, int color, int arms, int dir) {
		Vec3[] b = basis(facing(at));
		for (int i = 0; i < arms; i++) {
			Vec3 p = null;
			for (int k = 0; k <= 10; k++) {
				double q = k / 10.0, a = spin * dir + Math.PI * 2 * i / arms + q * 2.4 * dir, d = r * (0.25 + 0.75 * q);
				Vec3 n = at.add(b[0].scale(Math.cos(a) * d)).add(b[1].scale(Math.sin(a) * d));
				if (p != null) ribbon(p, n, r * 0.06 * (1.1 - q), r * 0.06 * (1 - q), alpha(color, 0.9 * (1.1 - q)), alpha(color, 0.9 * (1 - q)), true);
				p = n;
			}
		}
	}

	static void arc(Vec3 at, Vec3 u, Vec3 v, double r, double angle, double w, int color) {
		Vec3 p = at.add(u.scale(r));
		for (int i = 1; i <= 8; i++) {
			double a = angle * i / 8;
			Vec3 n = at.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			ribbon(p, n, w, w * (1 - i / 9.0), alpha(color, 1 - (i - 1) / 8.0), alpha(color, 1 - i / 8.0), true);
			p = n;
		}
	}

	static void trail(Vec3 at, Vec3 dir, double len, double w, int color, double t) {
		Vec3 back = at.subtract(dir.normalize().scale(Math.min(len, 1 + t * dir.length())));
		ribbon(at, back, w, w * 0.1, alpha(color, 0.8), alpha(color, 0), true);
	}

	static void rays(Vec3 at, double r, int n, int color, double a, double t) {
		RandomSource rnd = RandomSource.create(n * 77L);
		Vec3[] b = basis(facing(at));
		for (int i = 0; i < n; i++) {
			double ang = rnd.nextDouble() * 6.283 + t * 0.03, len = r * (0.5 + 0.5 * Math.abs(Math.sin(t * 0.2 + i * 2.1)));
			Vec3 d = b[0].scale(Math.cos(ang)).add(b[1].scale(Math.sin(ang))), s = b[0].scale(-Math.sin(ang)).add(b[1].scale(Math.cos(ang))).scale(r * 0.06);
			Vec3 tip = at.add(d.scale(len));
			tri(at, alpha(color, a), tip.add(s), alpha(color, 0), tip.subtract(s), alpha(color, 0));
		}
	}

	private static void genki(Vec3 at, double r, int color, double t, long flick) {
		glow(at, r, alpha(0xC8F4FF, 0.95), alpha(0x35B8F0, 0.85), false);
		glow(at, r * 0.8, alpha(WHITE, 0.35), alpha(color, 0), true);
		glow(at, r * 1.7, alpha(color, 0.5), alpha(color, 0), true);
		swirl(at, r * 1.05, t * 0.08, 0xFFBFF6FF, 5, 1);
		rays(at, r * 2, 9, color, 0.18, t);
		sparks(at, r * 1.05, 5, 0.012 * r, alpha(0xD0F8FF, 0.9), flick, true);
	}

	static void blackLightning(Vec3 at, double r, int n, double w, double a, long seed) {
		sparks(at, r, n, w * 1.8, alpha(0xFF0018, 0.9 * a), seed, true);
		over(() -> sparks(at, r, n, w * 1.1, alpha(0x080000, a), seed, false));
	}

	/** Flames rising around the body. */
	private static void aura(Entity owner, float pt, float t, int color, double strength) {
		if (owner == null) return;
		Vec3 o = owner.getPosition(pt);
		if (ClientFx.firstPerson(owner)) {
			// only on the ground around the feet, so the view stays clear
			ring(o.add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.9, 1.5, alpha(color, 0.35 * strength), alpha(color, 0), 24, true);
			return;
		}
		glow(o.add(0, 1, 0), 1.7, alpha(color, 0.35 * strength), alpha(color, 0), true);
		for (int i = 0; i < 22; i++) {
			double a = i * 2.39996, sp = 0.07 + (i % 5) * 0.015, k = (t * sp + i * 0.37) % 1;
			double r = 0.62 * (1 - 0.35 * k) + 0.05 * Math.sin(t * 0.5 + i), y = -0.1 + k * 1.7, h = 1.05 * Math.sin(Math.PI * Math.min(1, k + 0.25));
			Vec3 b = o.add(Math.cos(a) * r, y, Math.sin(a) * r), tip = o.add(Math.cos(a) * r * 0.55, y + h, Math.sin(a) * r * 0.55);
			ribbon(b, tip, 0.24, 0.02, alpha(color, strength * (1 - k)), alpha(WHITE, 0), true);
		}
	}

	/** Second stage of a charge: the ground cracks with red light around the caster. */
	private static void unstable(Entity owner, float pt, double k, float t, long flick) {
		Vec3 o = owner.getPosition(pt).add(0, 0.06, 0), u = new Vec3(1, 0, 0), v = new Vec3(0, 0, 1);
		double r = 1.2 + 2.6 * k + 0.1 * Math.sin(t * 1.5);
		ring(o, u, v, r * 0.8, r, alpha(0xFF3010, 0), alpha(0xFF5020, 0.5 + 0.5 * k), 40, true);
		ring(o, u, v, r, r * 1.08, alpha(0xFF5020, 0.5 + 0.5 * k), alpha(0xFF3010, 0), 40, true);
		RandomSource rnd = RandomSource.create(flick);
		for (int i = 0; i < 3 + (int) (7 * k); i++) {
			double a = rnd.nextDouble() * 6.283;
			Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
			bolt(o.add(d.scale(r * 0.5)), o.add(d.scale(r * 1.15)).add(0, rnd.nextDouble() * 1.2 * k, 0), 0.35, 0.02 + 0.02 * k, alpha(0xFF5030, 0.9), rnd, true);
		}
	}

	/** Golden spikes planted on the head. */
	private static void hair(LivingEntity e, float pt) {
		float yaw = e.getViewYRot(pt), pitch = e.getViewXRot(pt);
		Vec3 fwd = Vec3.directionFromRotation(pitch, yaw), up = Vec3.directionFromRotation(pitch - 90, yaw), right = fwd.cross(up);
		Vec3 neck = e.getPosition(pt).add(0, e.getEyeHeight() - 0.22, 0);
		double[][] s = { // x, y, z on the head; then the direction and length of the spike
			{0, .48, .1, 0, 1, .15, .5}, {.13, .48, .05, .35, 1, .05, .45}, {-.13, .48, .05, -.35, 1, .05, .45},
			{0, .48, -.1, 0, 1, -.4, .55}, {.17, .45, -.1, .7, .9, -.3, .42}, {-.17, .45, -.1, -.7, .9, -.3, .42},
			{.1, .42, -.22, .3, .6, -1, .42}, {-.1, .42, -.22, -.3, .6, -1, .42}, {0, .28, -.24, 0, .1, -1, .36},
			{.24, .34, -.05, 1, .5, -.2, .3}, {-.24, .34, -.05, -1, .5, -.2, .3},
			{.09, .46, .24, .35, .1, .5, .24}, {-.09, .46, .24, -.35, .1, .5, .24}
		};
		for (double[] h : s) {
			Vec3 b = neck.add(right.scale(h[0])).add(up.scale(h[1])).add(fwd.scale(h[2]));
			Vec3 d = right.scale(h[3]).add(up.scale(h[4])).add(fwd.scale(h[5])).normalize();
			spike(b.subtract(d.scale(0.08)), b.add(d.scale(h[6])), 0.13, 0xFFF2B416, 0xFFFFF3A0);
		}
	}

	static void dome(Vec3 at, double r, int low, int high) {
		sphere(at, r, (a, b, c, d, y) -> quad(a, mix(low, high, y), b, mix(low, high, y), c, mix(low, high, y), d, mix(low, high, y)));
	}

	interface Patch { void add(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double height); }

	private static Vec3 near(Vec3 p, double far) {
		Vec3 to = p.subtract(Draw.camera);
		double d = to.horizontalDistance();
		return d > far ? Draw.camera.add(to.scale(far / d)) : p;
	}

	static void sphere(Vec3 at, double r, Patch p) {
		int n = 32, m = 16;
		Vec3[][] v = new Vec3[m + 1][n + 1];
		// from inside, a wall further than the fog is drawn closer: it looks the same, but can be seen
		double far = Draw.camera.distanceTo(at) < r ? Minecraft.getInstance().options.getEffectiveRenderDistance() * 13.0 : 1e9;
		for (int i = 0; i <= m; i++) for (int j = 0; j <= n; j++) {
			double e = Math.PI * (i / (double) m - 0.5), a = Math.PI * 2 * j / n;
			v[i][j] = near(at.add(Math.cos(e) * Math.cos(a) * r, Math.sin(e) * r, Math.cos(e) * Math.sin(a) * r), far);
		}
		for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) p.add(v[i][j], v[i][j + 1], v[i + 1][j + 1], v[i + 1][j], Math.abs(i * 2.0 / m - 1));
	}

	private static void domainVoid(Fx f, float t, double left) {
		double grow = out(t / 14), r = f.size * grow * (left < 6 ? 0.98 : 1);
		sphere(f.pos, r, (a, b, c, d, y) -> portalQuad(a, b, c, d));
		boolean inside = Draw.camera.distanceTo(f.pos) < r;
		if (inside) {
			floor(f, r, (a, b, c, d) -> portalQuad(a, b, c, d));
			// the black sun hanging over the emptiness, and slow stars around it
			Vec3 sun = f.pos.add(0, f.size * 0.42, 0).add(f.dir.scale(f.size * 0.75));
			double s = 3.4 * grow;
			glow(sun, s * 2.6, alpha(0xCFE0FF, 0.55), alpha(0x5040FF, 0), true);
			Vec3[] b = basis(facing(sun));
			ring(sun, b[0], b[1], s * 0.9, s * 1.35, alpha(WHITE, 1), alpha(0x9080FF, 0), 40, true);
			over(() -> glow(sun, s, 0xFF000000, 0xFF000000, false));
			RandomSource rnd = RandomSource.create(f.id);
			for (int i = 0; i < 110; i++) {
				Vec3 u = unit(rnd);
				double a = t * 0.002 * (1 + i % 3);
				u = new Vec3(u.x * Math.cos(a) - u.z * Math.sin(a), Math.abs(u.y), u.x * Math.sin(a) + u.z * Math.cos(a));
				double tw = 0.5 + 0.5 * Math.sin(t * 0.15 + i);
				glow4(f.pos.add(u.scale(r * 0.95)), 0.08 + 0.1 * rnd.nextDouble(), alpha(i % 4 == 0 ? 0xB0A0FF : 0xFFFFFF, 0.4 + 0.6 * tw));
			}
		} else {
			sphere(f.pos, r * 1.01, (a, b, c, d, y) -> quad(a, 0x90000008, b, 0x90000008, c, 0x90000008, d, 0x90000008));
		}
		if (t < 16) glow(f.pos.add(0, 1, 0), f.size * grow, alpha(WHITE, 0.8 * (1 - t / 16)), alpha(f.color, 0), true);
	}

	/** Cheap star: a small diamond. */
	static void glow4(Vec3 at, double r, int color) {
		Vec3[] b = basis(facing(at));
		Vec3 u = b[0].scale(r), v = b[1].scale(r);
		lightQuad(at.add(u), alpha(color, 0), at.add(v), color, at.subtract(u), alpha(color, 0), at.subtract(v), color);
	}

	interface Tile { void add(Vec3 a, Vec3 b, Vec3 c, Vec3 d); }

	static void floor(Fx f, double r, Tile tile) {
		if (f.floor == null) return;
		// domains on top of one another: the newest shows
		double up = 0.03;
		var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
		Vec3 eye = cam.position();
		var ahead = cam.forwardVector();
		for (Fx o : ClientFx.ACTIVE.values()) if (o.floor != null && o.id < f.id) up += 0.02;
		for (int i = 0; i < f.single.length; i += 3) tile(f, r, tile, eye, ahead, f.single[i], f.single[i + 1] + up, f.single[i + 2], 1);
		for (int i = 0; i < f.square.length; i += 3) {
			int x = f.square[i], z = f.square[i + 2];
			double y = f.square[i + 1] + up, dx = x + 2 - eye.x, dz = z + 2 - eye.z;
			// far away nobody sees the tiles of a square
			if (dx * dx + dz * dz > 28 * 28) tile(f, r, tile, eye, ahead, x, y, z, 4);
			else for (int k = 0; k < 16; k++) tile(f, r, tile, eye, ahead, x + (k & 3), y, z + (k >> 2), 1);
		}
	}

	private static void tile(Fx f, double r, Tile tile, Vec3 eye, org.joml.Vector3fc ahead, double x, double y, double z, int n) {
		double dx = x + n / 2.0 - f.pos.x, dz = z + n / 2.0 - f.pos.z;
		if (dx * dx + dz * dz > r * r) return;
		// not what is behind the eye
		if ((x - eye.x) * ahead.x() + (y - eye.y) * ahead.y() + (z - eye.z) * ahead.z() < -2 - n) return;
		tile.add(new Vec3(x, y, z), new Vec3(x, y, z + n), new Vec3(x + n, y, z + n), new Vec3(x + n, y, z));
	}

	private static void domainShrine(Fx f, float t, double left, long flick) {
		double grow = out(t / 20), fade = Math.min(1, left / 10), r = f.size * grow;
		floor(f, r, (a, b, c, d) -> {
			double k = 0.5 + 0.12 * Math.sin(a.x * 1.7 + t * 0.08) + 0.12 * Math.sin(a.z * 1.3 - t * 0.06);
			int col = alpha(mix(0xFF2A0004, 0xFF7A0008, k), 0.72 * fade);
			quad(a, col, b, col, c, col, d, col);
		});
		ring(f.pos.add(0, 0.15, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * 0.97, r, alpha(f.color, 0), alpha(0xFF2030, fade), 64, true);

		// the shrine rises out of the ground behind its master
		Vec3 z = f.dir.normalize(), x = z.cross(new Vec3(0, 1, 0));
		Vec3 o = f.pos.add(z.scale(8)).add(0, -9 * (1 - out((t - 4) / 16)) - (left < 10 ? 10 - left : 0) * 0.9, 0);
		int bone = 0xFFD8CDB4, wood = 0xFF5A1612, dark = 0xFF2B0B0A, roof = 0xFF3A3038;
		box(o, x, z, -4, -1, -3, 4, 0.7, 3, dark);
		box(o, x, z, -3.4, 0.7, -2.5, 3.4, 1.1, 2.5, wood);
		for (int i = 0; i < 4; i++) {
			double px = i % 2 == 0 ? -2.8 : 2.8, pz = i < 2 ? -2 : 2;
			box(o, x, z, px - .3, 1.1, pz - .3, px + .3, 4.6, pz + .3, wood);
		}
		box(o, x, z, -2.2, 1.1, 0.2, 2.2, 4.4, 1.8, 0xFF120203);
		roof(o, x, z, 4.6, 4.9, 3.9, roof);
		box(o, x, z, -1.9, 6, -1.4, 1.9, 7.4, 1.4, wood);
		roof(o, x, z, 7.4, 3.3, 2.7, roof);
		for (int i = -2; i <= 2; i++) { // teeth of the gaping mouth
			Vec3 up = o.add(x.scale(i * 0.8)).add(z.scale(-0.05));
			spike(up.add(0, 4.4, 0), up.add(0, 3.3, 0), 0.24, bone, bone);
			spike(up.add(0, 1.1, 0), up.add(0, 2.1, 0), 0.24, bone, bone);
		}
		for (int i = 0; i < 10; i++) { // skulls and horns at the foot
			double a = i * 0.7 - 3.15;
			box(o, x, z, a - .28, 0.7 - (i % 2) * .3, -3.5 + (i % 3) * .15, a + .28, 1.2 - (i % 2) * .3, -2.95 + (i % 3) * .15, bone);
			box(o, x, z, a - .19, 0.92 - (i % 2) * .3, -3.53 + (i % 3) * .15, a - .05, 1.06 - (i % 2) * .3, -3.4 + (i % 3) * .15, 0xFF000000);
			box(o, x, z, a + .05, 0.92 - (i % 2) * .3, -3.53 + (i % 3) * .15, a + .19, 1.06 - (i % 2) * .3, -3.4 + (i % 3) * .15, 0xFF000000);
		}
		glow(o.add(0, 2.7, 0).subtract(z.scale(0.3)), 2.6, alpha(0xFF1020, 0.55 * fade), alpha(0xFF1020, 0), true);

		// cuts everywhere in the air
		if (t > 20 && left > 6) {
			RandomSource rnd = RandomSource.create(f.id * 31L + (long) (t / 2));
			double a = 1 - (t / 2) % 1;
			for (int i = 0; i < 16; i++) {
				double ang = rnd.nextDouble() * 6.283, d = 3 + rnd.nextDouble() * (r - 3);
				Vec3 m = f.pos.add(Math.cos(ang) * d, 0.3 + rnd.nextDouble() * 6, Math.sin(ang) * d), along = unit(rnd).scale(1.5 + rnd.nextDouble() * 3);
				ribbon(m.subtract(along), m.add(along), 0.07, 0.01, alpha(0x100000, a), alpha(0x100000, a), false);
				ribbon(m.subtract(along), m.add(along), 0.04, 0.01, alpha(WHITE, a), alpha(0xFF8080, a), true);
			}
		}
	}

	/** Pagoda roof: slopes with raised corners. */
	static void roof(Vec3 o, Vec3 x, Vec3 z, double y, double w, double d, int color) {
		Vec3[] low = new Vec3[4], high = new Vec3[4];
		int[][] s = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
		for (int i = 0; i < 4; i++) {
			low[i] = o.add(x.scale(s[i][0] * w)).add(z.scale(s[i][1] * d)).add(0, y + 0.45, 0);
			high[i] = o.add(x.scale(s[i][0] * w * 0.4)).add(z.scale(s[i][1] * d * 0.4)).add(0, y + 1.5, 0);
		}
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4, c = i % 2 == 0 ? color : mix(color, 0xFF000000, 0.3);
			Vec3 m = low[i].lerp(low[j], 0.5).add(0, -0.45, 0), hm = high[i].lerp(high[j], 0.5);
			quad(low[i], c, m, c, hm, c, high[i], c);
			quad(m, c, low[j], c, high[j], c, hm, c);
			quad(low[i], 0xFF1A1014, m, 0xFF1A1014, o.add(0, y, 0), 0xFF1A1014, o.add(0, y, 0), 0xFF1A1014);
			quad(m, 0xFF1A1014, low[j], 0xFF1A1014, o.add(0, y, 0), 0xFF1A1014, o.add(0, y, 0), 0xFF1A1014);
			spike(low[i], low[i].add(low[i].subtract(o).multiply(0.12, 0, 0.12)).add(0, 0.7, 0), 0.16, 0xFFD8CDB4, 0xFFFFF8E8);
		}
		quad(high[0], color, high[1], color, high[2], color, high[3], color);
	}
}
