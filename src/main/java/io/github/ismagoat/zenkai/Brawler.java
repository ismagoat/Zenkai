package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.warden.SonicBoom;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A creature that has energy in its fists, only around somebody whose chakras are open: one zombie in ten, every evoker,
 * and the iron golems and wardens that are after such a player.
 */
public final class Brawler {
	private static final int ONE_IN = 10, COLOR = 0xFFB4FF6A;
	private static final double NEAR = 32, FAR = 48, REACH = 2.9;

	/** pace = how much longer their gestures last than those of a player: time to step back, roll or guard. lift = how high the last blow sends its target. */
	private enum Kind {
		ZOMBIE(9, REACH, 2, 0), EVOKER(8, REACH, 1.8F, 0.15F), GOLEM(15, 3.7, 2, 0.55F), WARDEN(26, 4.1, 1.7F, 0.35F);

		final float damage, pace, lift;
		final double reach;

		Kind(float damage, double reach, float pace, float lift) {
			this.damage = damage;
			this.reach = reach;
			this.pace = pace;
			this.lift = lift;
		}

		static Kind of(Mob m) {
			return m instanceof IronGolem ? GOLEM : m instanceof Warden ? WARDEN : m instanceof Evoker ? EVOKER : ZOMBIE;
		}

		boolean big() {
			return this == GOLEM || this == WARDEN;
		}
	}
	private static final Map<UUID, Brawler> LIVE = new HashMap<>();

	private final Mob mob;
	private final int fx = newFx();
	private final Kind kind;
	private int rest = 20, stun, chain, guard, bolt = 40;

	private Brawler(Mob mob) {
		this.mob = mob;
		kind = Kind.of(mob);
	}

	public static boolean is(LivingEntity e) {
		return !LIVE.isEmpty() && LIVE.containsKey(e.getUUID());
	}

	static void clear() {
		LIVE.clear();
		BOLTS.clear();
	}

	static void stun(LivingEntity e, int ticks) {
		Brawler b = LIVE.get(e.getUUID());
		if (b == null) return;
		b.stun = ticks;
		b.guard = b.chain = 0;
	}

	static void wake(Mob m) {
		LIVE.putIfAbsent(m.getUUID(), new Brawler(m));
	}

	private static boolean after(Mob m) {
		return m.getTarget() instanceof ServerPlayer p && Magic.awake(p);
	}

