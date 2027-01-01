package io.github.ismagoat.zenkai.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import io.github.ismagoat.zenkai.Shapes;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Collects coloured geometry for one frame. Only vanilla render types are used, so shader packs know them:
 * additive light (dragon rays), plain translucent colour (debug quads) and the End portal.
 */
final class Draw {
	private static final class Mesh {
		float[] xyz = new float[3072];
		int[] color = new int[1024];
		int n;

		void add(Vec3 v, int c) {
			if (n == color.length) {
				color = Arrays.copyOf(color, n * 2);
				xyz = Arrays.copyOf(xyz, n * 6);
			}
			xyz[n * 3] = (float) (v.x - camera.x);
			xyz[n * 3 + 1] = (float) (v.y - camera.y);
			xyz[n * 3 + 2] = (float) (v.z - camera.z);
			color[n++] = c;
		}
	}

	static Vec3 camera = Vec3.ZERO;
	private static Mesh light = new Mesh(), solid = new Mesh(), portal = new Mesh(), dark = new Mesh();
	/** While true, plain colours are drawn after the light: the only way to get black on top of a glow. */
	private static boolean over;

	private Draw() {}

	static void begin(Vec3 cam) {
		camera = cam;
		light = new Mesh();
		solid = new Mesh();
		portal = new Mesh();
		dark = new Mesh();
	}

	static void over(Runnable r) {
		over = true;
		r.run();
		over = false;
	}

	static void submit(SubmitNodeCollector out, PoseStack pose) {
		Mesh l = light, s = solid, p = portal, k = dark;
		if (p.n > 0) out.submitCustomGeometry(pose, RenderTypes.endPortal(), (at, vc) -> {
			for (int i = 0; i < p.n; i++) vc.addVertex(at, p.xyz[i * 3], p.xyz[i * 3 + 1], p.xyz[i * 3 + 2]);
		});
		if (s.n > 0) out.submitCustomGeometry(pose, RenderTypes.debugQuads(), (at, vc) -> {
			for (int i = 0; i < s.n; i++) vc.addVertex(at, s.xyz[i * 3], s.xyz[i * 3 + 1], s.xyz[i * 3 + 2]).setColor(s.color[i]);
		});
		// one order each: within the same one, the game draws in an order that changes from one launch to the next
		if (l.n > 0) out.order(1).submitCustomGeometry(pose, RenderTypes.dragonRays(), (at, vc) -> {
			for (int i = 0; i < l.n; i++) vc.addVertex(at, l.xyz[i * 3], l.xyz[i * 3 + 1], l.xyz[i * 3 + 2]).setColor(l.color[i]);
		});
		if (k.n > 0) out.order(2).submitCustomGeometry(pose, RenderTypes.debugQuads(), (at, vc) -> {
			for (int i = 0; i < k.n; i++) vc.addVertex(at, k.xyz[i * 3], k.xyz[i * 3 + 1], k.xyz[i * 3 + 2]).setColor(k.color[i]);
		});
	}

	// ---- colours ----

	static int alpha(int color, double a) {
		return (color & 0xFFFFFF) | (int) (Mth.clamp(a, 0, 1) * 255) << 24;
	}

	static int mix(int a, int b, double t) {
		int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
		return (int) Mth.lerp(t, a >>> 24, b >>> 24) << 24 | r << 16 | g << 8 | bl;
	}

	// ---- primitives (visible from both sides) ----

	static void tri(Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc) {
		// the game hides the back of these: only the side the camera sees is worth sending
		double ux = b.x - a.x, uy = b.y - a.y, uz = b.z - a.z, vx = c.x - a.x, vy = c.y - a.y, vz = c.z - a.z;
		double front = (uy * vz - uz * vy) * (camera.x - a.x) + (uz * vx - ux * vz) * (camera.y - a.y) + (ux * vy - uy * vx) * (camera.z - a.z);
		light.add(a, ca);
		if (front >= 0) { light.add(b, cb); light.add(c, cc); }
		else { light.add(c, cc); light.add(b, cb); }
	}

	static void lightQuad(Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc, Vec3 d, int cd) {
		tri(a, ca, b, cb, c, cc);
		tri(a, ca, c, cc, d, cd);
	}

