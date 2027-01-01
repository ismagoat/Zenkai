package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Fists;
import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.Hit;
import io.github.ismagoat.zenkai.Net;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The gestures of close combat, drawn on whoever has the shape of a player, and as one sees oneself doing them. */
public final class Anims {
	/**
	 * A gesture, and how far it is, 0 to 1; pace = how much faster than usual it is, 1 or less. before = the one it
	 * follows, whose limb may still be out: however fast the blows, each one stays long enough to be seen.
	 */
	public record Pose(Hit hit, float t, boolean air, float pace, Pose before) {
		/** How far a limb is stretched out for the blow number i: under 0 while it is drawn back. */
		float out(int i) {
			float d = t * hit.ticks - hit.at[i];
			// it goes at the pace of the gesture, but comes back in its own time
			if (d > 0) d *= pace;
			if (d <= -3 || d >= 4) return 0;
			// a short pull, a sudden blow that stays out long enough to be seen, and back
			if (d < -2) return -0.5F * Mth.sin(PI / 2 * (d + 3));
			if (d < -0.5F) { float k = (d + 2) / 1.5F; return Mth.lerp(k * k, -0.5F, 1); }
			return d < 1.4F ? 1 : 1 - ease((d - 1.4F) / 2.6F);
		}

		/** The same for the limb that gives the single gesture h, 0 if it has no part in this one. */
		float limb(Hit h) {
			float left = before == null ? 0 : Math.max(0, before.limb(h));
			for (int i = 0; i < hit.at.length; i++) if (hit.part(i) == h) { float now = out(i); return now > 0 ? Math.max(now, left) : left + now; }
			return left;
		}

		/** Nothing left to see of it. */
		boolean over() {
			for (int i = 0; i < hit.at.length; i++) if ((t * hit.ticks - hit.at[i]) * pace < 4) return false;
			return true;
		}
	}

	private static final class Run {
		Hit hit;
		int age, ticks;
		/** A roll that touches no ground. */
		boolean air;

		Pose pose(float pt, Pose before) {
			return new Pose(hit, (age + pt) / ticks, air, Math.min(1, ticks / (float) hit.ticks), before);
		}

		/** Its limbs come back one by one, and may do it while the next blow leaves. */
		boolean lingers() {
			return hit.at.length > 0 && hit.ordinal() <= Hit.QUAD.ordinal() && hit != Hit.SWEEP;
		}
	}

	private static final Map<Integer, Run> RUNS = new HashMap<>(), LAST = new HashMap<>();
	/** The player's own gestures start with the click; the server says the same a moment later. These are still to be confirmed. */
	private static final ArrayDeque<Integer> GUESSED = new ArrayDeque<>();
	private static int chain, idle, waited, rolled;
	private static boolean swept, queued;
	private static final float PI = Mth.PI;
	/** Blocks per tick of a roll. */
	private static final double ROLL = 0.62, PUSH = 0.35;

	private Anims() {}

	static void start(Net.Anim p) {
		var me = Minecraft.getInstance().player;
		if (me != null && me.getId() == p.entity()) {
			if (p.hit() >= 0 && !GUESSED.isEmpty() && GUESSED.peekFirst() == p.hit()) {
				GUESSED.pollFirst();
				if (GUESSED.isEmpty()) place(p.chain());
				return;
			}
			GUESSED.clear();
			queued = false;
			idle = 0;
			place(p.chain());
		}
		if (p.hit() < 0 || p.hit() >= Hit.ALL.length) { RUNS.remove(p.entity()); return; }
		begin(p.entity(), Hit.ALL[p.hit()], p.ticks());
	}

	private static void place(int at) {
		chain = at & 7;
		swept = (at & 8) != 0;
	}

	private static void begin(int entity, Hit h, int ticks) {
		Run r = new Run();
		r.hit = h;
		r.ticks = Math.max(1, ticks);
		r.air = h.roll() && r.ticks >= Fists.FLIP;
		Run old = RUNS.put(entity, r);
		if (old != null && old.lingers()) LAST.put(entity, old);
		if (!r.lingers()) LAST.remove(entity);
	}

	/** A click with charged fists: the gesture starts now, or right after the current one. */
	static void click(Minecraft mc) {
		Run r = RUNS.get(mc.player.getId());
		if (r != null && r.hit.at.length > 0) queued = true;
		else next(mc);
	}

