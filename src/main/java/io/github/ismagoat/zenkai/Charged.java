package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;
import static io.github.ismagoat.zenkai.Spells.*;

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
		FxKind kind = switch (s) {
			case RED -> FxKind.RED_CHARGE;
			case PURPLE -> FxKind.PURPLE_CHARGE;
			case KAMEHAMEHA -> FxKind.KAME_CHARGE;
			case GENKIDAMA -> FxKind.GENKI_CHARGE;
			case RASENGAN -> FxKind.RASENGAN;
			case CHIDORI -> FxKind.CHIDORI;
			case KATON -> FxKind.KATON_CHARGE;
			case SHINRA_TENSEI -> FxKind.CHARGE;
			default -> FxKind.HAND_CHARGE;
		};
		if (t % 3 == 0) fx(p.level(), kind, fxId, p, p.position(), Vec3.ZERO, stage, s.color, t, t + 8);
		if (t == 5) sound(p.level(), p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 1, 1.4F);
		if (t % 14 == 13) sound(p.level(), p.position(), s == Spell.CHIDORI ? SoundEvents.FIREWORK_ROCKET_TWINKLE : SoundEvents.BEACON_AMBIENT, 1.5F, 0.8F + stage / 2);
		if (s == Spell.GENKIDAMA) data(p).noFall = 60;
	}

	static void release(ServerPlayer p, Spell s, float c, float ruin) {
		switch (s) {
			case BLUE -> blue(p, c, ruin);
			case RED -> {
				Vec3 from = front(p, 1.2);
				sound(p.level(), from, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.6, 3), grow(c, 1.9, 1.2));
				shoot(p, FxKind.RED_ORB, from, p.getLookAngle().scale(2.4), grow(c, 0.3, 1.3), s.color, 40, false, null,
					(at, t) -> blast(p, at, grow(c, 3, 13), grow(c, 12, 60), grow(c, 1.8, 4.5), 8 * ruin, s.color));
			}
			case PURPLE -> purple(p, c, ruin);
			case DISMANTLE -> {
				int cuts = c < 0.3F ? 1 : c < 1 ? 3 : 5;
				for (int i = 0; i < cuts; i++) later(p, i * 3, () -> slash(p, c, ruin));
			}
			case KAMEHAMEHA -> kamehameha(p, c, ruin);
			case KI_BLAST -> {
				boolean main = p.tickCount % 2 == 0;
				Vec3 from = front(p, 0.9).add(right(p).scale(main ? 0.45 : -0.45)), dir = aim(p, 60).subtract(from);
				dir = dir.lengthSqr() < 4 ? p.getLookAngle() : dir.normalize();
				p.swing(main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);
				sound(p.level(), from, SoundEvents.BLAZE_SHOOT, grow(c, 0.7, 3), grow(c, 1.8, 0.8));
				shoot(p, FxKind.KI, from, dir.scale(2.4), grow(c, 0.3, 1.8), s.color, 40, false, null,
					(at, t) -> blast(p, at, grow(c, 1.8, 9), grow(c, 7, 48), grow(c, 0.4, 2.5), 6 * ruin, s.color));
			}
			case GENKIDAMA -> genkidama(p, c, ruin);
			case RASENGAN -> rasengan(p, c, ruin);
			case CHIDORI -> chidori(p, c, ruin);
			case KATON -> {
				sound(p.level(), p.position(), SoundEvents.GHAST_SHOOT, grow(c, 0.8, 3), grow(c, 1.1, 0.5));
				float size = grow(c, 0.6, 2.8);
				shoot(p, FxKind.FIREBALL, front(p, 0.8 + size), p.getLookAngle().scale(1.2), size, s.color, 60, false, null, (at, t) -> {
					float r = grow(c, 3, 11);
					blast(p, at, r, grow(c, 10, 42), grow(c, 0.6, 1.8), 6 * ruin, s.color);
					for (LivingEntity e : around(p, at, r)) e.igniteForSeconds(grow(c, 3, 10));
					scatterFire(p, at, 8, (int) (40 * ruin));
				});
			}
			case SHINRA_TENSEI -> shinraTensei(p, c, ruin);
			default -> throw new IllegalStateException(s + " has no charge");
		}
	}

	private static void blue(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Vec3 at = aim(p, 24).subtract(p.getLookAngle().scale(1.2)).add(0, 0.8, 0);
		int id = newFx(), life = (int) grow(c, 30, 90);
		double reach = grow(c, 7, 20), crush = grow(c, 2, 4.5);
		fx(level, FxKind.BLUE_ORB, id, null, at, Vec3.ZERO, grow(c, 0.5, 2.1), Spell.BLUE.color, 0, life);
		sound(level, at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, grow(c, 1, 0.5));
		run(p, life, t -> {
			for (Entity e : level.getEntities(p, AABB.ofSize(at, reach * 2, reach * 2, reach * 2))) {
				boolean living = e instanceof LivingEntity l && canHit(p, l);
				if (!living && !(e instanceof ItemEntity) && !(e instanceof Projectile)) continue;
				Vec3 in = at.subtract(e.getBoundingBox().getCenter());
				double dist = in.length();
				if (dist > reach) continue;
				if (dist > 0.4) move(e, e.getDeltaMovement().scale(0.55).add(in.scale((0.12 + 0.9 / Math.max(1, dist)) * 0.6 / dist)));
				if (living && dist < crush && t % 5 == 0) hit(p, (LivingEntity) e, grow(c, 3, 8));
			}
			if (t % 8 == 6) carve(p, at, 6 * ruin * (t + 8) / life, false);
			if (t % 14 == 0) sound(level, at, SoundEvents.RESPAWN_ANCHOR_AMBIENT, 2, 0.5F);
			return true;
		}, () -> {
			stopFx(level, id);
			if (p.isAlive()) blast(p, at, grow(c, 3, 8), grow(c, 8, 34), 0.4, 7 * ruin, Spell.BLUE.color);
		});
	}

	private static void purple(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		float size = grow(c, 0.6, 4.2);
		Vec3 from = front(p, 0.8 + size), speed = p.getLookAngle().scale(1.5);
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

	private static void slash(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		float half = grow(c, 1.3, 7);
		Vec3 look = p.getLookAngle(), from = front(p, 1);
		double range = Math.max(1, aim(p, 34).distanceTo(from));
		// a charged cut goes on through what it hits
		if (ruin > 0) range = Math.min(40, range + 3 + 14 * ruin);
		int id = newFx();
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.SLASH, id, null, from, look.scale(3), half, Spell.DISMANTLE.color, 0, (int) Math.ceil(range / 3) + 1);
		sound(level, from, SoundEvents.PLAYER_ATTACK_SWEEP, grow(c, 1, 3), grow(c, 1.8, 0.7) + p.getRandom().nextFloat() * 0.2F);
		for (LivingEntity t : along(p, from, from.add(look.scale(range)), Math.max(1.2, half * 0.6))) {
			hit(p, t, grow(c, 9, 24));
			fx(level, FxKind.SLASH_HIT, newFx(), null, t.getBoundingBox().getCenter(), Vec3.ZERO, t.getBbHeight() * grow(c, 1, 1.8), Spell.DISMANTLE.color, 0, 7);
		}
		if (ruin == 0) return;
		Vec3 blade = Shapes.blade(look.normalize(), id);
		for (double k = 2; k < range; k += 0.7) {
			// the cut opens up as it flies, so it does not dig right under the caster
			double w = half * Math.min(1, k / 8);
			for (double s = -w; s <= w; s += 0.7) carve(p, from.add(look.scale(k)).add(blade.scale(s)), grow(ruin, 0.75, 1.1), false);
		}
	}

	private static void kamehameha(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		int id = newFx(), life = (int) grow(c, 12, 70);
		float r = grow(c, 0.25, 2.6);
		sound(level, p.position(), SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.8, 4), grow(c, 1.6, 0.8));
		if (c > 0.5F) sound(level, p.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 3, 1.3F);
		fx(level, FxKind.KAME_BEAM, id, p, p.position(), Vec3.ZERO, r, Spell.KAMEHAMEHA.color, 0, life);
		run(p, life, k -> {
			Vec3 from = front(p, 1), look = p.getLookAngle();
			BlockHitResult h = clip(p, from, from.add(look.scale(Math.min(90, 6.0 * (k + 1)))));
			Vec3 to = h.getLocation();
			if (k % 4 == 0) for (LivingEntity e : along(p, from, to, Math.max(0.5, r))) {
				hit(p, e, grow(c, 5, 26));
				move(e, look.scale(grow(c, 0.4, 2)).add(0, 0.1, 0));
			}
			if (h.getType() != HitResult.Type.MISS) {
				if (k % 2 == 0) carve(p, to, 6.5 * ruin, false);
				if (k % 6 == 0) blast(p, to, grow(c, 2.6, 6), grow(c, 4, 14), grow(c, 0.4, 1.4), 0, Spell.KAMEHAMEHA.color);
			}
			if (k % 8 == 4) sound(level, p.position(), SoundEvents.BEACON_AMBIENT, 3, 2);
			p.resetFallDistance();
			return true;
		}, () -> stopFx(level, id));
	}

	/** Only bursts when its middle meets something, or it would explode on the thrower's own ground. */
	private static void genkidama(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		float r = Shapes.genki(c);
		int color = Spell.GENKIDAMA.color, life = 100, id = newFx();
		Vec3 from = p.position().add(0, 3.2 + r, 0), speed = aim(p, 100).subtract(from).normalize().scale(1.3);
		if (c > 0.5F) sound(level, from, SoundEvents.WITHER_SPAWN, 2, 1.4F);
		fx(level, FxKind.GENKI, id, null, from, speed, r, color, 0, life);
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
			blast(p, pos[0], 3 + r * 2.8, grow(c, 14, 150), grow(c, 1, 3.5), 14 * ruin, color);
			fx(level, FxKind.SHOCKWAVE, newFx(), null, pos[0], Vec3.ZERO, 3 + r * 4.5F, color, 0, 20);
			sound(level, pos[0], SoundEvents.DRAGON_FIREBALL_EXPLODE, grow(c, 1, 6), grow(c, 1.2, 0.5));
		});
	}

	private static void rasengan(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		int id = newFx(), dash = (int) grow(c, 10, 22);
		fx(level, FxKind.RASENGAN, id, p, p.position(), p.getLookAngle(), c, Spell.RASENGAN.color, 0, dash + 8);
		sound(level, p.position(), SoundEvents.ELYTRA_FLYING, 0.4F, 2);
		data(p).noFall = 100;
		run(p, dash + 8, t -> {
			Vec3 look = p.getLookAngle(), reach = front(p, 1.6);
			if (t < dash) move(p, look.scale(1.25));
			var touched = around(p, reach, grow(c, 1.8, 2.8));
			boolean wall = clip(p, p.getEyePosition(), reach).getType() != HitResult.Type.MISS;
			if (touched.isEmpty() && !wall) return true;
			move(p, look.scale(-0.4).add(0, 0.25, 0));
			for (LivingEntity e : touched) hit(p, e, grow(c, 8, 30));
			blast(p, reach, grow(c, 2.5, 10), grow(c, 8, 60), grow(c, 1.2, 4), 7.5 * ruin, Spell.RASENGAN.color);
			sound(level, reach, SoundEvents.WIND_CHARGE_BURST.value(), 2, grow(c, 1.2, 0.5));
			return false;
		}, () -> stopFx(level, id));
	}

	private static void chidori(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		int id = newFx(), dash = (int) grow(c, 6, 17);
		fx(level, FxKind.CHIDORI, id, p, p.position(), p.getLookAngle(), c, Spell.CHIDORI.color, 0, dash + 6);
		sound(level, p.position(), SoundEvents.TRIDENT_THUNDER.value(), grow(c, 0.7, 3), 1.5F);
		Set<Entity> done = new HashSet<>();
		data(p).noFall = 100;
		run(p, dash + 6, t -> {
			if (t % 3 == 0) sound(level, p.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.2F, 1.8F);
			if (t < dash) {
				move(p, p.getLookAngle().scale(1.9));
				carve(p, front(p, 2), 3 * ruin, false);
			} else if (t == dash) move(p, p.getLookAngle().scale(0.3));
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
		double r = grow(c, 6, 24);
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
			if (living) hit(p, (LivingEntity) e, (float) (grow(c, 8, 50) * f));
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