	private static boolean chosen(Mob m) {
		if (Servants.of(m) != null || !m.isAlive()) return false;
		if (m instanceof IronGolem || m instanceof Warden) return after(m);
		return m instanceof Evoker || (m.getType() == EntityType.ZOMBIE || m.getType() == EntityType.HUSK) && !m.isBaby() && m.getMainHandItem().isEmpty()
			&& Math.floorMod(m.getUUID().hashCode(), ONE_IN) == 0;
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers())
			if (Magic.awake(p) && !p.isSpectator()) for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(NEAR), Brawler::chosen)) wake(m);
		BOLTS.removeIf(b -> !b.fly());
		if (LIVE.isEmpty()) return;
		for (Brawler b : new ArrayList<>(LIVE.values())) if (!b.tick()) {
			LIVE.remove(b.mob.getUUID());
			Fists.cancel(b.mob);
			if (b.mob.level() instanceof ServerLevel level) stopFx(level, b.fx);
		}
	}

	private boolean tick() {
		if (!mob.isAlive() || mob.isRemoved() || !(mob.level() instanceof ServerLevel level)) return false;
		// against anything else they fight as they always did
		if (kind.big() && Fists.strike(mob) == null && !after(mob)) return false;
		if (mob.tickCount % 20 == 0 && (!mob.getMainHandItem().isEmpty()
			|| level.players().stream().noneMatch(p -> Magic.awake(p) && !p.isSpectator() && p.distanceToSqr(mob) < FAR * FAR))) return false;
		if (mob.tickCount % 10 == 0) fx(level, FxKind.FISTS, fx, mob, mob.position(), Vec3.ZERO, 1, COLOR, mob.tickCount % 1000, mob.tickCount % 1000 + 14);
		if (guard > 0) guard--;
		if (stun > 0) { stun--; return true; }
		Fists.Strike s = Fists.strike(mob);
		LivingEntity target = mob.getTarget();
		if (s != null) {
			s.t++;
			int blow = s.lands();
			if (blow >= 0 && !land(level, mob, s, blow, target, kind.damage, 0, COLOR, kind.reach)) chain = 0;
			else if (blow == s.hit.at.length - 1 && s.hit.combo && kind.lift > 0 && target != null) move(target, target.getDeltaMovement().add(0, kind.lift, 0));
			if (s.t >= s.ticks) Fists.cancel(mob);
			return true;
		}
		if (kind == Kind.EVOKER) bolt(level, target);
		if (rest > 0) { rest--; return true; }
		if (target == null || !target.isAlive() || mob.isNoAi() || guard > 0 || mob.distanceTo(target) > kind.reach - 0.3 || !mob.hasLineOfSight(target)) return true;
		var r = mob.getRandom();
		Hit h = chain == 1 ? Hit.LEFT : chain == 2 ? r.nextBoolean() || kind != Kind.ZOMBIE ? Hit.DOUBLE : Hit.SWEEP : Hit.RIGHT;
		chain = (chain + 1) % 3;
		rest = chain == 0 ? 22 + r.nextInt(14) : 4;
		Fists.begin(mob, h, kind.pace);
		// its scream waits as long as it has its fists
		if (mob instanceof Warden w) SonicBoom.setCooldown(w, 40);
		sound(level, mob.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, 0.7F);
		return true;
	}

	/** From afar, a ball slow enough to be stepped aside from. */
	private void bolt(ServerLevel level, LivingEntity target) {
		if (bolt > 0) { bolt--; return; }
		if (target == null || !target.isAlive() || mob.distanceTo(target) < 5 || mob.distanceTo(target) > 24 || !mob.hasLineOfSight(target)) return;
		bolt = 45 + mob.getRandom().nextInt(25);
		Vec3 from = mob.getEyePosition().add(0, -0.4, 0), speed = target.getBoundingBox().getCenter().subtract(from).normalize().scale(0.95);
		Fists.anim(mob, Hit.RIGHT, 12);
		sound(level, from, SoundEvents.BLAZE_SHOOT, 1, 1.6F);
		BOLTS.add(new Bolt(level, mob, newFx(), from, speed));
		fx(level, FxKind.KI, BOLTS.getLast().fx, null, from, speed, 0.4F, COLOR, 0, 40);
	}

	private static final class Bolt {
		final ServerLevel level;
		final Mob owner;
		final int fx;
		final Vec3 speed;
		Vec3 at;
		int t;

		Bolt(ServerLevel level, Mob owner, int fx, Vec3 at, Vec3 speed) {
			this.level = level;
			this.owner = owner;
			this.fx = fx;
			this.at = at;
			this.speed = speed;
		}

		boolean fly() {
			Vec3 to = at.add(speed);
			var h = level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
			if (h.getType() != HitResult.Type.MISS) to = h.getLocation();
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, to).inflate(0.4), e -> e != owner && e.isAlive() && !(e instanceof Raider) && !(e instanceof Vex))) {
				e.hurtServer(level, level.damageSources().mobAttack(owner), 8);
				return burst(e.getBoundingBox().getCenter());
			}
			at = to;
			return h.getType() != HitResult.Type.MISS || ++t >= 40 ? burst(at) : true;
		}

		private boolean burst(Vec3 where) {
			stopFx(level, fx);
			Engine.fx(level, FxKind.IMPACT, newFx(), null, where, speed.normalize(), 1.2F, COLOR, 0, 8);
			sound(level, where, SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.8F);
			return false;
		}
	}

	private static final java.util.List<Bolt> BOLTS = new ArrayList<>();

	static boolean land(ServerLevel level, Mob mob, Fists.Strike s, int blow, Entity target, float damage, float pierces, int color) {
		return land(level, mob, s, blow, target, damage, pierces, color, REACH);
	}

	/** One blow of a gesture, for all those who are not players. pierces = what the armour does not stop. Returns false if it finds nobody. */
	static boolean land(ServerLevel level, Mob mob, Fists.Strike s, int blow, Entity target, float damage, float pierces, int color, double reach) {
		Hit part = s.hit.part(blow);
		Vec3 to = target == null ? Vec3.ZERO : target.position().subtract(mob.position());
		boolean front = to.horizontalDistanceSqr() < 0.4 || Vec3.directionFromRotation(0, mob.getYHeadRot()).dot(to.horizontal().normalize()) > 0.3;
		// a sweep goes under whoever jumps
		if (!(target instanceof LivingEntity t) || !t.isAlive() || mob.distanceTo(t) > reach || !front || Math.abs(to.y) > 2 || part == Hit.SWEEP && to.y > 0.4) {
			if (blow == s.hit.at.length - 1) s.missed = true;
			sound(level, mob.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 0.8F);
			return false;
		}
		// the second blow of a chain comes too soon for the game
		if (blow > 0 || mob instanceof Boss) t.invulnerableTime = 0;
		if (!t.hurtServer(level, level.damageSources().mobAttack(mob), damage * s.hit.power[blow])) return true;
		if (pierces > 0 && t.isAlive()) {
			t.invulnerableTime = 0;
			t.hurtServer(level, level.damageSources().source(VOID_DAMAGE, mob, mob), pierces * s.hit.power[blow]);
		}
		Vec3 dir = to.horizontal().lengthSqr() < 1e-4 ? Vec3.ZERO : to.horizontal().normalize();
		fx(level, FxKind.IMPACT, newFx(), null, t.getBoundingBox().getCenter().subtract(dir.scale(0.3)), dir, s.hit.combo ? 1.3F : 0.8F, color, 0, 8);
		sound(level, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.8F);
		if (part == Hit.SWEEP) Domains.effect(t, net.minecraft.world.effect.MobEffects.SLOWNESS, 20, 3);
		return true;
	}

	/** It sometimes crosses its arms: part of the blow is lost on them. */
	public static float guard(LivingEntity e, float amount) {
		Brawler b = LIVE.get(e.getUUID());
		if (b == null || amount <= 0 || b.stun > 0) return amount;
		if (b.guard == 0 && Fists.strike(e) == null && e.getRandom().nextInt(4) == 0) {
			b.guard = 16;
			fx((ServerLevel) e.level(), FxKind.GUARD, newFx(), e, e.position(), Vec3.ZERO, 1.6F, COLOR, 0, 16);
		}
		return b.guard > 0 ? amount * 0.4F : amount;
	}
}
