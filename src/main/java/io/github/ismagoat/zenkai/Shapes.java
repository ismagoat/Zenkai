package io.github.ismagoat.zenkai;

import net.minecraft.world.phys.Vec3;

/** Geometry the server and the picture must agree on. */
public final class Shapes {
	private Shapes() {}

	/** Two unit vectors perpendicular to n. */
	public static Vec3[] basis(Vec3 n) {
		Vec3 u = n.cross(Math.abs(n.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
		return new Vec3[] {u, u.cross(n).normalize()};
	}

	/** Direction of the blade of a flying cut, chosen by the effect id. */
	public static Vec3 blade(Vec3 dir, int id) {
		Vec3[] b = basis(dir);
		double a = (id * 137.5) % 360 * Math.PI / 180;
		return b[0].scale(Math.cos(a)).add(b[1].scale(Math.sin(a)));
	}

	/** Radius of the Genkidama for a charge between 0 and 1. */
	public static float genki(float charge) {
		return 0.6F + 5.9F * charge;
	}
}
