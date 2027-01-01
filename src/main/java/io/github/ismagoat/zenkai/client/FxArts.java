package io.github.ismagoat.zenkai.client;

import static io.github.ismagoat.zenkai.client.Draw.*;
import static io.github.ismagoat.zenkai.client.FxRenderer.*;

import io.github.ismagoat.zenkai.Shapes;
import io.github.ismagoat.zenkai.client.ClientFx.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Effects of the blood, the shadows, the avatar, the End, the judgement, the light and the digital. */
final class FxArts {
	/** Fire, water, wind, earth, lightning. */
	static final int[] ELEMENTS = {0xFFFF6A1A, 0xFF3F9CFF, 0xFFB8FFE0, 0xFFB07840, 0xFFFFF060};
	static final Vec3 X = new Vec3(1, 0, 0), Z = new Vec3(0, 0, 1);

	private FxArts() {}

	/** Cells of light spread over a sphere, that breathe one after the other. */
	private static void hexagons(Vec3 m, double r, float t, int c, double a, int n) {
		for (int i = 0; i < n; i++) {
			double y = 1 - 2 * (i + 0.5) / n, q = Math.sqrt(1 - y * y), turn = i * 2.39996;
			Vec3 out = new Vec3(Math.cos(turn) * q, y, Math.sin(turn) * q), at = m.add(out.scale(r));
			Vec3[] b = basis(out);
			double size = r * 1.7 / Math.sqrt(n), show = a * (0.35 + 0.65 * Math.abs(Math.sin(t * 0.07 + i * 1.3)));
			ring(at, b[0], b[1], size * 0.86, size, alpha(c, 0), alpha(c, show), 6, true);
		}
	}

