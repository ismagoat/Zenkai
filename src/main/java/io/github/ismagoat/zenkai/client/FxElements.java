package io.github.ismagoat.zenkai.client;

import static io.github.ismagoat.zenkai.client.Draw.*;
import static io.github.ismagoat.zenkai.client.FxArts.X;
import static io.github.ismagoat.zenkai.client.FxArts.Z;

import io.github.ismagoat.zenkai.Shapes;
import io.github.ismagoat.zenkai.client.ClientFx.Fx;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** What the elements look like. */
final class FxElements {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int[] ROCKS = {0xFF6B5138, 0xFF7E634A, 0xFF58452F, 0xFF6F6A64, 0xFF827C74, 0xFF4F5A34};

	private FxElements() {}

	static void draw(Fx f, Entity owner, float t, float pt, double left, double stage, long flick) {
		int c = f.color;
		Vec3 at = f.pos.add(f.dir.scale(t));
		double k = Math.min(1, stage);
		switch (f.kind) {
			case SUN_CHARGE -> { if (owner != null) {
				double r = Shapes.genki((float) k);
				sun(owner.getPosition(pt).add(0, 3.2 + r, 0), r, t, f.id);
			} }
			case SUN -> sun(at, f.size, t, f.id);
			case KIRIN_CHARGE -> { if (owner != null) storm(owner.getPosition(pt).add(0, 20, 0), 6 + 16 * k, k, t, f.id, flick); }
			case KIRIN -> kirin(f, t, left, flick);
			case WAVE -> wave(f, at, t, left);
			case PRISON -> { if (owner != null) prison(owner.getPosition(pt).add(0, owner.getBbHeight() / 2, 0), f.size * Math.min(1, t / 5) * Math.min(1, left / 4), c, t, f.id); }
			case SHURIKEN_CHARGE -> { if (owner != null) {
				boolean first = ClientFx.firstPerson(owner);
				Vec3 h = owner.getEyePosition(pt).add(0, first ? 1.5 : 1.1 + 0.4 * k, 0).add(first ? owner.getViewVector(pt).scale(1.6) : Vec3.ZERO);
				shuriken(h, 0.2 + 0.9 * k, c, t);
			} }
			case SHURIKEN -> shuriken(at, f.size, c, t);
			case VORTEX -> vortex(f, t, left);
			case SPIKE -> {
				double up = Math.min(1, t / 3) * Math.min(1, left / 8);
				RandomSource r = RandomSource.create(f.id * 53L);
				int dark = mix(c, 0xFF000000, 0.45), light = mix(c, WHITE, 0.25);
				for (int i = 0; i < 4; i++) {
					double s = f.size * (i == 0 ? 1 : 0.35 + 0.3 * r.nextDouble()) * up;
					Vec3 o = i == 0 ? f.pos : f.pos.add((r.nextDouble() - 0.5) * 1.1, 0, (r.nextDouble() - 0.5) * 1.1);
					Vec3 d = f.side.add((r.nextDouble() - 0.5) * 0.5 * i, 0, (r.nextDouble() - 0.5) * 0.5 * i).normalize();
					spike(o.add(0, -0.2, 0), o.add(d.scale(s)), 0.16 * f.size * (i == 0 ? 1 : 0.6), dark, light);
				}
			}
			case QUAKE -> {
				double r = f.size * FxRenderer.out(t / 14), a = Math.min(1, left / 12);
				RandomSource rnd = RandomSource.create(f.id * 17L);
				for (int i = 0; i < 12; i++) {
					double ang = Math.PI * 2 * (i + rnd.nextDouble() * 0.6) / 12;
					Vec3 p = f.pos.add(0, 0.05, 0);
					for (int j = 1; j <= 9; j++) {
						double d = f.size * j / 9;
						ang += (rnd.nextDouble() - 0.5) * 0.35;
						if (d > r) break;
						Vec3 q = f.pos.add(Math.cos(ang) * d, 0.05, Math.sin(ang) * d);
						crack(p, q, 0.22 * (1 - j / 10.0) + 0.03, a);
						p = q;
					}
				}
				double w = 1 - Math.min(1, t / 16);
				ring(f.pos.add(0, 0.1, 0), X, Z, r * 0.85, r, alpha(c, 0), alpha(c, 0.8 * w), 40, true);
				ring(f.pos.add(0, 0.1, 0), X, Z, r, r * 1.05, alpha(c, 0.8 * w), alpha(c, 0), 40, true);
			}
			case CHIBAKU -> chibaku(f, at, t, left, flick);
			default -> { }
		}
	}

