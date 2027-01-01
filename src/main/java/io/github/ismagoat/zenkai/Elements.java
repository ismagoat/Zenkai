package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The further techniques of the elements, and what each of them ends with instead of a domain. As everywhere, c is the
 * power and never breaks a block, ruin is the second stage.
 */
final class Elements {
	private Elements() {}

	private static float grow(float c, double tap, double full) {
		return (float) Mth.lerp(c, tap, full);
	}

	/** The ground under or just above a point, for what runs along it; null = a wall or a hole. */
	private static Vec3 ground(ServerLevel level, Vec3 at, int up, int down) {
		BlockPos pos = BlockPos.containing(at.x, at.y + 0.1, at.z);
		for (int y = up; y >= -down; y--) {
			BlockPos b = pos.above(y - 1);
			if (!level.isLoaded(b)) return null;
			var shape = level.getBlockState(b).getCollisionShape(level, b);
			if (shape.isEmpty()) continue;
			if (!level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()) return null;
			return new Vec3(at.x, b.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
		}
		return null;
	}

	private static void dust(ServerLevel level, Vec3 at, int n, double spread) {
		BlockState s = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
		if (!s.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.x, at.y + 0.2, at.z, n, spread, 0.2, spread, 0.15);
	}

	// ---- lightning ----

	/** The beast of the clouds: the storm gathers while the key is held, then falls where the caster looks. */
	static void kirin(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		LivingEntity t = aimEntity(p, 100, 1.5);
		strike(p, t == null ? aim(p, 100) : t.position(), c, ruin, 1);
		if (c < 1 || !Progress.perk(p, Art.FOUDRE, Progress.MAX)) return;
		// awakened: it strikes twice more, at whoever is left
		for (int i = 1; i <= 2; i++) later(p, 22 * i, () -> {
			List<LivingEntity> near = around(p, p.position(), 40);
			near.removeIf(e -> !foe(p, e));
			near.stream().min(Comparator.comparingDouble(e -> -e.getHealth())).ifPresent(e -> strike(p, e.position(), c, ruin, 0.6F));
		});
	}

	private static void strike(ServerPlayer p, Vec3 at, float c, float ruin, float part) {
		ServerLevel level = p.level();
		fx(level, FxKind.KIRIN, newFx(), null, at, Vec3.ZERO, grow(c, 1, 3), Spell.KIRIN.color, 0, 34);
		sound(level, at, SoundEvents.ENDER_DRAGON_GROWL, 5, 1.7F);
		later(p, 9, () -> {
			float r = grow(c, 4, 13);
			for (int i = 0; i < 6; i++) {
				double a = Math.PI * i / 3;
				Vec3 where = i == 0 ? at : at.add(Math.cos(a) * r * 0.5, 0, Math.sin(a) * r * 0.5);
				later(p, i, () -> Avatar.lightning(level, where));
			}
			blast(p, at, r, grow(c, 18, 150) * part, grow(c, 0.8, 2.4), 10 * ruin, Spell.KIRIN.color);
			for (LivingEntity e : around(p, at, r)) Domains.effect(e, MobEffects.SLOWNESS, 60, 4);
			sound(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 8, 0.6F);
			sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 4, 0.5F);
		});
	}

	// ---- water ----

