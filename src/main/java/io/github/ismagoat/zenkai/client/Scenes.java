package io.github.ismagoat.zenkai.client;

import static io.github.ismagoat.zenkai.client.Draw.*;
import static io.github.ismagoat.zenkai.client.FxArts.*;
import static io.github.ismagoat.zenkai.client.FxRenderer.*;

import io.github.ismagoat.zenkai.client.ClientFx.Fx;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Scenery of the domains, apart from the infinite void and the shrine. */
final class Scenes {
	private Scenes() {}

	static void draw(Fx f, float t, double left, long flick) {
		double grow = out(t / 16), fade = Math.min(1, left / 8), r = f.size * grow;
		switch (f.kind) {
			case DOMAIN_BLOOD -> sea(f, t, r, grow, fade);
			case DOMAIN_SHADOWS -> shadows(f, t, r, grow, fade);
			case DOMAIN_CATACLYSM -> cataclysm(f, t, r, fade, flick);
			case DOMAIN_PALACE -> palace(f, t, r, grow, fade);
			case DOMAIN_COURT -> court(f, t, r, grow, fade);
			case DOMAIN_STAIRS -> stairs(f, t, r, grow, fade);
			case DOMAIN_MATRIX -> matrix(f, t, r, fade);
			default -> { }
		}
		if (t < 16) glow(f.pos.add(0, 1, 0), r, alpha(WHITE, 0.7 * (1 - t / 16)), alpha(f.color, 0), true);
	}

	/** low = around the horizon, high = overhead. */
	private static void sky(Fx f, double r, int low, int high, double a) {
		sphere(f.pos, r, (p, q, u, v, y) -> {
			int c = alpha(mix(low, high, y), a);
			quad(p, c, q, c, u, c, v, c);
		});
	}

	private interface Paint { int at(double x, double z); }

	private static void ground(Fx f, double r, Paint paint) {
		floor(f, r, (a, b, c, d) -> {
			int col = paint.at(a.x, a.z);
			quad(a, col, b, col, c, col, d, col);
		});
	}

	/** A spot of the ground chosen at random, at least min away from the middle; null if there is none. */
	private static Vec3 spot(Fx f, RandomSource rnd, double min, double max) {
		if (f.floor == null || f.floor.length == 0) return null;
		for (int i = 0; i < 12; i++) {
			int k = rnd.nextInt(f.floor.length / 3) * 3;
			Vec3 v = new Vec3(f.floor[k] + 0.5, f.floor[k + 1], f.floor[k + 2] + 0.5);
			double d = v.distanceTo(f.pos);
			if (d > min && d < max) return v;
		}
		return null;
	}

	private static Vec3 turn(double a) {
		return new Vec3(Math.cos(a), 0, Math.sin(a));
	}

	private static Vec3 across(Vec3 z) {
		return z.cross(new Vec3(0, 1, 0));
	}