	private static void next(Minecraft mc) {
		queued = false;
		if (idle > 60) place(0);
		idle = 0;
		int[] now = Fists.follow(Hud.magic, chain, swept, mc.player.isShiftKeyDown(), mc.player.getOffhandItem().isEmpty());
		place(now[1] | now[2] << 3);
		guess(mc, Hit.ALL[now[0]], Fists.ticks(Hit.ALL[now[0]], Fists.pace(Hud.magic)));
	}

	/** The hands of the player part after the signs. */
	static void part() {
		var me = Minecraft.getInstance().player;
		if (me == null) return;
		Run r = RUNS.get(me.getId());
		if (r != null && r.hit.sign()) RUNS.remove(me.getId());
	}

	static void guess(Minecraft mc, Hit h, int ticks) {
		if (h.roll()) {
			if (rolled > 0) return;
			rolled = 20;
			queued = false;
		}
		begin(mc.player.getId(), h, ticks);
		GUESSED.addLast(h.ordinal());
		waited = 0;
	}

	static void clear() {
		RUNS.clear();
		LAST.clear();
		GUESSED.clear();
		place(0);
		queued = false;
	}

	static void tick(Minecraft mc) {
		if (mc.isPaused()) return;
		LAST.values().removeIf(r -> { r.age++; return r.pose(0, null).over(); });
		RUNS.entrySet().removeIf(e -> {
			Run r = e.getValue();
			if (++r.age < r.ticks) return false;
			if (r.lingers() && !r.pose(0, null).over()) LAST.put(e.getKey(), r);
			return true;
		});
		if (rolled > 0) rolled--;
		// refused by the server: forgotten
		if (!GUESSED.isEmpty() && ++waited > 30) GUESSED.clear();
		if (mc.player != null) {
			if (!ZenkaiClient.fists()) { queued = false; place(0); }
			if (RUNS.containsKey(mc.player.getId())) idle = 0;
			else if (queued) next(mc);
			else idle++;
		}
		Run own = mc.player == null ? null : RUNS.get(mc.player.getId());
		if (own == null || !own.hit.roll() || own.age > 7) return;
		// the player moves itself: that is how the game works, and it feels immediate
		Vec3 front = Vec3.directionFromRotation(0, mc.player.getYRot()), right = Vec3.directionFromRotation(0, mc.player.getYRot() + 90);
		Vec3 dir = switch (own.hit) {
			case ROLL_BACK -> front.scale(-1);
			case ROLL_LEFT -> right.scale(-1);
			case ROLL_RIGHT -> right;
			default -> front;
		};
		if (own.air) {
			// a somersault only gives a push, and keeps the speed one has
			if (own.age == 1 && !mc.player.isFallFlying()) mc.player.push(dir.x * PUSH, 0, dir.z * PUSH);
			return;
		}
		mc.player.setDeltaMovement(dir.x * ROLL, Math.min(mc.player.getDeltaMovement().y, 0), dir.z * ROLL);
	}

	public static Pose of(int entity, float pt) {
		Run r = RUNS.get(entity);
		Run last = LAST.get(entity);
		Pose before = last == null ? null : last.pose(pt, null);
		return r == null ? before : r.pose(pt, before);
	}

	/** Where a fist is, for the energy around it: 0 = hanging, 1 = stretched out. */
	static float reach(Entity e, float pt, boolean right) {
		Pose p = of(e.getId(), pt);
		if (p == null) return 0;
		return switch (p.hit) {
			case COUNTER_RIGHT -> right ? p.out(0) : 0.8F;
			case COUNTER_LEFT -> right ? 0.8F : p.out(0);
			default -> p.limb(right ? Hit.RIGHT : Hit.LEFT);
		};
	}

	private static float ease(float t) {
		return t * t * (3 - 2 * t);
	}