	/** Runs along the ground, climbs a step, carries away whoever it meets. */
	static void wave(ServerPlayer p, Spell s, float c, float ruin, float length, float half, float height, double speed, float damage) {
		ServerLevel level = p.level();
		if (Progress.perk(p, Art.EAU, s.supreme() ? Progress.MAX : 45)) half *= 1.4F;
		float wide = half;
		Vec3 dir = Spells.flat(p), side = Spells.right(p), step = dir.scale(speed);
		int id = newFx(), life = Math.max(4, (int) (length / speed)), reach = s.supreme() ? 4 : 2;
		Vec3[] pos = {p.position().add(dir.scale(1.5))};
		Set<Entity> done = new HashSet<>();
		p.swing(InteractionHand.MAIN_HAND, true);
		sound(level, pos[0], SoundEvents.PLAYER_SPLASH_HIGH_SPEED, grow(c, 1, 4), s.supreme() ? 0.5F : 0.8F);
		run(p, life, t -> {
			Vec3 to = pos[0].add(step), floor = ground(level, to, reach, 5);
			// nothing to run along: it falls, unless a wall stops it
			if (floor == null && clip(p, pos[0].add(0, reach + 0.5, 0), to.add(0, reach + 0.5, 0)).getType() != net.minecraft.world.phys.HitResult.Type.MISS && ruin == 0) return false;
			boolean bend = floor == null || Math.abs(floor.y - pos[0].y) > 0.01;
			pos[0] = floor == null ? to : floor;
			if (t == 0 || bend || t % 10 == 0) fx(level, FxKind.WAVE, id, null, pos[0].subtract(step.scale(t)), step, new Vec3(height, 0, 0), wide, s.color, t, life);
			Vec3 at = pos[0];
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at.add(0, height / 2, 0), wide * 2 + 4, height + 2, wide * 2 + 4), e -> canHit(p, e))) {
				Vec3 d = e.position().subtract(at);
				if (Math.abs(d.dot(dir)) > 1.2 + speed + e.getBbWidth() / 2 || Math.abs(d.dot(side)) > wide + 0.5) continue;
				e.clearFire();
				if (done.add(e)) hit(p, e, damage);
				move(e, dir.scale(s.supreme() ? 1.25 : 0.95).add(0, 0.22, 0));
			}
			if (ruin > 0 && t % 2 == 0) for (double k = -wide; k <= wide; k += 2.5) carve(p, at.add(side.scale(k)).add(0, 0.8, 0), (s.supreme() ? 3 : 1.7) * ruin, false);
			if (t % 6 == 0) sound(level, at, SoundEvents.PLAYER_SPLASH, grow(c, 1, 3), 0.6F);
			return true;
		}, () -> stopFx(level, id));
	}

	/** A ball of water around one enemy: it can neither move nor breathe. The strong get out sooner. */
	static void prison(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity t = aimEntity(p, 34, 0.8);
		if (t == null) { refund(p, Spell.WATER_PRISON); return; }
		int id = newFx(), life = boss(t) || t instanceof Player ? 60 : 140;
		Vec3 at = t.position().add(0, 0.5, 0);
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.PRISON, id, t, t.position(), Vec3.ZERO, Math.max(t.getBbHeight(), t.getBbWidth()) * 0.75F, Spell.WATER_PRISON.color, 0, life);
		sound(level, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5F, 0.6F);
		run(p, life, k -> {
			if (!t.isAlive() || t.level() != level) return false;
			Vec3 back = at.subtract(t.position());
			// taken away by something else
			if (back.lengthSqr() > 36) return false;
			move(t, back.scale(0.35));
			t.resetFallDistance();
			t.clearFire();
			Domains.effect(t, MobEffects.SLOWNESS, 10, 9);
			Domains.effect(t, MobEffects.WEAKNESS, 10, 4);
			if (t instanceof Mob m) m.getNavigation().stop();
			if (k % 15 == 14) hit(p, t, 6);
			if (k % 20 == 0) sound(level, at, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.5F, 0.8F);
			return true;
		}, () -> {
			stopFx(level, id);
			sound(level, at, SoundEvents.PLAYER_SPLASH, 1.2F, 0.8F);
		});
	}

	// ---- wind ----

	/** Thrown, it opens into a sphere where the wind cuts from everywhere at once. */
	static void shuriken(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		p.swing(InteractionHand.MAIN_HAND, true);
		sound(level, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), grow(c, 1, 4), 1.4F);
		sound(level, p.position(), SoundEvents.ELYTRA_FLYING, 0.6F, 2);
		int color = Spell.RASENSHURIKEN.color;
		shoot(p, FxKind.SHURIKEN, Spells.front(p, 1.5), look(p).scale(1.8), grow(c, 0.4, 1.3), color, 50, false, null, (at, x) -> {
			boolean awake = Progress.perk(p, Art.VENT, Progress.MAX);
			float r = grow(c, 3.5, awake ? 17 : 12);
			int id = newFx(), life = (int) grow(c, 20, 60);
			fx(level, FxKind.VORTEX, id, null, at, Vec3.ZERO, r, color, 0, life);
			sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 1, 4), 1.3F);
			run(p, life, t -> {
				for (LivingEntity e : around(p, at, r)) {
					Vec3 in = at.subtract(e.getBoundingBox().getCenter());
					if (in.length() > 0.8) move(e, in.normalize().scale(0.35));
					if (t % 5 == 0) hit(p, e, grow(c, 4, 13));
				}
				if (t % 5 == 0) sound(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 1.2F + p.getRandom().nextFloat() * 0.6F);
				if (ruin > 0 && t % 4 == 0) carve(p, at, (r * 0.75) * ruin * (t + 4) / life, false);
				return true;
			}, () -> {
				stopFx(level, id);
				if (p.isAlive()) blast(p, at, r, grow(c, 6, 30), grow(c, 1, 2.6), 0, color);
			});
		});
	}

	// ---- earth ----

	/** Spikes come out one after the other, away from the caster. */
	static void spikes(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Vec3 dir = Spells.flat(p), side = Spells.right(p);
		int n = (int) grow(c, 4, 14), rows = Progress.perk(p, Art.TERRE, 45) ? 1 : 0;
		Set<Entity> done = new HashSet<>();
		p.swing(InteractionHand.MAIN_HAND, true);
		Vec3[] last = new Vec3[3];
		run(p, n, t -> {
			for (int row = -rows; row <= rows; row++) {
				Vec3 from = last[row + 1] == null ? p.position().add(dir.scale(0.8)) : last[row + 1];
				Vec3 at = ground(level, from.add(dir.add(side.scale(row * 0.35)).normalize().scale(1.35)), 2, 3);
				if (at == null) continue;
				last[row + 1] = at;
				spike(level, at, dir.scale(0.35).add(0, 1, 0), grow(c, 1.3, 1.9) + 0.09F * t * c);
				for (LivingEntity e : around(p, at.add(0, 1, 0), 1.7)) {
					if (!done.add(e)) continue;
					hit(p, e, grow(c, 10, 40));
					move(e, dir.scale(0.2).add(0, grow(c, 0.45, 0.85), 0));
				}
				carve(p, at, 1.9 * ruin, false);
			}
			return true;
		}, null);
	}

	private static void spike(ServerLevel level, Vec3 at, Vec3 dir, float size) {
		BlockPos under = BlockPos.containing(at.x, at.y - 0.2, at.z);
		int color = level.getBlockState(under).getMapColor(level, under).col;
		fx(level, FxKind.SPIKE, newFx(), null, at, Vec3.ZERO, dir, size, 0xFF000000 | (color == 0 ? 0x8A6A48 : color), 0, 44);
		dust(level, at, 14, 0.4);
		sound(level, at, SoundEvents.ROOTED_DIRT_BREAK, 1.4F, 0.6F);
	}

	/** Two rings run through the ground. Whoever is in the air does not feel them. */
	static void quake(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Vec3 at = p.position();
		float r = grow(c, 6, 18);
		sound(level, at, SoundEvents.WARDEN_EMERGE, grow(c, 1, 3), 0.6F);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), grow(c, 0.7, 3), 0.5F);
		for (int i = 0; i < 2; i++) later(p, i * 12, () -> {
			fx(level, FxKind.QUAKE, newFx(), null, at, Vec3.ZERO, r, Spell.QUAKE.color, 0, 36);
			Set<Entity> done = new HashSet<>();
			run(p, 14, t -> {
				double now = r * (t + 1) / 14;
				for (LivingEntity e : around(p, at, now + 1)) {
					if (!e.onGround() && ground(level, e.position(), 1, 1) == null || !done.add(e)) continue;
					hit(p, e, grow(c, 6, 21));
					Domains.effect(e, MobEffects.SLOWNESS, 60, 3);
					move(e, new Vec3(0, grow(c, 0.25, 0.5), 0));
				}
				for (int k = 0; k < 8; k++) {
					double a = p.getRandom().nextDouble() * Math.PI * 2;
					Vec3 g = ground(level, at.add(Math.cos(a) * now, 0, Math.sin(a) * now), 3, 4);
					if (g == null) continue;
					dust(level, g, 10, 0.5);
					// the ground opens around the caster, never under them
					if (now > 3) carve(p, g, (1 + 1.8 * p.getRandom().nextDouble()) * ruin, false);
				}
				return true;
			}, null);
		});
	}

	/** A black star in the sky: everything falls towards it, then it falls itself. */
	static void chibaku(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		boolean awake = Progress.perk(p, Art.TERRE, Progress.MAX);
		LivingEntity aimed = aimEntity(p, 90, 1);
		Vec3 floor = aimed == null ? aim(p, 90) : aimed.position();
		double high = grow(c, 7, 15);
		Vec3 core = clip(p, floor.add(0, 0.5, 0), floor.add(0, high, 0)).getLocation().add(0, -0.5, 0);
		float r = grow(c, 7, awake ? 26 : 19), rock = grow(c, 1.4, awake ? 7 : 5.5);
		int id = newFx(), life = (int) grow(c, 40, 100);
		fx(level, FxKind.CHIBAKU, id, null, core, Vec3.ZERO, new Vec3(core.y - floor.y, 0, 0), rock, Spell.CHIBAKU.color, 0, life);
		sound(level, core, SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.5F);
		sound(level, core, SoundEvents.END_PORTAL_SPAWN, 1.5F, 0.6F);
		run(p, life, t -> {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(core.lerp(floor, 0.5), r * 2, core.y - floor.y + r, r * 2), e -> canHit(p, e))) {
				Vec3 in = core.subtract(e.getBoundingBox().getCenter());
				if (in.horizontalDistance() > r) continue;
				double near = Math.max(0.2, in.length());
				move(e, near < rock * 0.7 ? in.scale(0.3) : e.getDeltaMovement().scale(0.6).add(in.scale(0.22 / near)));
				e.resetFallDistance();
				if (t % 10 == 9 && near < rock + 1.5) hit(p, e, 5);
			}
			if (ruin > 0 && t % 3 == 0) {
				double a = p.getRandom().nextDouble() * Math.PI * 2, d = r * 0.7 * Math.sqrt(p.getRandom().nextDouble());
				Vec3 g = ground(level, floor.add(Math.cos(a) * d, 0, Math.sin(a) * d), 6, 8);
				if (g != null) { dust(level, g, 20, 1); carve(p, g, 2.6 * ruin, false); }
			}
			if (t % 16 == 0) sound(level, core, SoundEvents.WARDEN_HEARTBEAT, 4, 0.5F);
			return true;
		}, () -> {
			stopFx(level, id);
			if (p.isAlive()) with(Spell.CHIBAKU, () -> fall(p, core, floor, rock, c, ruin, awake));
		});
	}

	private static void fall(ServerPlayer p, Vec3 core, Vec3 floor, float rock, float c, float ruin, boolean awake) {
		ServerLevel level = p.level();
		int id = newFx(), life = Math.max(3, (int) ((core.y - floor.y) / 1.5));
		Vec3 speed = floor.subtract(core).scale(1.0 / life);
		fx(level, FxKind.CHIBAKU, id, null, core, speed, rock, Spell.CHIBAKU.color, 0, life + 1);
		run(p, life, t -> {
			for (LivingEntity e : around(p, core.add(speed.scale(t)), rock + 1)) move(e, speed);
			return true;
		}, () -> {
			stopFx(level, id);
			if (!p.isAlive()) return;
			float r = rock * 2.4F;
			blast(p, floor.add(0, 0.5, 0), r, grow(c, 16, awake ? 190 : 130), grow(c, 1, 2.6), 11 * ruin, Spell.QUAKE.color);
			fx(level, FxKind.QUAKE, newFx(), null, floor, Vec3.ZERO, r * 1.4F, Spell.QUAKE.color, 0, 40);
			fx(level, FxKind.SHOCKWAVE, newFx(), null, floor.add(0, 1, 0), Vec3.ZERO, r * 1.5F, Spell.CHIBAKU.color, 0, 18);
			sound(level, floor, SoundEvents.GENERIC_EXPLODE.value(), 6, 0.4F);
		});
	}
}
