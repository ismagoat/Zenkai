package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The blood: paid with one's own life, and whoever it touches goes on bleeding. */
final class Blood {
	/** Until when somebody bleeds, in ticks of the world. */
	private static final Map<LivingEntity, Long> BLEEDING = new WeakHashMap<>();

	private Blood() {}

	static void clear() {
		BLEEDING.clear();
	}

	private static float grow(float c, double tap, double full) {
		return (float) Mth.lerp(c, tap, full);
	}

	/** Life a technique takes for a charge: a third of it for a mere tap. */
	static float price(Spell s, float c) {
		return s.charge > 0 ? s.blood() * (0.33F + 0.67F * c) : s.blood();
	}

	/** It hurts, but nobody dies of it. */
	static void pay(ServerPlayer p, float life) {
		if (life <= 0 || free(p) || p instanceof Ghost) return;
		p.setHealth(Math.max(1, p.getHealth() - life));
		fx(p.level(), FxKind.DRIP, newFx(), null, p.position().add(0, 1.1, 0), Vec3.ZERO, 1, Art.SANG.color, 0, 12);
	}

	static boolean bleeds(LivingEntity t) {
		return BLEEDING.getOrDefault(t, 0L) > t.level().getGameTime();
	}

	/** One point each second; a leech drinks part of it. */
	static void bleed(ServerPlayer p, LivingEntity t, int ticks) {
		if (!t.isAlive()) return;
		boolean already = bleeds(t);
		BLEEDING.merge(t, t.level().getGameTime() + ticks, Math::max);
		if (already) return;
		run(p, 1200, k -> {
			if (!t.isAlive() || t.level() != p.level() || !bleeds(t)) return false;
			if (k % 20 == 19) {
				boolean leech = Progress.perk(p, Art.SANG, 35);
				hit(p, t, leech ? 6 : 4);
				if (leech) p.heal(1);
				fx(p.level(), FxKind.DRIP, newFx(), null, t.getBoundingBox().getCenter(), Vec3.ZERO, 1, Art.SANG.color, 0, 12);
			}
			return true;
		}, () -> BLEEDING.remove(t));
	}

	/** Thrown in a fan, one after the other. */
	static void blades(ServerPlayer p, float c, float ruin) {
		boolean more = Progress.perk(p, Art.SANG, 40);
		int n = (int) grow(c, 3, more ? 13 : 9);
		p.swing(InteractionHand.MAIN_HAND, true);
		for (int i = 0; i < n; i++) {
			double turn = Math.toRadians((i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * grow(c, 7, 4));
			later(p, i / 2, () -> {
				Vec3 l = look(p), dir = new Vec3(l.x * Math.cos(turn) - l.z * Math.sin(turn), l.y, l.x * Math.sin(turn) + l.z * Math.cos(turn));
				shoot(p, FxKind.BLOOD, Spells.front(p, 1), dir.scale(2.4), grow(c, 0.45, 0.8), Art.SANG.color, 26, false, null, (at, t) -> {
					if (t != null) {
						hit(p, t, grow(c, 7, 15));
						bleed(p, t, 100);
					}
					carve(p, at, 2.2 * ruin, false);
					fx(p.level(), FxKind.DRIP, newFx(), null, at, Vec3.ZERO, 1, Art.SANG.color, 0, 12);
				});
				sound(p.level(), p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.3F + p.getRandom().nextFloat() * 0.4F);
			});
		}
	}

	/** Hardened around the body: it takes the blows, and cuts whoever gives them. */
	static void armor(ServerPlayer p, Data d) {
		boolean more = Progress.perk(p, Art.SANG, 45);
		int life = more ? 900 : 600;
		stopFx(p.level(), d.crestFx);
		d.crest = life;
		d.crestFx = newFx();
		fx(p.level(), FxKind.CREST, d.crestFx, p, p.position(), Vec3.ZERO, 1, Art.SANG.color, 0, life);
		Domains.effect(p, MobEffects.ABSORPTION, life, more ? 4 : 2);
		Domains.effect(p, MobEffects.RESISTANCE, life, 0);
		sound(p.level(), p.position(), SoundEvents.HONEY_BLOCK_PLACE, 2, 0.5F);
		sound(p.level(), p.position(), SoundEvents.WARDEN_HEARTBEAT, 2, 1.4F);
	}

	/** The armour was struck. */
	static void struck(ServerPlayer p, LivingEntity by) {
		if (by.distanceTo(p) > 6) return;
		with(Spell.BLOOD_ARMOR, () -> later(p, 1, () -> {
			if (!by.isAlive()) return;
			hit(p, by, 9);
			bleed(p, by, 80);
			fx(p.level(), FxKind.THREADS, newFx(), null, p.position().add(0, 1, 0), by.getBoundingBox().getCenter().subtract(p.position().add(0, 1, 0)), new Vec3(0.07, 0, 0), 1, Art.SANG.color, 0, 7);
		}));
	}

	/** One line, faster than the eye: nothing on it stops it but the walls, and those only without the destruction. */
	static void pierce(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Vec3 from = Spells.front(p, 0.8), dir = look(p), to = ruin > 0 ? from.add(dir.scale(80)) : clip(p, from, from.add(dir.scale(80))).getLocation();
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.THREADS, newFx(), null, from, to.subtract(from), new Vec3(grow(c, 0.09, 0.3), 0, 0), 1, Art.SANG.color, 0, 12);
		sound(level, from, SoundEvents.TRIDENT_THROW.value(), grow(c, 1, 3), 0.6F);
		sound(level, from, SoundEvents.WARDEN_SONIC_BOOM, grow(c, 0.4, 2), 1.8F);
		for (LivingEntity e : along(p, from, to, grow(c, 0.3, 0.8))) {
			hit(p, e, grow(c, 22, 120));
			bleed(p, e, 160);
		}
		if (ruin > 0) for (double k = 1; k < 80; k += 1.2) {
			double at = k;
			later(p, (int) (k / 16), () -> carve(p, from.add(dir.scale(at)), 2.4 * ruin, false));
		}
	}
}
