package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;
import static io.github.ismagoat.zenkai.Spells.*;

import io.github.ismagoat.zenkai.Engine.Data;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Attacks whose strength depends on how long the key was held, in two stages one after the other.
 * c, the power, goes from 0 to 1 without ever breaking a block. Only then ruin goes from 0 to 1: the attack
 * hits enemies just as hard, but now it also tears up the terrain.
 */
final class Charged {
	private Charged() {}

	private static float grow(float c, double tap, double full) {
		return (float) Mth.lerp(c, tap, full);
	}

	/** While the key is held. stage: 0 to 1 = power, 1 to 2 = destruction. */
	static void hold(ServerPlayer p, Spell s, int fxId, float stage, int t) {
		if (s == Spell.BLUE && !(p instanceof Ghost)) { lead(p, data(p), fxId, stage, t); return; }
		if (s.domain()) {
			// the circle on the ground is what the domain will cover
			if (t % 3 == 0) fx(p.level(), FxKind.SEAL, fxId, p, p.position(), Vec3.ZERO, Domains.reach(p, s, Math.min(1, stage)), s.color, t, t + 8);
			if (t % 10 == 0) sound(p.level(), p.position(), SoundEvents.BEACON_AMBIENT, 2, 0.6F + stage);
			return;
		}
		FxKind kind = switch (s) {
			case RED -> FxKind.RED_CHARGE;
			case PURPLE -> FxKind.PURPLE_CHARGE;
			case KAMEHAMEHA -> FxKind.KAME_CHARGE;
			case GENKIDAMA -> FxKind.GENKI_CHARGE;
			case SUN -> FxKind.SUN_CHARGE;
			case KIRIN -> FxKind.KIRIN_CHARGE;
			case RASENSHURIKEN -> FxKind.SHURIKEN_CHARGE;
			case RASENGAN -> FxKind.RASENGAN;
			case CHIDORI -> FxKind.CHIDORI;
			case KATON -> FxKind.KATON_CHARGE;
			case SHINRA_TENSEI, QUAKE, TSUNAMI -> FxKind.CHARGE;
			case MAGIC -> FxKind.MAGIC_CHARGE;
			default -> FxKind.HAND_CHARGE;
		};
		if (t % 3 == 0) fx(p.level(), kind, fxId, p, p.position(), Vec3.ZERO, stage, s.color, t, t + 8);
		if (t == 5) sound(p.level(), p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 1, 1.4F);
		if (t % 14 == 13) sound(p.level(), p.position(), s.art == Art.FOUDRE ? SoundEvents.FIREWORK_ROCKET_TWINKLE : SoundEvents.BEACON_AMBIENT, 1.5F, 0.8F + stage / 2);
		if (s == Spell.GENKIDAMA || s == Spell.SUN) data(p).noFall = 60;
	}