	private static void sea(Fx f, float t, double r, double grow, double fade) {
		sky(f, r, 0xFF6A0410, 0xFF120004, 0.97 * fade);
		ground(f, r, (x, z) -> alpha(mix(0xFF4A0008, 0xFFB00A1C, 0.5 + 0.28 * Math.sin(x * 0.9 + t * 0.06) + 0.22 * Math.sin(z * 1.3 - t * 0.05)), 0.95 * fade));
		// slow rings on the surface
		for (int i = 0; i < 7; i++) {
			double a = i * 2.4, d = r * (0.2 + 0.1 * i), k = (t * 0.015 + i * 0.37) % 1;
			ring(f.pos.add(Math.cos(a) * d, 0.12, Math.sin(a) * d), X, Z, 2.6 * k, 2.6 * k + 0.12, alpha(0xFF6070, 0.8 * (1 - k) * fade), alpha(0xFF6070, 0), 30, true);
		}
		// the moon, and its light on the water
		Vec3 dir = f.dir.lengthSqr() < 1e-4 ? X : f.dir.normalize(), moon = f.pos.add(dir.scale(r * 0.72)).add(0, r * 0.5, 0);
		glow(moon, r * 0.42, alpha(0xFF2030, 0.5 * fade), alpha(0xFF1020, 0), true);
		glow(moon, r * 0.16, alpha(0xFFC0B8, fade), alpha(0xE83040, fade), false);
		for (int i = 0; i < 9; i++) {
			double k = i / 9.0, wide = (0.5 + 2.2 * k) * (0.8 + 0.2 * Math.sin(t * 0.15 + i));
			Vec3 m = f.pos.add(dir.scale(r * (0.85 - 0.75 * k))).add(0, 0.13, 0), x = across(dir).scale(wide);
			ribbon(m.subtract(x), m.add(x), 0.05, 0.05, alpha(0xFF8088, 0.7 * fade), alpha(0xFF8088, 0.7 * fade), true);
		}
		RandomSource rnd = RandomSource.create(f.id);
		// what sank here: blades and bones
		for (int i = 0; i < 26; i++) {
			Vec3 p = spot(f, rnd, 4, r - 1);
			double lean = (rnd.nextDouble() - 0.5) * 0.9, tall = 1 + rnd.nextDouble() * 1.6, a = rnd.nextDouble() * 6.283;
			if (p == null) continue;
			Vec3 tip = p.add(Math.cos(a) * lean, tall * grow, Math.sin(a) * lean);
			spike(p.add(0, -0.2, 0), tip, i % 3 == 0 ? 0.13 : 0.07, alpha(i % 3 == 0 ? 0xD8C8B0 : 0x3A3A44, fade), alpha(i % 3 == 0 ? 0xF0E4D0 : 0x9090A0, fade));
		}
		// drops that rise instead of falling
		for (int i = 0; i < 40; i++) {
			double a = i * 2.39996, d = r * Math.sqrt((i + 0.5) / 40) * 0.92, k = (t * 0.008 + i * 0.21) % 1;
			glow(f.pos.add(Math.cos(a) * d, 0.3 + k * r * 0.55, Math.sin(a) * d), 0.13, alpha(0xFF3040, (1 - k) * fade), alpha(0x800010, 0.6 * (1 - k) * fade), false);
		}
	}

	private static void shadows(Fx f, float t, double r, double grow, double fade) {
		// no barrier: only a sky, far above and around
		sky(f, r * 2.6, 0xFFB80A18, 0xFF3A0008, 0.96 * fade);
		ground(f, r, (x, z) -> alpha(mix(0xFF020103, 0xFF14060E, 0.5 + 0.5 * Math.sin(x * 0.8 + t * 0.05) * Math.sin(z * 0.9 - t * 0.04)), 0.94 * fade));
		ring(f.pos.add(0, 0.12, 0), X, Z, r * 0.95, r, alpha(0xFF1020, 0), alpha(0xFF1020, 0.8 * fade), 64, true);
		for (int i = 0; i < 3; i++) {
			double k = (t * 0.012 + i / 3.0) % 1;
			ring(f.pos.add(0, 0.1, 0), X, Z, r * k, r * k + 0.25, alpha(0x8A2040, 0.5 * (1 - k) * fade), alpha(0x8A2040, 0), 48, true);
		}
		RandomSource rnd = RandomSource.create(f.id);
		for (int i = 0; i < 46; i++) {
			Vec3 p = spot(f, rnd, 4, r);
			double phase = rnd.nextDouble() * 6.283, tall = 0.8 + rnd.nextDouble() * 2.2;
			if (p == null) continue;
			// arms of darkness reaching up
			double k = tall * grow * (0.55 + 0.45 * Math.sin(t * 0.06 + phase));
			Vec3 m = p.add(Math.sin(t * 0.07 + phase) * 0.2, k * 0.6, Math.cos(t * 0.05 + phase) * 0.2), tip = p.add(Math.sin(t * 0.07 + phase) * 0.6, k, Math.cos(t * 0.05 + phase) * 0.6);
			ribbon(p, m, 0.35, 0.22, alpha(0x040206, fade), alpha(0x040206, fade), false);
			ribbon(m, tip, 0.22, 0.02, alpha(0x040206, fade), alpha(0x200814, fade), false);
		}
		Vec3 sun = f.pos.add(f.dir.normalize().scale(r * 1.9)).add(0, r * 1.1, 0);
		glow(sun, 14, alpha(0xFF3020, 0.6 * fade), alpha(0xFF1010, 0), true);
		over(() -> glow(sun, 5, alpha(0x080104, fade), alpha(0x080104, fade), false));
		// eyes in the dark, all around
		for (int i = 0; i < 44; i++) {
			double a = i * 2.39996, d = r * (0.8 + 0.18 * ((i * 5) % 11) / 11), y = 0.8 + (i * 7 % 13) / 13.0 * 4;
			if (Math.sin(t * 0.08 + i * 1.7) > 0.93) continue;
			Vec3 m = f.pos.add(Math.cos(a) * d, y, Math.sin(a) * d), s = basis(facing(m))[0].scale(0.3);
			for (int k = -1; k <= 1; k += 2) glow(m.add(s.scale(k)), 0.27, alpha(0xFFE0A0, fade), alpha(0xFF1020, 0), true);
		}
	}