	public static void apply(HumanoidModel<?> m, Pose p) {
		float t = p.t, pitch = Mth.clamp(m.head.xRot, -1, 1);
		switch (p.hit) {
			case RIGHT, LEFT, DOUBLE, KICK, TRIPLE, QUAD -> {
				// one limb after the other; the rest of the body stays as it was
				punch(m, p.limb(Hit.RIGHT), p.limb(Hit.LEFT), pitch);
				if (p.hit == Hit.QUAD) {
					float s = (t * p.hit.ticks - p.hit.at[2] + 3) / 7;
					if (s > 0 && s < 1) sweep(m, s, Math.min(1, Math.min(s * 5, (1 - s) * 5)));
				}
				kick(m, p.limb(Hit.KICK));
			}
			case SWEEP -> sweep(m, Math.min(1, t / 0.75F), Math.min(1, Math.min(t * 8, (1 - t) * 6)));
			case COUNTER_RIGHT -> counter(m, m.leftArm, m.rightArm, 1, p, pitch);
			case COUNTER_LEFT -> counter(m, m.rightArm, m.leftArm, -1, p, pitch);
			case TATSU -> {
				float open = Math.min(1, Math.min(t * 5, (1 - t) * 5));
				m.root().yRot += t * PI * 6;
				blend(m.rightLeg, open, -0.1F, 0, 1.45F);
				blend(m.leftLeg, open, 0.35F, 0, 0);
				blend(m.rightArm, open, 0, 0, 1.2F);
				blend(m.leftArm, open, 0, 0, -1.2F);
			}
			case ROLL_FRONT -> roll(m, p, 1, 0);
			case ROLL_BACK -> roll(m, p, -1, 0);
			case ROLL_LEFT -> roll(m, p, 0, 1);
			case ROLL_RIGHT -> roll(m, p, 0, -1);
			case SIGN_UP -> sign(m, p, -1.85F, -0.5F, -1.85F, 0.5F);
			case SIGN_RIGHT -> sign(m, p, -1.3F, -1.0F, -1.75F, 0.3F);
			case SIGN_DOWN -> sign(m, p, -0.95F, -0.6F, -0.95F, 0.6F);
			case SIGN_LEFT -> sign(m, p, -1.75F, -0.3F, -1.3F, 1.0F);
		}
	}

	/** How far the hands are in a sign: they open for an instant, then meet. */
	private static float meet(Pose p) {
		return ease(Mth.clamp(p.t * p.hit.ticks / 3, 0, 1));
	}

	private static void sign(HumanoidModel<?> m, Pose p, float rx, float ry, float lx, float ly) {
		float k = meet(p), open = (1 - k) * 0.7F;
		blend(m.rightArm, 1, rx, ry + open, open);
		blend(m.leftArm, 1, lx, ly - open, -open);
	}

	private static void blend(ModelPart part, float k, float x, float y, float z) {
		part.xRot = Mth.lerp(k, part.xRot, x);
		part.yRot = Mth.lerp(k, part.yRot, y);
		part.zRot = Mth.lerp(k, part.zRot, z);
	}

	/** The shoulders turn with the arm that goes. */
	private static void punch(HumanoidModel<?> m, float r, float l, float pitch) {
		float turn = (l - r) * 0.75F;
		m.body.yRot += turn;
		m.rightArm.z += Mth.sin(turn) * 5;
		m.rightArm.x = -Mth.cos(turn) * 5;
		m.leftArm.z -= Mth.sin(turn) * 5;
		m.leftArm.x = Mth.cos(turn) * 5;
		if (r != 0) blend(m.rightArm, Math.abs(r), r > 0 ? -1.57F + pitch : 0.9F, r > 0 ? -0.12F : 0.2F, 0);
		if (l != 0) blend(m.leftArm, Math.abs(l), l > 0 ? -1.57F + pitch : 0.9F, l > 0 ? 0.12F : -0.2F, 0);
	}

	/** The same blows for a body that is not that of a man; null = the arms crossed. */
	public static void arms(ModelPart right, ModelPart left, Pose p) {
		if (p == null) {
			blend(right, 1, -1.5F, -0.7F, 0);
			blend(left, 1, -1.3F, 0.7F, 0);
			return;
		}
		float r = p.limb(Hit.RIGHT), l = p.limb(Hit.LEFT);
		if (r != 0) blend(right, Math.abs(r), r > 0 ? -1.6F : 0.9F, r > 0 ? -0.15F : 0.2F, 0);
		if (l != 0) blend(left, Math.abs(l), l > 0 ? -1.6F : 0.9F, l > 0 ? 0.15F : -0.2F, 0);
	}

	private static void kick(HumanoidModel<?> m, float k) {
		if (k == 0) return;
		m.rightLeg.xRot = Mth.lerp(Math.abs(k), m.rightLeg.xRot, k > 0 ? -1.75F : 0.6F);
		m.leftLeg.xRot = Mth.lerp(Math.abs(k), m.leftLeg.xRot, 0.15F);
		// the whole body leans back, around the feet
		tilt(m, -0.3F * Math.max(0, k));
	}

	private static void tilt(HumanoidModel<?> m, float a) {
		m.root().xRot += a;
		m.root().y += 24 * (1 - Mth.cos(a));
		m.root().z -= 24 * Mth.sin(a);
	}

