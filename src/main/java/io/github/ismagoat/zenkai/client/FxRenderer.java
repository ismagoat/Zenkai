package io.github.ismagoat.zenkai.client;

import static io.github.ismagoat.zenkai.client.Draw.*;

import io.github.ismagoat.zenkai.FxKind;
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

	private static final int WHITE = 0xFFFFFFFF;
	private static final Set<FxKind> HELD = EnumSet.of(FxKind.HAND_CHARGE, FxKind.RED_CHARGE, FxKind.PURPLE_CHARGE, FxKind.KAME_CHARGE,
		FxKind.GENKI_CHARGE, FxKind.RASENGAN, FxKind.CHIDORI, FxKind.KATON_CHARGE, FxKind.CHARGE);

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

	/** In first person a big ball in the hand would hide everything. */
	private static double near(Entity owner, double r) {
		return ClientFx.firstPerson(owner) ? Math.min(0.26, r) : r;
	}

	private static double out(double t) {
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
			case HAND_CHARGE -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.RIGHT);
				double r = near(owner, 0.06 + 0.4 * k0);
				ball(h, r, c, 1);
				swirl(h, r * 2.6, t * 0.5, c, 4, 1);
				if (k0 > 0.97) sparks(h, r * 2.2, 5, 0.015, alpha(mix(c, WHITE, 0.6), 0.9), flick, true);
			} }
			case BLUE_ORB -> {
				double r = f.size * Math.min(1, t / 6) * (left < 5 ? left / 5 : 1);
				ball(f.pos, r, c, 1);
				over(() -> glow(f.pos, r * 0.45, 0xFF050A30, 0x00050A30, false));
				swirl(f.pos, r * 3.2, t * 0.35, c, 5, -1);
				sparks(f.pos, r * 1.6, 4, 0.05, alpha(0x9FC4FF, 0.9), flick, true);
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
					Vec3 along = unit(r).multiply(1, 0.6, 1).normalize().scale(len);
					over(() -> ribbon(f.pos.subtract(along), f.pos.add(along), 0.07 * a, 0.02, alpha(0x180004, a), alpha(0x180004, a), false));
					ribbon(f.pos.subtract(along), f.pos.add(along), 0.05 * a, 0.02, alpha(WHITE, a), alpha(c, a), true);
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
			case SSJ -> {
				aura(owner, pt, t, c, 0.65);
				if (owner instanceof LivingEntity l && !ClientFx.firstPerson(owner)) {
					hair(l, pt);
					if (flick % 9 < 3) sparks(owner.getPosition(pt).add(0, 1, 0), 0.9, 3, 0.025, alpha(0xA0E0FF, 0.9), flick, true);
				}
			}
			case KAME_CHARGE -> { if (owner != null) {
				Vec3 h = hand(owner, pt, Hand.HIP);
				double k = k0, r = 0.07 + 0.38 * k;
				ball(h, r * (1 + 0.08 * Math.sin(t)), c, 1);
				rays(h, r * 5, 8, c, 0.6, t);
				if (k > 0.97) sparks(h, 0.7, 4, 0.02, alpha(0xBFF0FF, 1), flick, true);
			} }
			case KAME_BEAM -> { if (owner != null) {
				Vec3 a = hand(owner, pt, Hand.FRONT), look = owner.getViewVector(pt), eye = owner.getEyePosition(pt);
				double len = Math.min(90, 6 * (t + 1));
				Vec3 b = mc.level.clip(new ClipContext(eye, eye.add(look.scale(len)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
				double w = f.size * Math.min(1, left / 8) * (1 + 0.06 * Math.sin(t * 2.3)), s = Math.min(0.35, w);
				Vec3 neck = a.lerp(b, Math.min(1, (ClientFx.firstPerson(owner) ? 7.0 : 3.0) / Math.max(3, a.distanceTo(b))));
				tube(a, neck, s, w * 0.8, alpha(c, 0.75), alpha(c, 0.75), 16, false);
				tube(neck, b, w * 0.8, w * 0.8, alpha(c, 0.75), alpha(c, 0.75), 16, false);
				tube(a, neck, s * 0.5, w * 0.45, alpha(WHITE, 0.9), alpha(WHITE, 0.9), 12, false);
				tube(neck, b, w * 0.45, w * 0.45, alpha(WHITE, 0.9), alpha(WHITE, 0.9), 12, false);
				ribbon(a, neck, s * 2, w * 2.2, alpha(c, 0.7), alpha(c, 0.7), true);
				ribbon(neck, b, w * 2.2, w * 2.2, alpha(c, 0.7), alpha(c, 0.7), true);
				if (!ClientFx.firstPerson(owner)) ball(a, s * 1.5, c, 1);
				ball(b, w * 1.7, c, 0.9);
				rays(b, w * 5, 10, c, 0.6, t);
				double run = (t * 2.5) % 5;
				for (double d = run; d < a.distanceTo(b); d += 5) {
					Vec3[] u = basis(look);
					ring(a.add(b.subtract(a).normalize().scale(d)), u[0], u[1], w * 0.85, w * 1.35, alpha(0xE0F8FF, 0.6), alpha(c, 0), 20, true);
				}
			} }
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
		}
	}

	// ---- composite drawings ----

	private static void swirl(Vec3 at, double r, double spin, int color, int arms, int dir) {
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

	private static void arc(Vec3 at, Vec3 u, Vec3 v, double r, double angle, double w, int color) {
		Vec3 p = at.add(u.scale(r));
		for (int i = 1; i <= 8; i++) {
			double a = angle * i / 8;
			Vec3 n = at.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			ribbon(p, n, w, w * (1 - i / 9.0), alpha(color, 1 - (i - 1) / 8.0), alpha(color, 1 - i / 8.0), true);
			p = n;
		}
	}

	private static void trail(Vec3 at, Vec3 dir, double len, double w, int color, double t) {
		Vec3 back = at.subtract(dir.normalize().scale(Math.min(len, 1 + t * dir.length())));
		ribbon(at, back, w, w * 0.1, alpha(color, 0.8), alpha(color, 0), true);
	}

	private static void rays(Vec3 at, double r, int n, int color, double a, double t) {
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

	private static void blackLightning(Vec3 at, double r, int n, double w, double a, long seed) {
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

	private static void dome(Vec3 at, double r, int low, int high) {
		sphere(at, r, (a, b, c, d, y) -> quad(a, mix(low, high, y), b, mix(low, high, y), c, mix(low, high, y), d, mix(low, high, y)));
	}

	private interface Patch { void add(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double height); }

	private static void sphere(Vec3 at, double r, Patch p) {
		int n = 32, m = 16;
		Vec3[][] v = new Vec3[m + 1][n + 1];
		for (int i = 0; i <= m; i++) for (int j = 0; j <= n; j++) {
			double e = Math.PI * (i / (double) m - 0.5), a = Math.PI * 2 * j / n;
			v[i][j] = at.add(Math.cos(e) * Math.cos(a) * r, Math.sin(e) * r, Math.cos(e) * Math.sin(a) * r);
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
	private static void glow4(Vec3 at, double r, int color) {
		Vec3[] b = basis(facing(at));
		Vec3 u = b[0].scale(r), v = b[1].scale(r);
		lightQuad(at.add(u), alpha(color, 0), at.add(v), color, at.subtract(u), alpha(color, 0), at.subtract(v), color);
	}

	private interface Tile { void add(Vec3 a, Vec3 b, Vec3 c, Vec3 d); }

	private static void floor(Fx f, double r, Tile tile) {
		if (f.floor == null) return;
		for (int i = 0; i < f.floor.length; i += 3) {
			double x = f.floor[i], y = f.floor[i + 1] + 0.03, z = f.floor[i + 2], dx = x + 0.5 - f.pos.x, dz = z + 0.5 - f.pos.z;
			if (dx * dx + dz * dz > r * r) continue;
			tile.add(new Vec3(x, y, z), new Vec3(x, y, z + 1), new Vec3(x + 1, y, z + 1), new Vec3(x + 1, y, z));
		}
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
	private static void roof(Vec3 o, Vec3 x, Vec3 z, double y, double w, double d, int color) {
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