	private static void cataclysm(Fx f, float t, double r, double fade, long flick) {
		sky(f, r, 0xFF1C1250, 0xFF05030F, fade);
		ground(f, r, (x, z) -> {
			double a = (Math.atan2(z - f.pos.z, x - f.pos.x) / 6.2832 + 1 + t * 0.002) % 1 * 5;
			int i = (int) a % 5;
			return alpha(mix(mix(ELEMENTS[i], ELEMENTS[(i + 1) % 5], a % 1), 0xFF080414, 0.72), 0.85 * fade);
		});
		// veils of light between the five elements
		for (int i = 0; i < 5; i++) {
			double a = t * 0.012 + Math.PI * 2 * i / 5;
			Vec3 e = f.pos.add(turn(a).scale(r * 0.68)).add(0, 5 + Math.sin(t * 0.05 + i * 2), 0);
			int c = ELEMENTS[i];
			ball(e, 1.15, c, fade);
			rays(e, 4, 9, c, 0.35 * fade, t);
			sparks(e, 1.9, 3, 0.03, alpha(mix(c, WHITE, 0.5), 0.9 * fade), flick + i, true);
			tube(new Vec3(e.x, f.pos.y, e.z), e, 0.5, 0.2, alpha(c, 0.4 * fade), alpha(c, 0.15 * fade), 14, true);
			Vec3 p = null;
			for (int k = 0; k <= 16; k++) {
				double q = a + k * 0.07854;
				Vec3 n = f.pos.add(turn(q).scale(r * 0.86)).add(0, 5 + 2.5 * Math.sin(q * 3 + t * 0.04), 0);
				if (p != null) {
					Vec3 up = new Vec3(0, 5, 0);
					int c0 = alpha(mix(c, ELEMENTS[(i + 1) % 5], (k - 1) / 16.0), 0.34 * fade), c1 = alpha(mix(c, ELEMENTS[(i + 1) % 5], k / 16.0), 0.34 * fade);
					lightQuad(p, c0, n, c1, n.add(up), alpha(c1, 0), p.add(up), alpha(c0, 0));
				}
				p = n;
			}
		}
		Vec3 g = f.pos.add(0, 0.12, 0);
		star(g, r * 0.68, t * 0.012, 5, 0.06, alpha(WHITE, 0.75 * fade));
		ring(g, X, Z, r * 0.68, r * 0.7, alpha(WHITE, 0.8 * fade), alpha(WHITE, 0), 56, true);
		ring(g, X, Z, 2, 2.1, alpha(WHITE, 0.8 * fade), alpha(WHITE, 0), 32, true);
	}