	/** Down on one leg, the other goes round close to the ground. */
	private static void sweep(HumanoidModel<?> m, float t, float down) {
		m.root().yRot -= PI * 2 * ease(t);
		m.root().y += 6 * down;
		blend(m.rightLeg, down, -1.35F, 0.2F, 0);
		blend(m.leftLeg, down, -0.9F, -0.3F, 0);
		m.leftLeg.y -= 5 * down;
		blend(m.rightArm, down, 0.5F, 0, 0.7F);
		blend(m.leftArm, down, 0.2F, 0, -0.9F);
	}

	private static void counter(HumanoidModel<?> m, ModelPart holds, ModelPart strikes, int side, Pose p, float pitch) {
		// reaches out, pulls in, then the blow
		float t = p.t, pull = Mth.clamp(t / 0.45F, 0, 1), hit = p.out(0);
		punch(m, side > 0 ? hit : 0, side > 0 ? 0 : hit, pitch);
		float end = Math.min(1, (1 - t) * 5);
		blend(holds, end, Mth.lerp(ease(pull), -1.57F + pitch, -0.75F), side * Mth.lerp(ease(pull), 0.1F, 0.45F), 0);
	}

	/** A turn on itself, folded, around the middle of what is folded. */
	private static void roll(HumanoidModel<?> m, Pose p, int front, int side) {
		float t = p.t, a = PI * 2 * ease(t), fold = Math.min(1, Math.min(t * 5, (1 - t) * 5)), middle = 4;
		ModelPart root = m.root();
		if (front != 0) {
			root.xRot = a * front;
			root.z -= middle * Mth.sin(a * front);
		} else {
			root.zRot = a * side;
			root.x += middle * Mth.sin(a * side);
		}
		root.y += middle * (1 - Mth.cos(a)) + (p.air ? 0 : 7 * fold);
		blend(m.rightLeg, fold, -1.9F, 0.1F, 0);
		blend(m.leftLeg, fold, -1.9F, -0.1F, 0);
		blend(m.rightArm, fold, -1.2F, -0.5F, 0);
		blend(m.leftArm, fold, -1.2F, 0.5F, 0);
		m.head.xRot = Mth.lerp(fold, m.head.xRot, 0.9F);
	}

	/** Arms crossed in front of the face. */
	public static void guard(HumanoidModel<?> m) {
		blend(m.rightArm, 1, -1.85F, -0.75F, 0);
		blend(m.leftArm, 1, -1.6F, 0.75F, 0);
	}

	// ---- seen from inside ----

	/** A limb in front of the eyes: where its end is and where it points. x = right, y = up, z = towards the back. */
	public record Limb(Vec3 end, Vec3 dir) {
		Limb to(Limb o, double k) {
			return new Limb(end.lerp(o.end, k), dir.lerp(o.dir, k));
		}

		Limb mirror() {
			return new Limb(new Vec3(-end.x, end.y, end.z), new Vec3(-dir.x, dir.y, dir.z));
		}
	}

	/** All for the right side. */
	private static final Limb REST = limb(0.4, -0.36, -0.64, -0.2, 0.62, -0.75), BACK = limb(0.46, -0.4, -0.42, -0.2, 0.55, -0.8),
		HIT = limb(0.07, -0.13, -1, -0.32, 0.36, -0.88), CROSS = limb(-0.2, -0.13, -0.6, -0.75, 0.62, -0.25), CATCH = limb(0.2, -0.1, -0.85, -0.2, 0.4, -0.9),
		LOW = limb(0.55, -0.62, -0.5, 0, 0.6, -0.8), FOOT = limb(0.06, -0.16, -1.15, -0.06, 0.42, -0.9), FOOT_BACK = limb(0.2, -1.2, -0.4, 0, -0.3, -0.9);

	private static Limb limb(double x, double y, double z, double dx, double dy, double dz) {
		return new Limb(new Vec3(x, y, z), new Vec3(dx, dy, dz));
	}

	/** The right arm in a sign; that of the left one is the same in the mirror of the sign. */
	private static final Limb PRAY = limb(0.045, -0.13, -0.66, -0.34, 0.72, -0.6), FLAT = limb(-0.05, -0.2, -0.6, -0.86, 0.3, -0.4), TALL = limb(0.03, -0.07, -0.68, -0.22, 0.86, -0.45),
		DEEP = limb(0.05, -0.31, -0.62, -0.5, 0.2, -0.84), OPEN = limb(0.24, -0.26, -0.66, -0.25, 0.6, -0.75);