	static void quad(Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc, Vec3 d, int cd) {
		Mesh m = over ? dark : solid;
		m.add(a, ca); m.add(b, cb); m.add(c, cc); m.add(d, cd);
	}

	static void any(boolean add, Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc, Vec3 d, int cd) {
		if (add) lightQuad(a, ca, b, cb, c, cc, d, cd);
		else quad(a, ca, b, cb, c, cc, d, cd);
	}

	static void portalQuad(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
		portal.add(a, 0); portal.add(b, 0); portal.add(c, 0); portal.add(d, 0);
		portal.add(d, 0); portal.add(c, 0); portal.add(b, 0); portal.add(a, 0);
	}

	// ---- shapes ----

	/** Two unit vectors perpendicular to n. */
	static Vec3[] basis(Vec3 n) {
		return Shapes.basis(n);
	}

	static Vec3 facing(Vec3 at) {
		Vec3 d = camera.subtract(at);
		return d.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : d.normalize();
	}

	/** Soft round glow turned to the camera. */
	static void glow(Vec3 at, double r, int in, int out, boolean add) {
		Vec3[] b = basis(facing(at));
		ring(at, b[0], b[1], 0, r, in, out, 24, add);
	}

	static void ring(Vec3 at, Vec3 u, Vec3 v, double r0, double r1, int in, int out, int n, boolean add) {
		Vec3 pu = u, pa = at.add(u.scale(r0)), pb = at.add(pu.scale(r1));
		for (int i = 1; i <= n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 d = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
			Vec3 qa = at.add(d.scale(r0)), qb = at.add(d.scale(r1));
			if (add && r0 == 0) tri(at, in, pb, out, qb, out);
			else any(add, pa, in, pb, out, qb, out, qa, in);
			pa = qa;
			pb = qb;
		}
	}

	/** Energy ball: coloured body, white heart, halo. */
	static void ball(Vec3 at, double r, int color, double a) {
		glow(at, r, alpha(color, a), alpha(color, 0.55 * a), false);
		glow(at, r * 0.75, alpha(0xFFFFFF, a), alpha(color, 0), true);
		glow(at, r * 2.4, alpha(color, 0.75 * a), alpha(color, 0), true);
	}

	/** Ribbon turned to the camera, bright in the middle and fading on the sides. */
	static void ribbon(Vec3 a, Vec3 b, double wa, double wb, int ca, int cb, boolean add) {
		Vec3 dir = b.subtract(a), side = dir.cross(camera.subtract(a.add(b).scale(0.5)));
		if (side.lengthSqr() < 1e-9) return;
		side = side.normalize();
		int ea = alpha(ca, 0), eb = alpha(cb, 0);
		Vec3 sa = side.scale(wa), sb = side.scale(wb);
		any(add, a.subtract(sa), ea, a, ca, b, cb, b.subtract(sb), eb);
		any(add, a, ca, a.add(sa), ea, b.add(sb), eb, b, cb);
	}

	/** Plain thin line turned to the camera: four times lighter than a ribbon, for what is drawn by the hundred. */
	static void line(Vec3 a, Vec3 b, double w, int c) {
		Vec3 side = b.subtract(a).cross(camera.subtract(a));
		if (side.lengthSqr() < 1e-9) return;
		side = side.normalize().scale(w);
		lightQuad(a.subtract(side), c, a.add(side), c, b.add(side), c, b.subtract(side), c);
	}

	/** Round tube, for beams seen from any angle, even from inside. */
	static void tube(Vec3 a, Vec3 b, double ra, double rb, int ca, int cb, int n, boolean add) {
		Vec3 dir = b.subtract(a);
		if (dir.lengthSqr() < 1e-6) return;
		Vec3[] u = basis(dir.normalize());
		Vec3 p = u[0];
		for (int i = 1; i <= n; i++) {
			double t = Math.PI * 2 * i / n;
			Vec3 q = u[0].scale(Math.cos(t)).add(u[1].scale(Math.sin(t)));
			any(add, a.add(p.scale(ra)), ca, a.add(q.scale(ra)), ca, b.add(q.scale(rb)), cb, b.add(p.scale(rb)), cb);
			p = q;
		}
	}