	private static void palace(Fx f, float t, double r, double grow, double fade) {
		sphere(f.pos, r, (a, b, c, d, y) -> portalQuad(a, b, c, d));
		floor(f, r, (a, b, c, d) -> portalQuad(a, b, c, d));
		RandomSource rnd = RandomSource.create(f.id);
		for (int i = 0; i < 90; i++) {
			Vec3 u = unit(rnd);
			glow4(f.pos.add(new Vec3(u.x, Math.abs(u.y), u.z).scale(r * 0.94)), 0.07 + 0.08 * rnd.nextDouble(), alpha(i % 3 == 0 ? 0xE0A0FF : 0xFFFFFF, (0.4 + 0.6 * Math.abs(Math.sin(t * 0.08 + i))) * fade));
		}
		// the little palace: the only thing left standing
		Vec3 z = f.dir.normalize(), x = across(z), o = f.pos.add(0, -7 * (1 - grow), 0);
		int stone = alpha(0xDDE0A5, fade), brick = alpha(0xC9CC92, fade), pur = alpha(0xA97CA9, fade), deep = alpha(0x7C557C, fade);
		for (int i = -3; i <= 3; i++) for (int k = -3; k <= 3; k++) box(o, x, z, i - .5, -0.35, k - .5, i + .5, 0.05, k + .5, (i + k & 1) == 0 ? stone : brick);
		for (int i = 0; i < 3; i++) box(o, x, z, -3 + i, -0.7 - i * 0.6, -3 + i, 3 - i, -0.35 - i * 0.6, 3 - i, brick);
		for (int i = 0; i < 4; i++) {
			double px = i % 2 == 0 ? -3 : 3, pz = i < 2 ? -3 : 3;
			box(o, x, z, px - .45, 0.05, pz - .45, px + .45, 0.4, pz + .45, deep);
			box(o, x, z, px - .3, 0.4, pz - .3, px + .3, 4.6, pz + .3, pur);
			box(o, x, z, px - .45, 4.6, pz - .45, px + .45, 5, pz + .45, deep);
			Vec3 lamp = o.add(x.scale(px * 0.8)).add(z.scale(pz * 0.8)).add(0, 4.2, 0);
			ribbon(lamp.add(0, -0.4, 0), lamp.add(0, 0.4, 0), 0.06, 0.06, alpha(WHITE, fade), alpha(WHITE, fade), true);
			glow(lamp, 0.9, alpha(0xF0D0FF, 0.7 * fade), alpha(0xD090FF, 0), true);
		}
		box(o, x, z, -3.8, 5, -3.8, 3.8, 5.4, 3.8, pur);
		box(o, x, z, -2.8, 5.4, -2.8, 2.8, 6, 2.8, deep);
		box(o, x, z, -1.7, 6, -1.7, 1.7, 6.8, 1.7, pur);
		spike(o.add(0, 6.8, 0), o.add(0, 10, 0), 0.6, deep, stone);
		// islands lost in the distance
		for (int i = 0; i < 9; i++) {
			double a = i * 0.7 + t * 0.001, d = r * 0.8;
			Vec3 m = f.pos.add(turn(a).scale(d)).add(0, 1 + (i * 5 % 9), 0);
			box(m, X, Z, -.7, -.2, -.5, .7, .1, .5, stone);
			spike(m.add(0, -0.2, 0), m.add(0, -1.5, 0), 0.5, brick, deep);
		}
	}