	static void release(ServerPlayer p, Spell s, float c, float ruin) {
		if (s.domain()) { Domains.cast(p, s, c); return; }
		switch (s) {
			case BLUE -> blue(p, c, ruin);
			case RED -> {
				Vec3 from = front(p, 1.2);
				sound(p.level(), from, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.6, 3), grow(c, 1.9, 1.2));
				red(p, c, ruin, from);
				if (c >= 1 && Progress.perk(p, Art.INFINI, 40)) later(p, 7, () -> red(p, c, ruin, front(p, 1.2)));
			}
			case PURPLE -> purple(p, c, ruin);
			case DISMANTLE -> dismantle(p, c, ruin);
			case FLURRY -> {
				int cuts = c < 0.3F ? 1 : c < 1 ? 3 : 5;
				for (int i = 0; i < cuts; i++) later(p, i * 3, () -> slash(p, c, ruin, grow(c, 9, 24), Engine.look(p)));
			}
			case KAMEHAMEHA -> beam(p, s, FxKind.KAME_BEAM, c, ruin, 2.6, 26, Progress.perk(p, Art.ENERGIE, 45));
			case LASER -> beam(p, s, FxKind.KAME_BEAM, c, ruin, 1.5, 24, false);
			case BLACK_LASER -> beam(p, s, FxKind.BLACK_BEAM, c, ruin, 2, 30, false);
			case FIRE -> Avatar.fire(p, c, ruin);
			case WIND -> Avatar.wind(p, c, ruin);
			case THUNDER -> Avatar.thunder(p, c, ruin);
			case MAGIC -> Avatar.magic(p, c, ruin);
			case KI_BLAST -> {
				boolean main = p.tickCount % 2 == 0;
				kiBlast(p, c, ruin, main);
				if (Progress.perk(p, Art.ENERGIE, 40)) kiBlast(p, c, ruin, !main);
			}
			case GENKIDAMA -> genkidama(p, s, FxKind.GENKI, c, ruin);
			case SUN -> genkidama(p, s, FxKind.SUN, c, ruin);
			case KIRIN -> Elements.kirin(p, c, ruin);
			case WAVE -> Elements.wave(p, s, c, ruin, grow(c, 8, 26), grow(c, 2.5, 6), grow(c, 1.6, 3.6), 0.9, grow(c, 8, 34));
			case TSUNAMI -> Elements.wave(p, s, c, ruin, grow(c, 16, 64), grow(c, 5, 17), grow(c, 3, 11), 1.2, grow(c, 16, 120));
			case RASENSHURIKEN -> Elements.shuriken(p, c, ruin);
			case SPIKES -> Elements.spikes(p, c, ruin);
			case QUAKE -> Elements.quake(p, c, ruin);
			case CHIBAKU -> Elements.chibaku(p, c, ruin);
			case RASENGAN -> rasengan(p, c, ruin);
			case CHIDORI -> chidori(p, c, ruin);
			case KATON -> {
				sound(p.level(), p.position(), SoundEvents.GHAST_SHOOT, grow(c, 0.8, 3), grow(c, 1.1, 0.5));
				float size = grow(c, 0.6, 2.8);
				// a master breathes three of them
				int n = c >= 1 && Progress.perk(p, Art.FEU, 45) ? 3 : 1;
				for (int i = 0; i < n; i++) later(p, i * 6, () -> shoot(p, FxKind.FIREBALL, front(p, 0.8 + size), look(p).scale(1.2), size, s.color, 60, false, null, (at, t) -> {
					float r = grow(c, 3, 11);
					blast(p, at, r, grow(c, 10, 42), grow(c, 0.6, 1.8), 6 * ruin, s.color);
					for (LivingEntity e : around(p, at, r)) e.igniteForSeconds(grow(c, 3, 10));
					scatterFire(p, at, 8, (int) (40 * ruin));
				}));
			}
			case SHINRA_TENSEI -> shinraTensei(p, c, ruin);
			case BLOOD_BLADES -> Blood.blades(p, c, ruin);
			case PIERCING_BLOOD -> Blood.pierce(p, c, ruin);
			default -> throw new IllegalStateException(s + " has no charge");
		}
	}

	private static void red(ServerPlayer p, float c, float ruin, Vec3 from) {
		shoot(p, FxKind.RED_ORB, from, look(p).scale(2.4), grow(c, 0.3, 1.3), Spell.RED.color, 40, false, null,
			(at, t) -> blast(p, at, grow(c, 3, 13), grow(c, 12, 60), grow(c, 1.8, 4.5), 8 * ruin, Spell.RED.color));
	}

	private static void kiBlast(ServerPlayer p, float c, float ruin, boolean main) {
		int color = Spell.KI_BLAST.color;
		Vec3 from = front(p, 0.9).add(right(p).scale(main ? 0.45 : -0.45)), dir = aim(p, 60).subtract(from);
		dir = dir.lengthSqr() < 4 ? look(p) : dir.normalize();
		p.swing(main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);
		sound(p.level(), from, SoundEvents.BLAZE_SHOOT, grow(c, 0.7, 3), grow(c, 1.8, 0.8));
		shoot(p, FxKind.KI, from, dir.scale(2.4), grow(c, 0.3, 1.8), color, 40, false, null,
			(at, t) -> blast(p, at, grow(c, 1.8, 9), grow(c, 7, 48), grow(c, 0.4, 2.5), 6 * ruin, color));
	}

	/** Where a blue is wanted: just before what the crosshair points at. */
	private static Vec3 spot(ServerPlayer p) {
		return aim(p, 24).subtract(look(p).scale(1.2)).add(0, 0.8, 0);
	}

	/** It appears on whoever is aimed at, otherwise where the sight stops. */
	private static Vec3 birth(ServerPlayer p) {
		LivingEntity first = aimEntity(p, 24, 0.6);
		return first != null ? first.getBoundingBox().getCenter() : spot(p);
	}

	private static double reach(float c) {
		return grow(c, 7, 20);
	}

	/** While the key is held the blue is already there: it grows, and goes where the crosshair goes. */
	private static void lead(ServerPlayer p, Data d, int fxId, float stage, int t) {
		float c = Math.min(1, stage);
		if (d.orb == null) {
			d.orb = birth(p);
			d.orbSpeed = Vec3.ZERO;
			sound(p.level(), d.orb, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 1);
		}
		Vec3 go = spot(p).subtract(d.orb);
		// it gains and loses speed little by little: that is what it keeps once let go
		d.orbSpeed = d.orbSpeed.lerp(go.scale(Math.min(0.5, 1.5 / Math.max(0.1, go.length()))), 0.45);
		d.orb = d.orb.add(d.orbSpeed);
		fx(p.level(), FxKind.BLUE_ORB, fxId, p, d.orb, Vec3.ZERO, grow(c, 0.5, 2.1), Spell.BLUE.color, t, t + 8);
		pull(p, d.orb, d.orbSpeed, c, t);
		// it digs its way: often enough to leave nothing between two bites, even at full speed
		if (stage > 1 && t % 4 == 0 && Progress.perk(p, Art.INFINI, Progress.BLUE_RUIN)) carve(p, d.orb, 6 * (stage - 1) * Progress.ruin(p, Spell.BLUE), false);
		if (t % 14 == 0) sound(p.level(), d.orb, SoundEvents.RESPAWN_ANCHOR_AMBIENT, 2, 0.5F);
	}

	/** Everything comes to it, and what it already holds leaves with it; a keeper is too strong for that. */
	private static void pull(ServerPlayer p, Vec3 at, Vec3 along, float c, int t) {
		double reach = reach(c), crush = grow(c, 2, 4.5);
		for (Entity e : p.level().getEntities(p, AABB.ofSize(at, reach * 2, reach * 2, reach * 2))) {
			boolean living = e instanceof LivingEntity l && canHit(p, l);
			if (!living && !(e instanceof ItemEntity) && !(e instanceof Projectile)) continue;
			Vec3 in = at.subtract(e.getBoundingBox().getCenter());
			double dist = in.length();
			if (dist > reach) continue;
			if (along != Vec3.ZERO && dist < crush + 2 && !(e instanceof Boss)) move(e, along.add(in.scale(0.35)));
			else if (dist > 0.4) move(e, e.getDeltaMovement().scale(0.55).add(in.scale((0.12 + 0.9 / Math.max(1, dist)) * 0.6 / dist)));
			if (living && dist < crush && t % 5 == 0) hit(p, (LivingEntity) e, grow(c, 3, 8));
		}
	}

	/** Let go, it goes on the way it was going, slower and slower, then bursts. */
	private static void blue(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Data d = data(p);
		Vec3[] pos = {d.orb != null ? d.orb : birth(p)}, speed = {d.orb != null ? d.orbSpeed.scale(Math.clamp((d.holdTicks - 4) / 10.0, 0, 1)) : Vec3.ZERO}; // a mere tap stays where it was aimed
		d.orb = null;
		int id = newFx(), life = (int) grow(c, 30, 90);
		float size = grow(c, 0.5, 2.1);
		fx(level, FxKind.BLUE_ORB, id, null, pos[0], Vec3.ZERO, size, Spell.BLUE.color, 0, life);
		sound(level, pos[0], SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, grow(c, 1, 0.5));
		run(p, life, t -> {
			if (speed[0].lengthSqr() > 1e-4) {
				Vec3 to = pos[0].add(speed[0]);
				// it slides along what is in its way
				if (clip(p, pos[0], to.add(speed[0].normalize().scale(0.6))).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
					Vec3 flat = new Vec3(speed[0].x, 0, speed[0].z);
					boolean free = flat.lengthSqr() > 1e-4 && clip(p, pos[0], pos[0].add(flat.normalize().scale(flat.length() + 0.6))).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
					speed[0] = free ? flat : Vec3.ZERO;
				}
				pos[0] = pos[0].add(speed[0]);
				speed[0] = speed[0].scale(0.965);
				if (level.isLoaded(net.minecraft.core.BlockPos.containing(pos[0]))) fx(level, FxKind.BLUE_ORB, id, null, pos[0], Vec3.ZERO, size, Spell.BLUE.color, t, life);
			}
			pull(p, pos[0], speed[0].lengthSqr() > 1e-4 ? speed[0] : Vec3.ZERO, c, t);
			if (t % 8 == 6) carve(p, pos[0], 6 * ruin * (t + 8) / life, false);
			if (t % 14 == 0) sound(level, pos[0], SoundEvents.RESPAWN_ANCHOR_AMBIENT, 2, 0.5F);
			return true;
		}, () -> {
			stopFx(level, id);
			if (p.isAlive() && p.level() == level) blast(p, pos[0], grow(c, 3, 8), grow(c, 8, 34), 0.4, 7 * ruin, Spell.BLUE.color);
		});
	}

	private static void purple(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		float size = grow(c, 0.6, Progress.perk(p, Art.INFINI, 45) ? 5.9 : 4.2);
		Vec3 from = front(p, 0.8 + size), speed = look(p).scale(1.5);
		p.swing(InteractionHand.MAIN_HAND, true);
		sound(level, from, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 1, 4), grow(c, 1.2, 0.5));
		// flies through everything; without ruin the blocks stay whole behind it
		if (c > 0.5F) sound(level, from, SoundEvents.LIGHTNING_BOLT_THUNDER, 4, 0.6F);
		int[] n = {0};
		shoot(p, FxKind.PURPLE_ORB, from, speed, size, Spell.PURPLE.color, 70, true, (at, x) -> {
			if (ruin > 0) carve(p, at, grow(ruin, 1.2, size * 1.25), true);
			if (n[0]++ % 4 == 0) for (LivingEntity t : around(p, at, Math.max(2, size * 1.4))) hit(p, t, grow(c, 24, 80));
			if (n[0] % 5 == 0) sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.8, 3), 0.5F);
		}, (at, t) -> { });
	}

	// ---- dismantle ----

	/** A cut ready to leave. stroke = both ends of what was drawn, null for a plain one. */
	record Cut(float c, float ruin, Vec3[] stroke, Vec3 look) {}

	/** Blocks a cut flies in a tick, ticks a master's cut waits for the next one, and what two of them together are worth. */
	private static final double SPEED = 4.9;
	private static final int WAIT = 7;
	private static final float TOGETHER = 1.25F;

	/** From level 45 a cut waits for a moment: if the key is pressed again at once, both leave together. */
	private static void dismantle(ServerPlayer p, float c, float ruin) {
		Data d = data(p);
		Cut cut = new Cut(c, ruin, d.stroke, Engine.look(p)), first = d.first;
		d.stroke = null;
		if (first != null) {
			drop(p, d);
			launch(p, first, TOGETHER);
			launch(p, cut, TOGETHER);
			sound(p.level(), p.getEyePosition(), SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.4, 1.4), 1.7F);
		} else if (p instanceof Ghost || !Progress.perk(p, Art.TRANCHANT, 45)) launch(p, cut, 1);
		else {
			d.first = cut;
			d.waiting = WAIT;
			d.waitFx = newFx();
			sound(p.level(), p.getEyePosition(), SoundEvents.TRIDENT_RETURN, 0.8F, 1.8F);
		}
	}

	/** While the first cut waits. */
	static void waiting(ServerPlayer p, Data d) {
		if (d.first == null) return;
		if (d.holding == Spell.DISMANTLE) return;
		if (--d.waiting <= 0) {
			Cut cut = d.first;
			drop(p, d);
			with(Spell.DISMANTLE, () -> launch(p, cut, 1));
		} else fx(p.level(), FxKind.HAND_CHARGE, d.waitFx, p, p.position(), Vec3.ZERO, cutSize(d.first), Spell.DISMANTLE.color, p.tickCount % 1000, p.tickCount % 1000 + 6);
	}

	private static float cutSize(Cut cut) {
		return cut.c + cut.ruin;
	}

	static void drop(ServerPlayer p, Data d) {
		if (d.first == null) return;
		d.first = null;
		stopFx(p.level(), d.waitFx);
	}

	private static void launch(ServerPlayer p, Cut cut, float force) {
		float damage = force * (p instanceof Ghost ? grow(cut.c, 12, 55) : grow(cut.c, 16, 80));
		if (cut.stroke == null) slash(p, cut.c, cut.ruin, damage, cut.look);
		else cut(p, cut.c, cut.ruin, damage, cut.stroke[0], cut.stroke[1]);
	}

	/** How far a cut goes if nothing stops it. */
	private static double range(ServerPlayer p, float c) {
		return p instanceof Ghost ? grow(c, 20, 34) : grow(c, 45, 80);
	}

	/** A charged cut goes on through what it hits. */
	private static double through(ServerPlayer p, double range, float ruin) {
		return ruin <= 0 ? range : p instanceof Ghost ? Math.min(40, range + 3 + 14 * ruin) : Math.min(96, range + 3 + 30 * ruin);
	}

	private static void slash(ServerPlayer p, float c, float ruin, float damage, Vec3 look) {
		ServerLevel level = p.level();
		float half = grow(c, 1.3, 7);
		Vec3 eye = p.getEyePosition(), from = eye.add(look);
		double range = through(p, Math.max(1, clip(p, eye, eye.add(look.scale(range(p, c)))).getLocation().distanceTo(from)), ruin);
		int id = newFx(), ticks = (int) Math.ceil(range / SPEED);
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.SLASH, id, null, from, look.scale(SPEED), half, Spell.DISMANTLE.color, 0, ticks + 1);
		sound(level, from, SoundEvents.PLAYER_ATTACK_SWEEP, grow(c, 1, 3), grow(c, 1.8, 0.7) + p.getRandom().nextFloat() * 0.2F);
		Vec3 blade = Shapes.blade(look.normalize(), id);
		Set<Entity> done = new HashSet<>();
		run(p, ticks, t -> {
			double near = t * SPEED, far = Math.min(range, near + SPEED);
			for (LivingEntity e : along(p, from.add(look.scale(Math.max(0, near - 1))), from.add(look.scale(far)), Math.max(1.2, half * 0.6))) {
				if (!done.add(e)) continue;
				hit(p, e, damage);
				fx(level, FxKind.SLASH_HIT, newFx(), null, e.getBoundingBox().getCenter(), Vec3.ZERO, e.getBbHeight() * grow(c, 1, 1.8), Spell.DISMANTLE.color, 0, 7);
			}
			if (ruin > 0) for (double k = near; k < far; k += 0.7) {
				if (k < 2) continue;
				// the cut opens up as it flies, so it does not dig right under the caster
				double w = half * Math.min(1, k / 8);
				for (double s = -w; s <= w; s += 0.7) carve(p, from.add(look.scale(k)).add(blade.scale(s)), grow(ruin, 0.75, 1.1), false);
			}
			return true;
		}, null);
	}

	/** The cut drawn by the player: everything between the two directions, as far as it is not stopped by a wall. */
	private static void cut(ServerPlayer p, float c, float ruin, float damage, Vec3 a, Vec3 b) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition(), mid = a.add(b).normalize();
		double half = Math.acos(Mth.clamp(a.dot(mid), -1, 1)), range = range(p, c), most = 0;
		int n = Mth.clamp((int) Math.ceil(2 * half * through(p, range, ruin) / 0.7), 2, 240);
		Vec3 side = b.subtract(a).scale(0.5 / Math.cos(half)), blade = side.normalize();
		Vec3[] rays = new Vec3[n + 1];
		double[] ends = new double[n + 1];
		for (int i = 0; i <= n; i++) {
			rays[i] = mid.add(side.scale(2.0 * i / n - 1)).normalize();
			ends[i] = through(p, clip(p, eye, eye.add(rays[i].scale(range))).getLocation().distanceTo(eye), ruin);
			most = Math.max(most, ends[i]);
		}
		int ticks = (int) Math.ceil(most / SPEED);
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.CUT, newFx(), null, eye, mid.scale(SPEED), side, c, Spell.DISMANTLE.color, 0, ticks + 1);
		sound(level, eye, SoundEvents.PLAYER_ATTACK_SWEEP, grow(c, 1, 3), grow(c, 1.6, 0.6));
		Set<Entity> done = new HashSet<>();
		run(p, ticks, t -> {
			double near = t * SPEED, far = near + SPEED, back = Math.max(0, near - 1);
			AABB zone = new AABB(eye.add(mid.scale(back)), eye.add(mid.scale(far)));
			for (int i = 0; i <= n; i++) if (ends[i] > back) zone = zone.minmax(new AABB(eye.add(rays[i].scale(back)), eye.add(rays[i].scale(Math.min(far, ends[i])))));
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone.inflate(0.5), e -> canHit(p, e) && !done.contains(e))) {
				AABB box = e.getBoundingBox().inflate(0.35);
				boolean touched = t == 0 && box.contains(eye);
				for (int i = 0; i <= n && !touched; i++) {
					if (ends[i] <= back) continue;
					Vec3 from = eye.add(rays[i].scale(back));
					touched = box.contains(from) || box.clip(from, eye.add(rays[i].scale(Math.min(far, ends[i])))).isPresent();
				}
				if (!touched) continue;
				done.add(e);
				hit(p, e, damage);
				fx(level, FxKind.SLASH_HIT, newFx(), null, e.getBoundingBox().getCenter(), Vec3.ZERO, blade, e.getBbHeight() * grow(c, 1.2, 2), Spell.DISMANTLE.color, 0, 8);
			}
			if (ruin > 0) for (double k = near; k < far; k += 0.7) {
				if (k < 2) continue;
				// close to the caster the rays are packed: one in a few is enough
				int step = Math.max(1, (int) (0.7 * n / (2 * half * k + 1e-3)));
				for (int i = 0; i <= n; i += step) if (ends[i] > k) carve(p, eye.add(rays[i].scale(k)), grow(ruin, 0.75, 1.1), false);
			}
			return true;
		}, null);
	}

	private static void beam(ServerPlayer p, Spell s, FxKind kind, float c, float ruin, double wide, double strong, boolean more) {
		double width = more ? wide * 1.4 : wide, damage = more ? strong * 1.4 : strong;
		ServerLevel level = p.level();
		int id = newFx(), life = (int) grow(c, 12, 70);
		float r = grow(c, 0.25, width);
		sound(level, p.position(), SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.8, 4), grow(c, 1.6, 0.8));
		if (c > 0.5F) sound(level, p.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 1.3F);
		fx(level, kind, id, p, p.position(), Vec3.ZERO, r, s.color, 0, life);
		run(p, life, k -> {
			Vec3 from = front(p, 1), look = Engine.look(p);
			BlockHitResult h = clip(p, from, from.add(look.scale(Math.min(90, 6.0 * (k + 1)))));
			Vec3 to = h.getLocation();
			if (k % 4 == 0) for (LivingEntity e : along(p, from, to, Math.max(0.5, r))) {
				hit(p, e, grow(c, damage / 5, damage));
				if (kind == FxKind.BLACK_BEAM) e.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1, false, false));
				move(e, look.scale(grow(c, 0.4, 2)).add(0, 0.1, 0));
			}
			if (h.getType() != HitResult.Type.MISS) {
				if (k % 2 == 0) carve(p, to, 6.5 * ruin, false);
				if (k % 6 == 0) blast(p, to, grow(c, 2.6, 6), grow(c, 4, 14), grow(c, 0.4, 1.4), 0, s.color);
			}
			if (k % 8 == 4) sound(level, p.position(), SoundEvents.BEACON_AMBIENT, 3, 2);
			p.resetFallDistance();
			return true;
		}, () -> stopFx(level, id));
	}

	/** Only bursts when its middle meets something, or it would explode on the thrower's own ground. */
	private static void genkidama(ServerPlayer p, Spell s, FxKind kind, float c, float ruin) {
		ServerLevel level = p.level();
		float r = Shapes.genki(c);
		int color = s.color, life = 100, id = newFx();
		Vec3 from = p.position().add(0, 3.2 + r, 0), speed = aim(p, 100).subtract(from).normalize().scale(1.3);
		if (c > 0.5F) sound(level, from, SoundEvents.WITHER_SPAWN, 2, 1.4F);
		fx(level, kind, id, null, from, speed, r, color, 0, life);
		Vec3[] pos = {from};
		run(p, life, t -> {
			Vec3 n = pos[0].add(speed);
			if (!level.isLoaded(BlockPos.containing(n))) return false;
			if (t % 3 == 0) for (LivingEntity e : around(p, n, r)) hit(p, e, 8);
			BlockHitResult h = clip(p, pos[0], n);
			if (h.getType() == HitResult.Type.MISS) { pos[0] = n; return true; }
			pos[0] = h.getLocation();
			return false;
		}, () -> {
			stopFx(level, id);
			if (!p.isAlive()) return;
			boolean awake = Progress.perk(p, s.art, Progress.MAX);
			blast(p, pos[0], 3 + r * 2.8, grow(c, 14, 150) * (awake ? 2 : 1), grow(c, 1, 3.5), 14 * ruin, color);
			if (s == Spell.SUN) {
				for (LivingEntity e : around(p, pos[0], 3 + r * 2.8)) e.igniteForSeconds(grow(c, 4, 12));
				scatterFire(p, pos[0], 14, (int) (90 * ruin));
			}
			// awakened: the sphere falls back as a rain of ki
			if (awake && s == Spell.GENKIDAMA && c >= 1) for (int i = 0; i < 10; i++) {
				double a = Math.PI * 2 * i / 10, d = 10 + 8 * p.getRandom().nextDouble();
				Vec3 at = pos[0].add(Math.cos(a) * d, 26, Math.sin(a) * d);
				later(p, 12 + i * 3, () -> shoot(p, FxKind.KI, at, new Vec3(0, -1.6, 0), 1.2F, color, 40, false, null,
					(where, t) -> blast(p, where, 6, 30, 1, 3 * ruin, color)));
			}
			fx(level, FxKind.SHOCKWAVE, newFx(), null, pos[0], Vec3.ZERO, 3 + r * 4.5F, color, 0, 20);
			sound(level, pos[0], SoundEvents.DRAGON_FIREBALL_EXPLODE, grow(c, 1, 6), grow(c, 1.2, 0.5));
		});
	}

	private static void rasengan(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		// a master throws the whole wind with it
		float more = Progress.perk(p, Art.VENT, 45) ? 1.5F : 1;
		int id = newFx(), dash = (int) grow(c, 10, 22);
		fx(level, FxKind.RASENGAN, id, p, p.position(), look(p), c, Spell.RASENGAN.color, 0, dash + 8);
		sound(level, p.position(), SoundEvents.ELYTRA_FLYING, 0.4F, 2);
		data(p).noFall = 100;
		run(p, dash + 8, t -> {
			Vec3 look = Engine.look(p), reach = front(p, 1.6);
			if (t < dash) move(p, look.scale(1.25));
			var touched = around(p, reach, grow(c, 1.8, 2.8));
			boolean wall = clip(p, p.getEyePosition(), reach).getType() != HitResult.Type.MISS;
			if (touched.isEmpty() && !wall) return true;
			move(p, look.scale(-0.4).add(0, 0.25, 0));
			for (LivingEntity e : touched) hit(p, e, grow(c, 8, 30) * more);
			blast(p, reach, grow(c, 2.5, 10) * more, grow(c, 8, 60) * more, grow(c, 1.2, 4), 7.5 * ruin, Spell.RASENGAN.color);
			sound(level, reach, SoundEvents.WIND_CHARGE_BURST.value(), 2, grow(c, 1.2, 0.5));
			return false;
		}, () -> stopFx(level, id));
	}

	private static void chidori(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		int id = newFx(), dash = (int) grow(c, 6, Progress.perk(p, Art.FOUDRE, 40) ? 26 : 17);
		fx(level, FxKind.CHIDORI, id, p, p.position(), look(p), c, Spell.CHIDORI.color, 0, dash + 6);
		sound(level, p.position(), SoundEvents.TRIDENT_THUNDER.value(), grow(c, 0.7, 3), 1.5F);
		Set<Entity> done = new HashSet<>();
		data(p).noFall = 100;
		run(p, dash + 6, t -> {
			if (t % 3 == 0) sound(level, p.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2F, 1.8F);
			if (t < dash) {
				move(p, look(p).scale(1.9));
				carve(p, front(p, 2), 3 * ruin, false);
			} else if (t == dash) move(p, look(p).scale(0.3));
			for (LivingEntity e : around(p, front(p, 1), grow(c, 2, 3.5))) {
				if (!done.add(e)) continue;
				hit(p, e, grow(c, 14, 60));
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 5, false, false));
				fx(level, FxKind.BLAST, newFx(), null, e.getBoundingBox().getCenter(), Vec3.ZERO, grow(c, 1.5, 3.5), Spell.CHIDORI.color, 0, 10);
				sound(level, e.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5F, 1.4F);
			}
			return true;
		}, () -> stopFx(level, id));
	}

	private static void shinraTensei(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Vec3 at = p.position().add(0, 1, 0);
		boolean awake = Progress.perk(p, Art.VENT, Progress.MAX);
		double r = grow(c, 6, awake ? 40 : 24);
		fx(level, FxKind.SHOCKWAVE, newFx(), null, at, Vec3.ZERO, (float) r, Spell.SHINRA_TENSEI.color, 0, 16);
		sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 1, 4), grow(c, 1, 0.5));
		if (c > 0.5F) sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5F);
		for (Entity e : level.getEntities(p, AABB.ofSize(at, r * 2, r * 2, r * 2))) {
			boolean living = e instanceof LivingEntity l && canHit(p, l);
			if (!living && !(e instanceof Projectile) && !(e instanceof ItemEntity)) continue;
			Vec3 out = e.getBoundingBox().getCenter().subtract(at);
			double dist = out.length();
			if (dist > r) continue;
			double f = 1 - 0.7 * dist / r;
			if (living) hit(p, (LivingEntity) e, (float) (grow(c, 8, awake ? 100 : 50) * f));
			move(e, (dist < 0.1 ? new Vec3(0, 1, 0) : out.scale(1 / dist)).scale(grow(c, 2, 5) * f).add(0, 0.7 * f, 0));
		}
		// the ground sinks around the caster, who stays standing on a small pillar
		int feet = p.getBlockY();
		BlockPos own = p.blockPosition();
		carve(p, at, 12 * ruin, false, s -> true, feet);
		double sink = 3 * ruin;
		for (int i = 0; ruin > 0 && i < 40; i++) {
			double a = Math.PI * 2 * i / 40;
			for (double d = 3 + sink; d < 11 * ruin; d += 2)
				carve(p, Vec3.atBottomCenterOf(own).add(Math.cos(a) * d, 0, Math.sin(a) * d), sink, false);
		}
	}
}