	static void bolt(Vec3 a, Vec3 b, double jitter, double w, int color, RandomSource r, boolean add) {
		int n = Math.max(3, Math.min(14, (int) (a.distanceTo(b) * 3)));
		Vec3 p = a;
		for (int i = 1; i <= n; i++) {
			Vec3 q = a.lerp(b, i / (double) n);
			if (i < n) q = q.add((r.nextDouble() - 0.5) * jitter, (r.nextDouble() - 0.5) * jitter, (r.nextDouble() - 0.5) * jitter);
			ribbon(p, q, w, w, color, color, add);
			if (add) ribbon(p, q, w * 0.35, w * 0.35, alpha(0xFFFFFF, (color >>> 24) / 255.0), alpha(0xFFFFFF, (color >>> 24) / 255.0), true);
			p = q;
		}
	}

	/** Lightning crackling around a point. */
	static void sparks(Vec3 at, double r, int n, double w, int color, long seed, boolean add) {
		RandomSource rnd = RandomSource.create(seed * 7919);
		for (int i = 0; i < n; i++) {
			Vec3 a = at.add(unit(rnd).scale(r * (0.2 + 0.4 * rnd.nextDouble()))), b = at.add(unit(rnd).scale(r * (0.7 + 0.5 * rnd.nextDouble())));
			bolt(a, b, r * 0.5, w, color, rnd, add);
		}
	}

	static Vec3 unit(RandomSource r) {
		Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
		return v.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : v.normalize();
	}

	/** Thin crescent: a cut in the plane (along, up). */
	static void crescent(Vec3 at, Vec3 along, Vec3 bulge, double half, double depth, double width, int core, int edge) {
		int n = 14;
		Vec3 pi = null, po = null, pm = null;
		for (int i = 0; i <= n; i++) {
			double t = i / (double) n * 2 - 1, k = 1 - t * t;
			Vec3 m = at.add(along.scale(half * t)).add(bulge.scale(depth * k));
			Vec3 o = m.add(bulge.scale(width * k)), in = m.subtract(bulge.scale(width * k));
			if (pm != null) {
				quad(pm, core, po, alpha(edge, 0), o, alpha(edge, 0), m, core);
				quad(pm, core, pi, alpha(edge, 0), in, alpha(edge, 0), m, core);
				lightQuad(pm, core, po, alpha(edge, 0), o, alpha(edge, 0), m, core);
			}
			pm = m; po = o; pi = in;
		}
	}

	/** Four-sided spike. */
	static void spike(Vec3 base, Vec3 tip, double w, int cBase, int cTip) {
		Vec3 d = tip.subtract(base);
		if (d.lengthSqr() < 1e-6) return;
		Vec3[] u = basis(d.normalize());
		Vec3[] c = {base.add(u[0].scale(w)), base.add(u[1].scale(w)), base.subtract(u[0].scale(w)), base.subtract(u[1].scale(w))};
		for (int i = 0; i < 4; i++) {
			int shade = i % 2 == 0 ? cBase : mix(cBase, 0xFF000000 | cBase & 0xFFFFFF & 0x7F7F7F, 0.45);
			quad(c[i], shade, c[(i + 1) % 4], shade, tip, cTip, tip, cTip);
		}
	}

	/** Box standing in a turned frame: x to the right, z forward. */
	static void box(Vec3 o, Vec3 x, Vec3 z, double x0, double y0, double z0, double x1, double y1, double z1, int color) {
		Vec3[] c = new Vec3[8];
		for (int i = 0; i < 8; i++)
			c[i] = o.add(x.scale((i & 1) == 0 ? x0 : x1)).add(0, (i & 2) == 0 ? y0 : y1, 0).add(z.scale((i & 4) == 0 ? z0 : z1));
		int a = color & 0xFF000000;
		int top = color, side = mix(color, a, 0.25), front = mix(color, a, 0.12), low = mix(color, a, 0.55);
		face(c, 2, 3, 7, 6, top);
		face(c, 0, 1, 5, 4, low);
		face(c, 0, 1, 3, 2, front);
		face(c, 4, 5, 7, 6, front);
		face(c, 0, 4, 6, 2, side);
		face(c, 1, 5, 7, 3, side);
	}

	private static void face(Vec3[] c, int a, int b, int d, int e, int color) {
		quad(c[a], color, c[b], color, c[d], color, c[e], color);
	}
}