	private static void court(Fx f, float t, double r, double grow, double fade) {
		sky(f, r, 0xFF2A2F5C, 0xFF080A1C, fade);
		ground(f, r, (x, z) -> alpha((Math.floorMod((int) Math.floor(x), 2) ^ Math.floorMod((int) Math.floor(z), 2)) == 0 ? 0xE8E2D2 : 0x2C2A38, 0.93 * fade));
		int gold = alpha(0xE0B040, fade), marble = alpha(0xE6E0D4, fade), wood = alpha(0x5A3418, fade), dark = alpha(0x3A200E, fade);
		for (int i = 0; i < 14; i++) {
			Vec3 z = turn(Math.PI * 2 * i / 14), x = across(z), o = f.pos.add(z.scale(r * 0.88)).add(0, -9 * (1 - grow), 0);
			box(o, x, z, -.7, 0, -.7, .7, .5, .7, marble);
			tube(o.add(0, .5, 0), o.add(0, 8, 0), 0.5, 0.42, marble, marble, 10, false);
			box(o, x, z, -.7, 8, -.7, .7, 8.5, .7, marble);
			box(o, x, z, -.72, 8.15, -.72, .72, 8.3, .72, gold);
		}
		// the judge's desk
		Vec3 z = f.dir.normalize(), x = across(z), o = f.pos.add(z.scale(9)).add(0, -6 * (1 - grow), 0);
		box(o, x, z, -5, 0, -1, 5, 1, 3, dark);
		box(o, x, z, -3.4, 1, -.6, 3.4, 3.2, .8, wood);
		box(o, x, z, -3.7, 3.2, -.8, 3.7, 3.45, 1, dark);
		box(o, x, z, -3.2, 2.9, -.66, 3.2, 3, -.6, gold);
		for (int i = -1; i <= 1; i += 2) box(o, x, z, i * 4.3 - .6, 1, -.5, i * 4.3 + .6, 2.4, .7, wood);
		box(o, x, z, -1, 1, 1.4, 1, 6.6, 1.8, dark);
		spike(o.add(z.scale(1.6)).add(0, 6.6, 0), o.add(z.scale(1.6)).add(0, 7.8, 0), 0.5, gold, gold);
		// scales, never at rest until the verdict
		Vec3 s = f.pos.add(z.scale(7.8)).add(0, 11 + 6 * (1 - grow), 0);
		double tilt = 0.32 * Math.sin(t * 0.07) * Math.max(0.15, 1 - t / 160);
		glow(s, 6, alpha(0xFFD36A, 0.28 * fade), alpha(0xFFD36A, 0), true);
		tube(s.add(0, -1.6, 0), s.add(0, 1.1, 0), 0.14, 0.14, gold, gold, 8, false);
		spike(s.add(0, 1.1, 0), s.add(0, 1.9, 0), 0.25, gold, alpha(0xFFF0B0, fade));
		Vec3 arm = x.scale(Math.cos(tilt) * 3.6).add(0, Math.sin(tilt) * 3.6, 0);
		tube(s.add(0, 0.8, 0).subtract(arm), s.add(0, 0.8, 0).add(arm), 0.1, 0.1, gold, gold, 8, false);
		for (int i = -1; i <= 1; i += 2) {
			Vec3 top = s.add(0, 0.8, 0).add(arm.scale(i)), pan = top.add(0, -2.6, 0);
			for (int k = 0; k < 3; k++) ribbon(top, pan.add(turn(k * 2.094).scale(1)), 0.03, 0.03, gold, gold, false);
			ring(pan, X, Z, 0, 1.1, gold, alpha(0xA87820, fade), 24, false);
			ring(pan.add(0, 0.05, 0), X, Z, 1, 1.15, alpha(0xFFE9A0, fade), alpha(0xFFE9A0, 0), 24, true);
		}
		Vec3 g = f.pos.add(0, 0.1, 0);
		ring(g, X, Z, 2.2, 2.35, alpha(0xFFD36A, 0.9 * fade), alpha(0xFFD36A, 0), 40, true);
		ring(g, X, Z, 6, 6.15, alpha(0xFFD36A, 0.9 * fade), alpha(0xFFD36A, 0), 56, true);
	}

	private static void stairs(Fx f, float t, double r, double grow, double fade) {
		sky(f, r, 0xFFFFE9A8, 0xFFFFFDF2, fade);
		ground(f, r, (x, z) -> alpha(mix(0xFFF2C868, 0xFFFFF2C0, 0.5 + 0.5 * Math.sin(x * 2.3 + Math.floor(z) * 1.7) * Math.cos(z * 2.9)), 0.92 * fade));
		Vec3 sun = f.pos.add(0, r * 0.86, 0);
		glow(sun, 5, alpha(WHITE, fade), alpha(0xFFF4C0, 0), true);
		rays(sun, 16, 18, 0xFFFFE890, 0.4 * fade, t);
		// two flights of steps winding up to the light
		int steps = 46;
		for (int k = 0; k < 2; k++) for (int i = 0; i < steps; i++) {
			double q = i / (double) steps, show = Math.min(1, Math.max(0, t / 14 - q));
			if (show <= 0) continue;
			double d = r * 0.72 * (1 - q * 0.8), a = k * Math.PI + q * 7.2;
			Vec3 z = turn(a), x = across(z), o = f.pos.add(z.scale(d)).add(0, 0.3 + q * r * 0.72 - (1 - show), 0);
			int c = alpha(mix(0xFFE8D8B0, 0xFFFFFFFF, q), fade);
			box(o, x, z, -.62, -.12, -1.25, .62, .1, 1.25, c);
			ribbon(o.add(z.scale(-1.25)).add(x.scale(-.6)).add(0, .1, 0), o.add(z.scale(-1.25)).add(x.scale(.6)).add(0, .1, 0), .07, .07, alpha(0xFFC040, fade), alpha(0xFFC040, fade), true);
		}
		for (int i = 0; i < 10; i++) {
			Vec3 z = turn(Math.PI * 2 * i / 10), o = f.pos.add(z.scale(r * 0.9)).add(0, -8 * (1 - grow), 0);
			tube(o, o.add(0, 9, 0), 0.45, 0.4, alpha(0xFFFAEC, fade), alpha(0xFFFAEC, fade), 10, false);
			box(o, across(z), z, -.65, 9, -.65, .65, 9.4, .65, alpha(0xF0C860, fade));
		}
		ring(f.pos.add(0, 0.1, 0), X, Z, 1.8, 2, alpha(0xFFB830, fade), alpha(0xFFB830, 0), 40, true);
	}