	private static void crack(Vec3 a, Vec3 b, double w, double al) {
		Vec3 side = b.subtract(a).cross(new Vec3(0, 1, 0));
		if (side.lengthSqr() < 1e-8) return;
		side = side.normalize().scale(w);
		int in = alpha(0x120A05, 0.95 * al);
		quad(a.subtract(side), in, a.add(side), in, b.add(side.scale(0.8)), in, b.subtract(side.scale(0.8)), in);
	}

	/** A white heart, a boiling edge, and loops of fire that rise from it. */
	private static void sun(Vec3 at, double r, float t, int id) {
		glow(at, r, 0xFFFFF6C0, 0xFFFF8A10, false);
		glow(at, r * 0.8, alpha(WHITE, 0.9), alpha(0xFFE060, 0), true);
		glow(at, r * 2.8, alpha(0xFF7A10, 0.75), alpha(0xFF3000, 0), true);
		Vec3[] b = basis(facing(at));
		int n = 28;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n + t * 0.02, h = 0.12 + 0.16 * (0.5 + 0.5 * Math.sin(t * 0.35 + i * 2.4)) + 0.1 * (0.5 + 0.5 * Math.sin(t * 0.21 + i * 5.1));
			Vec3 d = b[0].scale(Math.cos(a)).add(b[1].scale(Math.sin(a))), bend = b[0].scale(-Math.sin(a)).add(b[1].scale(Math.cos(a)));
			ribbon(at.add(d.scale(r * 0.93)), at.add(d.scale(r * (1 + h))).add(bend.scale(r * 0.1)), r * 0.13, r * 0.01, alpha(0xFFB030, 0.9), alpha(0xFF4A00, 0), true);
		}
		for (int i = 0; i < 5; i++) {
			double a = i * 1.26 + id + t * 0.015, w = 0.28, up = 0.45 + 0.12 * Math.sin(t * 0.13 + i);
			Vec3 p = null;
			for (int j = 0; j <= 8; j++) {
				double q = j / 8.0, ang = a + (q - 0.5) * w * 2, d = r * (0.97 + up * Math.sin(q * Math.PI));
				Vec3 v = at.add(b[0].scale(Math.cos(ang) * d)).add(b[1].scale(Math.sin(ang) * d));
				if (p != null) ribbon(p, v, r * 0.045, r * 0.045, alpha(0xFFC050, 0.9), alpha(0xFFC050, 0.9), true);
				p = v;
			}
		}
	}

	/** Black clouds that turn, lit from inside. */
	private static void storm(Vec3 at, double r, double k, float t, int id, long flick) {
		RandomSource rnd = RandomSource.create(id * 13L);
		RandomSource now = RandomSource.create(flick / 2);
		int lit = now.nextInt(6);
		for (int i = 0; i < 46; i++) {
			double d = r * Math.sqrt((i + 0.5) / 46), a = i * 2.4 + t * 0.012 * (1.6 - d / r);
			Vec3 o = at.add(Math.cos(a) * d, 1.6 * rnd.nextDouble() - 1.2 * (1 - d / r), Math.sin(a) * d);
			int col = i % 6 == lit ? 0xFF7088B8 : mix(0xFF1A1E2A, 0xFF343A4C, rnd.nextDouble());
			double s = 3 + 2.2 * rnd.nextDouble();
			ring(o, X, Z, 0, s, alpha(col, 0.8 * k), alpha(col, 0), 12, false);
			ring(o.add(0, -0.5, 0), X, Z, 0, s * 0.7, alpha(mix(col, 0xFF000000, 0.3), 0.7 * k), alpha(col, 0), 10, false);
		}
		for (int i = 0; i < 1 + 4 * k; i++) {
			double a = now.nextDouble() * 6.283, d = r * 0.8 * now.nextDouble();
			Vec3 o = at.add(Math.cos(a) * d, -0.8, Math.sin(a) * d);
			bolt(o, o.add((now.nextDouble() - 0.5) * 7, -1.5 - 3 * now.nextDouble(), (now.nextDouble() - 0.5) * 7), 1.4, 0.1, alpha(0xBFE0FF, 0.95), now, true);
		}
	}

	/** Falls from the clouds in nine ticks, head first, and burns out. */
	private static void kirin(Fx f, float t, double left, long flick) {
		double k = Math.min(1, t / 9), a = Math.min(1, left / 14), high = 42;
		k *= k;
		Vec3 top = f.pos.add(0, high, 0);
		storm(top, 14 + 3 * f.size, a, t, f.id, flick);
		int n = 40;
		double w = 0.45 * f.size;
		Vec3 p = null, head = f.pos, before = f.pos.add(0, 1, 0);
		RandomSource rnd = RandomSource.create(flick);
		for (int i = 0; i <= n * k; i++) {
			double q = i / (double) n, bend = f.size * 1.5 * Math.sin(q * Math.PI);
			Vec3 v = top.add(Math.sin(q * 11 + t * 0.5) * bend, -high * q, Math.cos(q * 9 + t * 0.4) * bend);
			if (p != null) {
				double thick = w * (0.35 + 0.65 * q);
				ribbon(p, v, thick * 2.6, thick * 2.6, alpha(f.color, 0.55 * a), alpha(f.color, 0.55 * a), true);
				ribbon(p, v, thick, thick, alpha(WHITE, a), alpha(WHITE, a), true);
				// a mane of sparks along the back
				if (i % 2 == 0) bolt(v, v.add(unit(rnd).scale(2.2 * f.size * (0.5 + q))), 0.8, 0.06, alpha(f.color, 0.9 * a), rnd, true);
			}
			before = p == null ? v.add(0, 1, 0) : p;
			p = head = v;
		}
		Vec3 dir = head.subtract(before);
		if (dir.lengthSqr() < 1e-6) return;
		dir = dir.normalize();
		Vec3 side = basis(dir)[0];
		double s = f.size;
		glow(head, s * 1.5, alpha(WHITE, a), alpha(f.color, 0), true);
		// muzzle, horns, and two eyes
		for (int i = -1; i <= 1; i += 2) {
			ribbon(head.add(side.scale(0.35 * s * i)), head.add(dir.scale(1.7 * s)).add(side.scale(0.55 * s * i)), 0.35 * s, 0.04, alpha(WHITE, a), alpha(f.color, a), true);
			ribbon(head.add(side.scale(0.4 * s * i)), head.add(dir.scale(-1.6 * s)).add(side.scale(1.5 * s * i)), 0.25 * s, 0.03, alpha(f.color, a), alpha(f.color, 0.4 * a), true);
			Vec3 eye = head.add(dir.scale(0.4 * s)).add(side.scale(0.4 * s * i));
			over(() -> glow(eye, 0.22 * s, alpha(0x201008, a), alpha(0x201008, 0), false));
		}
		if (k >= 1) for (int i = 0; i < 9; i++) {
			double ang = rnd.nextDouble() * 6.283, d = 4 * s * (0.5 + rnd.nextDouble());
			bolt(f.pos.add(0, 0.3, 0), f.pos.add(Math.cos(ang) * d, 0.2, Math.sin(ang) * d), 1.1, 0.1, alpha(f.color, a), rnd, true);
		}
	}

	/** size = half its width, side.x = its height. */
	private static void wave(Fx f, Vec3 at, float t, double left) {
		Vec3 dir = f.dir.normalize(), side = dir.cross(new Vec3(0, 1, 0));
		double h = f.side.x * Math.min(1, t / 5) * Math.min(1, left / 6);
		if (h < 0.05) return;
		int n = (int) Mth.clamp(f.size * 2.2, 8, 34);
		// from the foot in front, up to the crest that curls over, and down the back
		double[][] shape = {{0.1, 0}, {-0.18, 0.3}, {-0.22, 0.62}, {0, 0.9}, {0.32, 0.98}, {0.55, 0.8}, {0.3, 1.04}, {-0.1, 1.02}, {-0.6, 0.72}, {-1.2, 0.34}, {-1.9, 0}};
		int deep = mix(f.color, 0xFF04204A, 0.45), foam = 0xFFEAF6FF;
		int[] colors = {alpha(deep, 0.75), alpha(deep, 0.8), alpha(f.color, 0.8), alpha(mix(f.color, WHITE, 0.35), 0.85), alpha(foam, 0.95), alpha(foam, 0.95), alpha(foam, 0.95),
			alpha(mix(f.color, WHITE, 0.5), 0.85), alpha(f.color, 0.75), alpha(deep, 0.6), alpha(deep, 0)};
		Vec3[] old = null;
		for (int i = 0; i <= n; i++) {
			double u = i / (double) n * 2 - 1, edge = Math.sqrt(Math.max(0, 1 - u * u * u * u)), hh = h * edge * (1 + 0.1 * Math.sin(i * 1.7 + t * 0.45) + 0.06 * Math.sin(i * 0.6 - t * 0.3));
			Vec3 o = at.add(side.scale(u * f.size)).add(dir.scale(0.5 * h * (edge - 1)));
			Vec3[] row = new Vec3[shape.length];
			for (int j = 0; j < shape.length; j++) row[j] = o.add(dir.scale(shape[j][0] * hh)).add(0, shape[j][1] * hh, 0);
			if (old != null) for (int j = 1; j < row.length; j++) quad(old[j - 1], colors[j - 1], row[j - 1], colors[j - 1], row[j], colors[j], old[j], colors[j]);
			if (i % 2 == 0) {
				glow(row[5], 0.22 * hh + 0.1, alpha(foam, 0.8), alpha(foam, 0), false);
				glow(row[0].add(0, 0.1, 0), 0.2 * hh + 0.1, alpha(foam, 0.7), alpha(foam, 0), false);
			}
			old = row;
		}
	}

	private static void prison(Vec3 at, double r, int c, float t, int id) {
		if (r < 0.05) return;
		glow(at, r, alpha(c, 0.22), alpha(mix(c, 0xFF10408A, 0.4), 0.62), false);
		glow(at.add(facing(at).scale(r * 0.5)).add(0, r * 0.45, 0), r * 0.35, alpha(WHITE, 0.5), alpha(WHITE, 0), true);
		for (int i = 0; i < 3; i++) {
			double a = t * 0.05 + i * 2.1;
			Vec3 u = new Vec3(Math.cos(a), 0.4 * Math.sin(a * 0.7), Math.sin(a)).normalize(), v = u.cross(new Vec3(0.3, 1, 0.2)).normalize();
			ring(at, u, v, r * 0.97, r * 1.02, alpha(0xD8F0FF, 0.5), alpha(c, 0), 30, true);
		}
		RandomSource rnd = RandomSource.create(id);
		for (int i = 0; i < 12; i++) {
			double q = (t * (0.012 + 0.012 * rnd.nextDouble()) + rnd.nextDouble()) % 1, a = rnd.nextDouble() * 6.283, d = r * 0.65 * rnd.nextDouble();
			glow(at.add(Math.cos(a) * d, r * (1.5 * q - 0.75), Math.sin(a) * d), 0.05 + 0.04 * rnd.nextDouble(), alpha(WHITE, 0.8), alpha(0xD8F0FF, 0.2), false);
		}
	}

	/** A ball with four blades that turn so fast that they make a disc. */
	private static void shuriken(Vec3 at, double r, int c, float t) {
		ring(at, X, Z, r * 0.4, r * 2.2, alpha(c, 0.4), alpha(c, 0.02), 32, true);
		ring(at, X, Z, r * 2.1, r * 2.25, alpha(WHITE, 0.7), alpha(c, 0), 32, true);
		for (int i = 0; i < 4; i++) {
			double a = t * 1.1 + i * Math.PI / 2;
			Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a)), e = new Vec3(-Math.sin(a), 0, Math.cos(a));
			Vec3 tip = at.add(d.scale(r * 2.7)).add(e.scale(-r * 0.7));
			quad(at.add(e.scale(r * 0.45)), alpha(WHITE, 0.95), at.add(d.scale(r * 1.5)).add(e.scale(r * 0.3)), alpha(c, 0.9), tip, alpha(WHITE, 0.95), at.add(d.scale(r * 1.1)).add(e.scale(-r * 0.4)), alpha(c, 0.9));
			lightQuad(at, alpha(WHITE, 0.6), at.add(d.scale(r * 1.8)).add(e.scale(r * 0.5)), alpha(c, 0), tip, alpha(WHITE, 0.7), at.add(d.scale(r * 1.2)).add(e.scale(-r * 0.8)), alpha(c, 0));
		}
		ball(at, r * 0.5, c, 1);
		FxRenderer.swirl(at, r * 0.9, t * 0.9, WHITE, 4, 1);
	}

	private static void vortex(Fx f, float t, double left) {
		double r = f.size * FxRenderer.out(t / 8), a = Math.min(1, left / 8);
		glow(f.pos, r, alpha(f.color, 0.12 * a), alpha(f.color, 0.5 * a), false);
		glow(f.pos, r * 1.25, alpha(WHITE, 0.35 * a), alpha(f.color, 0), true);
		RandomSource rnd = RandomSource.create(f.id * 7L);
		for (int i = 0; i < 46; i++) {
			// each cut follows its own circle on a sphere
			Vec3 axis = unit(rnd);
			Vec3[] b = basis(axis);
			double d = r * (0.35 + 0.65 * Math.sqrt(rnd.nextDouble())), from = t * (0.35 + 0.35 * rnd.nextDouble()) + rnd.nextDouble() * 6.283, lift = (rnd.nextDouble() - 0.5) * d;
			double flat = Math.sqrt(Math.max(0.05, d * d - lift * lift));
			Vec3 p = null;
			for (int j = 0; j <= 6; j++) {
				double ang = from + j * 0.17;
				Vec3 v = f.pos.add(axis.scale(lift)).add(b[0].scale(Math.cos(ang) * flat)).add(b[1].scale(Math.sin(ang) * flat));
				if (p != null) ribbon(p, v, 0.02 * r * j / 6, 0.02 * r * (j + 1) / 6, alpha(i % 3 == 0 ? WHITE : f.color, 0.9 * a * j / 6), alpha(i % 3 == 0 ? WHITE : f.color, 0.9 * a * (j + 1) / 6), true);
				p = v;
			}
		}
		ball(f.pos, 0.12 * r, f.color, a);
	}

	/** size = the rock once complete, side.x = how high it hangs. With a speed, it is complete and falls. */
	private static void chibaku(Fx f, Vec3 at, float t, double left, long flick) {
		boolean falls = f.dir.lengthSqr() > 0;
		double k = falls ? 1 : Math.min(1, t / (f.duration * 0.85));
		RandomSource rnd = RandomSource.create(falls ? 99 : f.id);
		double core = Math.min(1, t / 6) * (0.5 + 0.12 * f.size);
		if (!falls) {
			glow(at, core * 4, alpha(f.color, 0.8), alpha(f.color, 0), true);
			FxRenderer.swirl(at, core * 5, t * 0.35, f.color, 6, -1);
			over(() -> glow(at, core, 0xFF050008, alpha(0x050008, 0.9), false));
			sparks(at, core * 1.6, 5, 0.05, alpha(0xC8A0F0, 0.9), flick, true);
		}
		int n = 90;
		for (int i = 0; i < n; i++) {
			// rocks spread evenly over a sphere, the first ones closest to the heart
			double y = 1 - 2 * (i + 0.5) / n, h = Math.sqrt(1 - y * y), a = i * 2.39996, born = rnd.nextDouble() * 0.85, s = f.size * (0.2 + 0.16 * rnd.nextDouble()), turn = rnd.nextDouble() * 6.283;
			int col = ROCKS[rnd.nextInt(ROCKS.length)];
			double rise = Mth.clamp((k - born) / 0.15, 0, 1);
			if (rise <= 0) continue;
			Vec3 place = at.add(new Vec3(Math.cos(a) * h, y, Math.sin(a) * h).scale(f.size * 0.82));
			if (rise < 1) {
				double q = rise * rise, d = f.size * (1.2 + 1.6 * rnd.nextDouble());
				place = at.add(Math.cos(a + 4 * q) * d, -f.side.x, Math.sin(a + 4 * q) * d).lerp(place, q);
			}
			double spin = turn + (rise < 1 ? t * 0.2 : 0);
			Vec3 x = new Vec3(Math.cos(spin), 0, Math.sin(spin)), z = new Vec3(-Math.sin(spin), 0, Math.cos(spin));
			box(place, x, z, -s, -s, -s, s, s, s, col);
		}
		if (falls) FxRenderer.trail(at, f.dir, 5, f.size, 0xFF9A6A3C, t);
	}
}