	static void draw(Fx f, Entity owner, float t, float pt, double life, double left, double stage, long flick) {
		int c = f.color;
		Vec3 at = f.pos.add(f.dir.scale(t)), o = owner == null ? f.pos : owner.getPosition(pt);
		boolean first = owner != null && ClientFx.firstPerson(owner);
		double w = owner == null ? 0.6 : owner.getBbWidth(), h = owner == null ? 1.8 : owner.getBbHeight();
		switch (f.kind) {
			// plates of blood around the body
			case CREST -> { if (owner != null && !first) for (int i = 0; i < 6; i++) {
				double a = t * 0.04 + i * 1.0472, y = 0.55 + 0.75 * (i % 2);
				Vec3 z = new Vec3(Math.cos(a), 0, Math.sin(a)), x = new Vec3(-z.z, 0, z.x).scale(0.2), m = o.add(z.scale(0.55 + 0.03 * Math.sin(t * 0.2 + i))).add(0, y, 0);
				Vec3 up = new Vec3(0, 0.3, 0);
				quad(m.subtract(x), alpha(c, 0.85), m.subtract(up), alpha(0x500008, 0.9), m.add(x), alpha(c, 0.85), m.add(up), alpha(mix(c, WHITE, 0.4), 0.9));
			} }
			// a crescent of blood, on its edge
			case BLOOD -> {
				Vec3 dir = f.dir.normalize(), along = Shapes.blade(dir, f.id);
				crescent(at, along, dir, f.size, f.size * 0.6, 0.12, 0xFF50000A, c);
				crescent(at.subtract(dir.scale(0.05)), along, dir, f.size * 0.9, f.size * 0.6, 0.05, 0xFFFF8088, c);
			}
			// one straight line: side.x = its width, side.y = 1 for a lightning
			case THREADS -> {
				double a = 1 - life, wide = f.side.x * a;
				Vec3 to = f.pos.add(f.dir);
				if (f.side.y > 0) { bolt(f.pos, to, 0.5, wide * 0.6, alpha(c, a), RandomSource.create(flick), true); return; }
				tube(f.pos, to, wide, wide * 0.6, alpha(c, 0.9 * a), alpha(c, 0.7 * a), 8, false);
				ribbon(f.pos, to, wide * 3.5, wide * 2.5, alpha(c, 0.6 * a), alpha(c, 0.4 * a), true);
				ribbon(f.pos, to, wide * 0.8, wide * 0.5, alpha(WHITE, a), alpha(WHITE, a), true);
			}
			// the size of the domain to come
			case SEAL -> {
				Vec3 g = o.add(0, 0.08, 0);
				ring(g, X, Z, f.show * 0.97, f.show, alpha(c, 0), alpha(mix(c, WHITE, 0.4), 0.9), 72, true);
				ring(g, X, Z, f.show, f.show * 1.06, alpha(c, 0.5), alpha(c, 0), 72, true);
				ring(g, X, Z, 0, f.show, alpha(c, 0.02), alpha(c, 0.14), 72, true);
				star(g, 1.3, t * 0.05, 5, 0.035, alpha(mix(c, WHITE, 0.4), 0.9));
				ring(g, X, Z, 1.3, 1.38, alpha(c, 0.9), alpha(c, 0), 36, true);
			}
			// a door: the night of the End, standing, with its torn edge
			case PORTAL -> {
				double k = Math.min(1, t / 6) * Math.min(1, left / 6);
				Vec3 z = f.side.lengthSqr() < 1e-4 ? X : f.side.normalize(), u = new Vec3(-z.z, 0, z.x).scale(f.size * 0.78 * k), v = new Vec3(0, f.size * k, 0);
				Vec3 before = f.pos.add(u);
				for (int i = 1; i <= 28; i++) {
					double a = 6.2832 * i / 28;
					Vec3 next = f.pos.add(u.scale(Math.cos(a))).add(v.scale(Math.sin(a)));
					portalQuad(f.pos, before, next, f.pos);
					before = next;
				}
				for (int i = -1; i <= 1; i += 2) {
					Vec3 m = f.pos.add(z.scale(0.03 * i));
					ring(m, u, v, 0.94, 1.12 + 0.05 * Math.sin(t * 0.25), alpha(WHITE, 0.9), alpha(c, 0), 36, true);
					for (int n = 0; n < 3; n++) { double q = (t * 0.03 + n / 3.0) % 1; ring(m, u, v, 1 - q, 1.04 - q, alpha(c, 0), alpha(c, 0.6 * q), 36, true); }
				}
			}
			// held still
			case FREEZE -> { if (owner != null) {
				Vec3 m = o.add(0, h / 2, 0);
				glow(m, h * 0.8, alpha(c, 0.18), alpha(c, 0), true);
				for (int i = 0; i < 3; i++) ring(o.add(0, h * (0.2 + 0.3 * i), 0), X, Z, w * 0.75, w * 0.83, alpha(mix(c, WHITE, 0.5), 0.9 * Math.min(1, left / 6)), alpha(c, 0), 24, true);
			} }
			// 1 = only worn, 2 = holding a domain back
			case SHELL -> { if (owner != null) {
				double force = f.show > 1.2 ? 1 : 0.45, r = 1.25;
				Vec3 m = o.add(0, 1, 0);
				if (first) ring(o.add(0, 0.05, 0), X, Z, r * 0.9, r, alpha(c, 0), alpha(c, 0.8 * force), 40, true);
				else {
					glow(m, r, alpha(c, 0.02), alpha(c, 0.35 * force), true);
					hexagons(m, r, t, c, 0.8 * force, 14);
				}
			} }
			case ZONE -> {
				double k = out(t / 14) * Math.min(1, left / 10), r = f.size * k;
				ring(f.pos.add(0, 0.08, 0), X, Z, r * 0.985, r, alpha(c, 0), alpha(mix(c, WHITE, 0.4), 0.9), 72, true);
				dome(f.pos, r, alpha(c, 0.12), alpha(c, 0.03));
				hexagons(f.pos, r, t * 0.3F, c, 0.35, 46);
			}
			case SHADOW -> { if (owner != null) {
				Vec3 mid = o.add(0, h / 2, 0);
				glow(mid, h * 0.8, alpha(c, 0.35), alpha(c, 0), true);
				ring(o.add(0, 0.04, 0), X, Z, 0, w * 1.4, 0xE0050208, 0x00050208, 20, false);
				RandomSource r = RandomSource.create(f.id);
				for (int i = 0; i < 7; i++) {
					double a = r.nextDouble() * 6.283, k = (t * 0.04 + r.nextDouble()) % 1;
					Vec3 b = o.add(Math.cos(a) * w * 0.7, k * h, Math.sin(a) * w * 0.7);
					ribbon(b, b.add(0, h * 0.4 * (1 - k), 0), 0.12, 0.01, alpha(0x0A0414, 1 - k), alpha(c, 0), false);
				}
				// burning eyes
				Vec3 look = owner.getViewVector(pt), side = Vec3.directionFromRotation(0, owner.getViewYRot(pt) + 90), eye = owner.getEyePosition(pt).add(look.scale(w * 0.45));
				for (int i = -1; i <= 1; i += 2) glow(eye.add(side.scale(0.12 * i * w / 0.6)), 0.09, WHITE, alpha(c, 0), true);
			} }
			// the way out of an arena: a torn oval, always facing the eye
			case RIFT -> {
				Vec3 m = o.add(0, 1.35, 0), look = m.subtract(Minecraft.getInstance().gameRenderer.getMainCamera().position()).horizontal();
				look = look.lengthSqr() < 1e-3 ? X : look.normalize();
				Vec3 u = new Vec3(-look.z, 0, look.x).scale(0.95), v = new Vec3(0, 1.4, 0);
				ring(m, u, v, 0, 1, 0xFF05030A, alpha(mix(c, 0xFF000000, 0.55), 1), 40, false);
				for (int i = 0; i < 4; i++) {
					double k = (t * 0.02 + i * 0.25) % 1;
					ring(m, u, v, 1 - k, 1.05 - k * 0.98, alpha(c, 0), alpha(c, 0.8 * k), 40, true);
				}
				ring(m, u, v, 0.96, 1.08 + 0.03 * Math.sin(t * 0.3), alpha(WHITE, 0.9), alpha(c, 0), 40, true);
				ring(o.add(0, 0.05, 0), X, Z, 0.7, 1.3, alpha(c, 0.6), alpha(c, 0), 32, true);
			}
			case SUMMON -> {
				double a = 1 - life, r = f.size * 1.3;
				ring(o.add(0, 0.05, 0), X, Z, r * 0.8, r, alpha(c, a), alpha(c, 0.3 * a), 28, true);
				star(o.add(0, 0.06, 0), r * 0.8, t * 0.1, 5, 0.03, alpha(c, a));
				tube(o, o.add(0, 3.5 * out(life), 0), r * 0.7 * a, r * 0.5 * a, alpha(c, 0.4 * a), alpha(c, 0), 16, true);
			}
			case SOUL -> { if (owner != null) {
				double k = Math.min(1, t / 25), q = k * k;
				Vec3 p = null;
				for (int i = 0; i < 7; i++) {
					double s = Math.max(0, q - i * 0.05);
					Vec3 n = f.pos.lerp(o, s).add(0, 1 + 1.5 * Math.sin(s * Math.PI), 0);
					if (p != null) {
						Vec3 u = p;
						ribbon(u, n, 0.35, 0.3, alpha(c, 0.7), alpha(c, 0.3), true);
						over(() -> ribbon(u, n, 0.2, 0.16, 0xF0050208, 0x80050208, false));
					}
					p = n;
				}
			} }
			case DARK_SKY -> {
				double a = Math.min(1, Math.min(t / 25, left / 20));
				double r = f.size;
				sphere(f.pos, r, (p, q, u, v, y) -> quad(p, alpha(0x050409, a), q, alpha(0x050409, a), u, alpha(0x050409, a), v, alpha(0x050409, a)));
				// clouds rolling over
				RandomSource rnd = RandomSource.create(f.id);
				for (int i = 0; i < 40; i++) {
					double ang = rnd.nextDouble() * 6.283 + t * 0.002 * (1 + i % 3), d = r * 0.85 * Math.sqrt(rnd.nextDouble()), s = 6 + rnd.nextDouble() * 9;
					Vec3 m = f.pos.add(Math.cos(ang) * d, 16 + rnd.nextDouble() * 6 + 5 * (1 - d / r), Math.sin(ang) * d);
					ring(m, X, Z, 0, s, alpha(mix(0xFF1A1622, 0xFF2C2638, rnd.nextDouble()), 0.75 * a), alpha(0x0C0A12, 0), 14, false);
				}
				if (flick % 60 < 3) {
					Vec3 m = f.pos.add(Math.cos(flick) * r * 0.5, 17, Math.sin(flick) * r * 0.5);
					bolt(m, m.add(8, -2, 5), 4, 0.15, alpha(0x9070FF, a), RandomSource.create(flick), true);
				}
			}
			case FLAME -> { if (owner != null) {
				Vec3 a = hand(owner, pt, Hand.RIGHT), look = owner.getViewVector(pt);
				double len = f.size * Math.min(1, t / 6), fade = Math.min(1, left / 5);
				Vec3[] b = basis(look);
				RandomSource r = RandomSource.create(flick / 2);
				for (int i = 0; i < 26; i++) {
					double k = (i / 26.0 + t * 0.07) % 1, s = 0.12 + k * len * 0.2, ang = r.nextDouble() * 6.283;
					Vec3 m = a.add(look.scale(k * len)).add(b[0].scale(Math.cos(ang) * s * 0.6)).add(b[1].scale(Math.sin(ang) * s * 0.6));
					int col = mix(0xFFFFE070, 0xFFE02800, k);
					glow(m, s, alpha(col, (first ? 0.35 : 0.6) * (1 - k * 0.8) * fade), alpha(col, 0), true);
				}
				ribbon(a, a.add(look.scale(len * 0.7)), 0.1, len * 0.08, alpha(0xFFF0A0, 0.8 * fade), alpha(0xFF6000, 0), true);
			} }
			case THUNDER_ORB -> {
				ball(at, f.size, c, 1);
				sparks(at, f.size * 2.2, 8, 0.03, alpha(0xFFFFB0, 1), flick, true);
				trail(at, f.dir, 4, f.size * 0.7, 0xFF60A0FF, t);
			}
			case MAGIC_CHARGE -> { if (owner != null) {
				Vec3 m = hand(owner, pt, Hand.FRONT).add(owner.getViewVector(pt).scale(first ? 1.6 : 0.9));
				Vec3[] b = basis(owner.getViewVector(pt));
				double k = Math.min(1, stage), d = 1.5 * (1 - k) + 0.15;
				for (int i = 0; i < 5; i++) {
					double a = t * (0.12 + 0.2 * k) + Math.PI * 2 * i / 5;
					Vec3 e = m.add(b[0].scale(Math.cos(a) * d)).add(b[1].scale(Math.sin(a) * d));
					ball(e, 0.12 + 0.1 * k, ELEMENTS[i], 1);
					ribbon(e, m, 0.05, 0.02, alpha(ELEMENTS[i], 0.6), alpha(ELEMENTS[i], 0.1), true);
				}
				if (k > 0.5) ball(m, 0.5 * (k - 0.5) + 0.05, c, 1);
			} }
			case MAGIC_ORB -> {
				double r = f.size * Math.min(1, 0.4 + t / 6);
				ball(at, r, 0xFFFFE8FF, 1);
				Vec3[] b = basis(f.dir.normalize());
				for (int i = 0; i < 5; i++) {
					double a = t * 0.45 + Math.PI * 2 * i / 5;
					Vec3 e = at.add(b[0].scale(Math.cos(a) * r * 1.5)).add(b[1].scale(Math.sin(a) * r * 1.5));
					ball(e, r * 0.3, ELEMENTS[i], 1);
					trail(e, f.dir, 5, r * 0.3, ELEMENTS[i], t);
				}
				sparks(at, r * 1.6, 6, 0.05, alpha(WHITE, 1), flick, true);
				trail(at, f.dir, 9, r * 0.9, c, t);
			}
			case WATER -> { if (owner != null) {
				double a = 1 - life;
				for (int i = 0; i < 3; i++) {
					Vec3 p = null;
					for (int k = 0; k <= 14; k++) {
						double q = k / 14.0, ang = t * 0.25 + i * 2.094 + q * 5;
						Vec3 n = o.add(Math.cos(ang) * 0.85, 0.1 + q * h, Math.sin(ang) * 0.85);
						if (p != null) ribbon(p, n, 0.1 * f.size, 0.1 * f.size, alpha(c, 0.8 * a), alpha(c, 0.8 * a), true);
						p = n;
					}
				}
				ring(o.add(0, 0.05, 0), X, Z, 1.2 * out(life * 2), 1.5 * out(life * 2), alpha(c, 0.8 * a), alpha(c, 0), 28, true);
				if (!first) glow(o.add(0, 1, 0), 1.4, alpha(c, 0.12 * a), alpha(c, 0.3 * a), true);
			} }
			case GUST -> {
				Vec3 d = f.dir.normalize();
				Vec3[] b = basis(d);
				double a = 1 - life;
				for (int i = 0; i < 5; i++) {
					double k = Mth.clamp(out(life) - i * 0.1, 0, 1), r = 0.3 + k * f.size * 0.45;
					Vec3 m = f.pos.add(d.scale(k * f.size));
					double spin = t * 0.5 + i;
					Vec3 u = b[0].scale(Math.cos(spin)).add(b[1].scale(Math.sin(spin))), v = b[1].scale(Math.cos(spin)).subtract(b[0].scale(Math.sin(spin)));
					arc(m, u, v, r, 4.5, 0.12 + r * 0.05, alpha(c, 0.8 * a));
					ring(m, u, v, r * 0.85, r, alpha(c, 0), alpha(c, 0.35 * a), 24, true);
				}
			}
			case DODGE -> { if (owner != null) {
				ring(o.add(0, 0.05, 0), X, Z, 0.6, 0.85, alpha(c, 0.6), alpha(c, 0), 24, true);
				if (first) break;
				// two shifted images of the body
				for (int i = -1; i <= 1; i += 2) {
					Vec3 m = o.add(Math.sin(t * 0.7) * 0.35 * i, 0, Math.cos(t * 0.5) * 0.35 * i);
					ribbon(m.add(0, 0.1, 0), m.add(0, h, 0), 0.4, 0.25, alpha(c, 0.3), alpha(c, 0.1), true);
				}
				for (int i = 0; i < 6; i++) {
					double a = t * 0.12 + i * 1.047, y = (t * 0.03 + i * 0.29) % 1 * h;
					glow4(o.add(Math.cos(a) * 0.8, y, Math.sin(a) * 0.8), 0.08, alpha(0xE0A0FF, 0.9));
				}
			} }
			case LEVITATE_ORB -> {
				ball(at, f.size, c, 1);
				spike(at, at.add(f.dir.normalize().scale(0.7)), 0.2, 0xFFF0E0F8, WHITE);
				trail(at, f.dir, 6, f.size, c, t);
				swirl(at, f.size * 2, t * 0.4, c, 3, 1);
			}
			case BREATH -> {
				double r = f.size * Math.min(1, t / 10), a = Math.min(1, left / 15);
				ring(o.add(0, 0.08, 0), X, Z, 0, r, alpha(0x6A1080, 0.65 * a), alpha(0xC040D0, 0.25 * a), 40, false);
				ring(o.add(0, 0.1, 0), X, Z, r * 0.92, r * 1.04, alpha(c, 0.8 * a), alpha(c, 0), 40, true);
				RandomSource rnd = RandomSource.create(f.id);
				for (int i = 0; i < 26; i++) {
					double ang = rnd.nextDouble() * 6.283 + t * 0.012 * (i % 2 == 0 ? 1 : -1), d = r * Math.sqrt(rnd.nextDouble()), s = 0.7 + rnd.nextDouble() * 0.9;
					glow(o.add(Math.cos(ang) * d, 0.4 + 0.3 * Math.sin(t * 0.08 + i), Math.sin(ang) * d), s, alpha(i % 3 == 0 ? 0xFF8AE8 : 0xA030C0, 0.4 * a), alpha(0x8020A0, 0), true);
				}
			}
			case MIRROR -> { if (owner != null) {
				double a = Math.min(1, left / 20);
				for (int i = 0; i < 4; i++) {
					double ang = t * 0.04 + i * Math.PI / 2;
					Vec3 n = new Vec3(Math.cos(ang), 0, Math.sin(ang)), s = new Vec3(-n.z, 0, n.x).scale(0.35), m = o.add(n.scale(first ? 1.9 : 1.3)).add(0, first ? 0.2 : 0.5, 0);
					Vec3 p = m.subtract(s), q = m.add(s), up = new Vec3(0, first ? 0.5 : 1.1, 0);
					lightQuad(p, alpha(c, 0.12 * a), q, alpha(WHITE, 0.3 * a), q.add(up), alpha(c, 0.12 * a), p.add(up), alpha(WHITE, 0.45 * a));
					for (Vec3[] e : new Vec3[][] {{p, q}, {q, q.add(up)}, {q.add(up), p.add(up)}, {p.add(up), p}}) ribbon(e[0], e[1], 0.03, 0.03, alpha(c, a), alpha(c, a), true);
				}
			} }
			case WRATH -> { if (owner != null) {
				double k = stage / 3;
				ring(o.add(0, 0.05, 0), X, Z, 0.7, 1 + 0.2 * stage, alpha(mix(c, 0xFFFF2010, k), 0.5 + 0.4 * k), alpha(c, 0), 28, true);
				if (first) break;
				glow(o.add(0, 1, 0), 1.3 + 0.3 * stage, alpha(mix(c, 0xFFFF2010, k), 0.15 + 0.3 * k), alpha(c, 0), true);
				// one blade over the head for each blow received
				for (int i = 0; i < Math.round(stage); i++) {
					double a = t * 0.08 + i * 2.094;
					Vec3 m = o.add(Math.cos(a) * 0.7, h + 0.4, Math.sin(a) * 0.7);
					spike(m, m.add(0, 0.65, 0), 0.09, 0xFFFF4020, 0xFFFFE0A0);
				}
			} }
			case REQUIEM -> {
				double k = (t % 60) / 60, a = 0.7 * (1 - k);
				double r = f.size * k;
				ring(o.add(0, 0.3, 0), X, Z, r * 0.9, r, alpha(c, 0), alpha(c, a), 56, true);
				if (first) break;
				// a halo that closes in as the sentence comes near
				double s = 1.6 - 1.1 * life;
				Vec3 m = o.add(0, h + 0.6, 0);
				ring(m, X, Z, s, s + 0.08, alpha(c, 0.9), alpha(c, 0.2), 32, true);
				star(m, s, t * 0.03, 7, 0.025, alpha(c, 0.8));
			}
			case VERDICT -> {
				double a = 1 - life, r = f.size * (0.6 + 0.5 * a);
				tube(o.add(0, 14 * (1 - out(t / 4)), 0), o.add(0, 18, 0), r, r, alpha(c, 0.55 * a), alpha(c, 0), 18, true);
				tube(o.add(0, 14 * (1 - out(t / 4)), 0), o.add(0, 18, 0), r * 0.4, r * 0.4, alpha(WHITE, 0.9 * a), alpha(WHITE, 0), 12, true);
				ring(o.add(0, 0.1, 0), X, Z, r * 2.5 * out(life), r * 3 * out(life), alpha(c, a), alpha(c, 0), 32, true);
			}
			case FLASH -> {
				double a = 1 - life, r = f.size * out(life * 2);
				if (first) break;
				glow(f.pos, r, alpha(WHITE, a), alpha(0xFFFFE0, 0), true);
				rays(f.pos, r, 16, WHITE, a, f.id);
			}
			case HASTE -> { if (owner != null) {
				Vec3 v = owner.getPosition(pt).subtract(owner.getPosition(pt - 1));
				ring(o.add(0, 0.05, 0), X, Z, 0.6, 1, alpha(c, 0.6), alpha(c, 0), 24, true);
				if (first || v.length() < 0.05) break;
				for (int i = 0; i < 6; i++) {
					Vec3 m = o.add(0, 0.2 + i * 0.3, 0);
					ribbon(m, m.subtract(v.scale(9)), 0.16, 0.02, alpha(i % 2 == 0 ? WHITE : c, 0.8), alpha(c, 0), true);
				}
			} }
			case HOLOGRAM -> { if (owner != null) {
				glow(o.add(0, 1, 0), 1.5 + 0.1 * Math.sin(t * 0.4), alpha(c, 0.45), alpha(c, 0), true);
				for (int i = 0; i < 6; i++) {
					double y = (t * 0.02 + i / 6.0) % 1 * h;
					ring(o.add(0, y, 0), X, Z, 0.5, 0.56, alpha(c, 0.8), alpha(c, 0), 20, true);
				}
			} }
			case GRAB -> { if (owner != null) {
				Vec3 a = hand(owner, pt, Hand.RIGHT);
				bolt(a, f.pos, 0.35, 0.03, alpha(c, 0.9), RandomSource.create(flick / 2), true);
				// a cage of green lines
				double s = f.size * 0.6 + 0.2;
				Vec3 u = new Vec3(Math.cos(t * 0.05), 0, Math.sin(t * 0.05)).scale(s), v = new Vec3(-u.z, 0, u.x), up = new Vec3(0, s, 0);
				for (int i = 0; i < 4; i++) {
					double p = i % 2 == 0 ? 1 : -1, q = i < 2 ? 1 : -1;
					edge(f.pos.add(u.scale(p)).add(v.scale(q)).subtract(up), f.pos.add(u.scale(p)).add(v.scale(q)).add(up), c);
					edge(f.pos.add(u.scale(p)).add(up.scale(q)).subtract(v), f.pos.add(u.scale(p)).add(up.scale(q)).add(v), c);
					edge(f.pos.add(v.scale(p)).add(up.scale(q)).subtract(u), f.pos.add(v.scale(p)).add(up.scale(q)).add(u), c);
				}
			} }
			case GLITCH -> {
				double a = 1 - life;
				RandomSource r = RandomSource.create(flick / 2);
				for (int i = 0; i < 26; i++) {
					double s = 0.06 + r.nextDouble() * 0.22;
					Vec3 m = o.add(r.nextGaussian() * 0.45 * f.size * 0.6, r.nextDouble() * f.size, r.nextGaussian() * 0.45 * f.size * 0.6);
					box(m, X, Z, -s, -s * 0.4, -s, s, s * 0.4, s, alpha(i % 4 == 0 ? 0x0A0F0A : i % 4 == 1 ? 0xE0FFE8 : c, a));
				}
				glow(o.add(0, f.size / 2, 0), f.size, alpha(c, 0.6 * a), alpha(c, 0), true);
			}
			default -> FxElements.draw(f, owner, t, pt, left, stage, flick);
		}
	}

	private static void edge(Vec3 a, Vec3 b, int color) {
		ribbon(a, b, 0.03, 0.03, alpha(color, 0.9), alpha(color, 0.9), true);
	}

	/** Star drawn flat on the ground with n points. */
	static void star(Vec3 at, double r, double spin, int n, double w, int color) {
		int skip = n / 2;
		for (int i = 0; i < n; i++) {
			double a = spin + Math.PI * 2 * i / n, b = spin + Math.PI * 2 * (i + skip) / n;
			ribbon(at.add(Math.cos(a) * r, 0, Math.sin(a) * r), at.add(Math.cos(b) * r, 0, Math.sin(b) * r), w, w, color, color, true);
		}
	}
}