	private static void matrix(Fx f, float t, double r, double fade) {
		sky(f, r, 0xFF041008, 0xFF000301, 0.97 * fade);
		int c = f.color;
		// the wave that opens it, then one every three seconds
		double k = t % 60 / 60, wave = f.size * k;
		ring(f.pos.add(0, 0.6, 0), X, Z, wave * 0.94, wave, alpha(c, 0), alpha(c, 0.8 * (1 - k) * fade), 64, true);
		// grid on the ground, near the viewer only
		floor(f, r, (a, b, d, e) -> {
			double dx = a.x - camera.x, dz = a.z - camera.z, q = dx * dx + dz * dz;
			if (q > 24 * 24) return;
			double al = (1 - Math.sqrt(q) / 24) * fade;
			quad(a, alpha(0x000A04, 0.85 * fade), b, alpha(0x000A04, 0.85 * fade), d, alpha(0x000A04, 0.85 * fade), e, alpha(0x000A04, 0.85 * fade));
			Vec3 up = new Vec3(0, 0.02, 0);
			line(a.add(up), b.add(up), 0.018, alpha(c, 0.7 * al));
			line(a.add(up), e.add(up), 0.018, alpha(c, 0.7 * al));
		});
		// rain of ones and zeros
		RandomSource rnd = RandomSource.create(f.id);
		for (int i = 0; i < 90; i++) {
			double a = i * 2.39996, d = 5 + (r - 7) * Math.sqrt(rnd.nextDouble()), speed = 0.12 + rnd.nextDouble() * 0.2, top = 9 + rnd.nextDouble() * 9, s = 0.2 + 0.012 * d;
			double head = top - (t * speed + rnd.nextDouble() * 30) % (top + 4);
			Vec3 o = f.pos.add(Math.cos(a) * d, 0, Math.sin(a) * d), side = basis(facing(o.add(0, 4, 0)))[0];
			for (int n = 0; n < 9; n++) {
				double y = head + n * s * 2.4;
				if (y < 0.2 || y > top) continue;
				boolean one = ((int) (t / 6) * 31 + i * 7 + n * 13) % 5 < 2;
				digit(o.add(0, y, 0), side, s, one, alpha(n == 0 ? 0xE8FFF0 : c, (n == 0 ? 1 : 0.85 - n * 0.09) * fade));
			}
		}
	}

	private static void digit(Vec3 at, Vec3 side, double s, boolean one, int c) {
		Vec3 up = new Vec3(0, s, 0), x = side.scale(s * 0.5);
		double w = s * 0.09;
		if (one) {
			line(at.subtract(up), at.add(up), w, c);
			return;
		}
		line(at.subtract(up).subtract(x), at.add(up).subtract(x), w, c);
		line(at.subtract(up).add(x), at.add(up).add(x), w, c);
		line(at.subtract(up).subtract(x), at.subtract(up).add(x), w, c);
		line(at.add(up).subtract(x), at.add(up).add(x), w, c);
	}
}