	private static Limb sign(Pose p, boolean right) {
		return OPEN.to(switch (p.hit) {
			case SIGN_UP -> PRAY;
			case SIGN_DOWN -> DEEP;
			case SIGN_RIGHT -> right ? FLAT : TALL;
			default -> right ? TALL : FLAT;
		}, meet(p));
	}

	private static Limb arm(float k) {
		return k < 0 ? REST.to(BACK, -k / 0.6) : REST.to(HIT, k);
	}

	/** Are the arms of the player drawn here rather than by the game. */
	public static boolean own(int id, float pt) {
		return ZenkaiClient.fists() || of(id, pt) != null || ZenkaiClient.pose(id) == FxKind.GUARD;
	}

	public static Limb arm(int id, float pt, boolean right) {
		Pose p = of(id, pt);
		Limb l;
		if (p == null) l = ZenkaiClient.pose(id) == FxKind.GUARD ? right ? CROSS : limb(-0.22, -0.16, -0.68, -0.75, 0.62, -0.25) : REST;
		else if (p.hit.sign()) l = sign(p, right);
		else if (p.hit.roll()) l = REST.to(LOW, Math.min(1, Math.min(p.t * 5, (1 - p.t) * 5)));
		else if (p.hit == Hit.COUNTER_RIGHT || p.hit == Hit.COUNTER_LEFT) {
			if (right == (p.hit == Hit.COUNTER_RIGHT)) l = arm(p.out(0));
			else {
				float pull = Mth.clamp(p.t / 0.45F, 0, 1);
				l = REST.to(HIT.to(CATCH, pull), Math.min(1, Math.min(p.t * 10, (1 - p.t) * 5)));
			}
		} else if (p.hit == Hit.SWEEP || p.hit == Hit.TATSU) l = REST.to(LOW, Math.min(1, Math.min(p.t * 8, (1 - p.t) * 6)));
		else l = arm(p.limb(right ? Hit.RIGHT : Hit.LEFT));
		return right ? l : l.mirror();
	}

	/** Where an arm rests, for the trail of a blow. */
	static Vec3 rest(boolean right) {
		return (right ? REST : REST.mirror()).end();
	}

	/** The leg that strikes, null while it is under the body. */
	public static Limb leg(int id, float pt) {
		Pose p = of(id, pt);
		if (p == null) return null;
		if (p.hit == Hit.TATSU) return round(p.t * 2 % 1, -0.28);
		float low = p.limb(Hit.SWEEP), kick = p.limb(Hit.KICK);
		if (low != 0) {
			int i = p.hit == Hit.QUAD ? 2 : 0;
			return round(Mth.clamp((p.t * p.hit.ticks - p.hit.at[i] + 3) / 7, 0, 1), -0.52);
		}
		return kick > 0.05F ? FOOT_BACK.to(FOOT, kick) : null;
	}

	/** From right to left in front, foot first. */
	private static Limb round(float t, double y) {
		double a = Mth.lerp(t, 1.5, -1.5);
		Vec3 out = new Vec3(Math.sin(a), 0, -Math.cos(a));
		return new Limb(out.scale(1.05).add(0, y, 0), out.add(0, 0.12, 0));
	}

	/** What the eyes do: down in blocks, forward turn and side turn in radians. */
	public static float[] eyes(int id, float pt, float strength) {
		Pose p = of(id, pt);
		if (p == null) return null;
		float fold = Math.min(1, Math.min(p.t * 5, (1 - p.t) * 5)), a = PI * 2 * ease(p.t), low = p.air ? 0 : 0.7F * fold;
		if (strength < 0.2F) a = 0;
		return switch (p.hit) {
			case ROLL_FRONT -> new float[] {low, -a, 0};
			case ROLL_BACK -> new float[] {low, a, 0};
			case ROLL_LEFT -> new float[] {low, 0, a};
			case ROLL_RIGHT -> new float[] {low, 0, -a};
			case SWEEP -> new float[] {0.5F * fold, 0, 0};
			// the head goes a little with the blow: right, left and foot do not feel the same
			default -> new float[] {0, 0.045F * strength * Math.max(0, p.limb(Hit.KICK)), 0.028F * strength * (Math.max(0, p.limb(Hit.LEFT)) - Math.max(0, p.limb(Hit.RIGHT)))};
		};
	}
}
