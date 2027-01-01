package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The law: every blow has a price. */
final class Judgement {
	private static final int HALF_MINUTE = 600, SENTENCE = 1200;
	/** A blow sent back must not be sent back in turn. */
	private static boolean echo;

	private Judgement() {}

	static void cast(ServerPlayer p, Spell s, Data d) {
		ServerLevel level = p.level();
		switch (s) {
			case MIRROR -> {
				// cast again before the end: what is owed is paid now
				if (d.mirror > 0) giveBack(p, d);
				stopFx(level, d.mirrorFx);
				d.mirror = HALF_MINUTE;
				d.owed.clear();
				d.mirrorFx = newFx();
				fx(level, FxKind.MIRROR, d.mirrorFx, p, p.position(), Vec3.ZERO, 1, s.color, 0, HALF_MINUTE);
				sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.7F);
			}
			case DEFENSE -> {
				stopFx(level, d.defenseFx);
				d.defense = HALF_MINUTE;
				d.defenseFx = newFx();
				wrath(p, d);
				sound(level, p.position(), SoundEvents.SHIELD_BLOCK.value(), 2, 0.6F);
			}
			case REQUIEM -> requiem(p, d);
			default -> throw new IllegalStateException(s.id);
		}
	}

	private static void wrath(ServerPlayer p, Data d) {
		fx(p.level(), FxKind.WRATH, d.defenseFx, p, p.position(), Vec3.ZERO, d.anger, Spell.DEFENSE.color, 0, d.defense);
	}

	static void tick(ServerPlayer p, Data d) {
		if (d.mirror > 0 && --d.mirror == 0) with(Spell.MIRROR, () -> giveBack(p, d));
		if (d.defense > 0 && --d.defense == 0) {
			d.anger = 0;
			stopFx(p.level(), d.defenseFx);
		}
	}

	/** base = the strength of the blow, before armour and protection. */
	static void struck(ServerPlayer p, Data d, LivingEntity from, float base) {
		if (echo) return;
		if (d.mirror > 0) d.owed.merge(from, base, Float::sum);
		if (d.defense > 0) {
			d.anger = Math.min(3, d.anger + 1);
			Domains.effect(p, MobEffects.SPEED, d.defense, d.anger - 1);
			Domains.effect(p, MobEffects.STRENGTH, d.defense, d.anger - 1);
			wrath(p, d);
			sound(p.level(), p.position(), SoundEvents.RAVAGER_ROAR, 0.6F, 0.9F + 0.2F * d.anger);
		}
		if (Progress.has(p, Art.JUGEMENT)) with(Spell.MIRROR, () -> back(p, from, base * (Progress.perk(p, Art.JUGEMENT, 35) ? 0.5F : 0.25F)));
	}

	private static void back(ServerPlayer p, LivingEntity to, float damage) {
		echo = true;
		try { hitExact(p, to, damage); }
		finally { echo = false; }
	}

	private static void giveBack(ServerPlayer p, Data d) {
		stopFx(p.level(), d.mirrorFx);
		float times = Progress.perk(p, Art.JUGEMENT, 40) ? 2 : 1;
		d.owed.forEach((t, damage) -> {
			if (t.level() != p.level() || !t.isAlive()) return;
			back(p, t, damage * times);
			fx(p.level(), FxKind.VERDICT, newFx(), null, t.position(), Vec3.ZERO, t.getBbWidth(), Spell.MIRROR.color, 0, 20);
		});
		if (!d.owed.isEmpty()) sound(p.level(), p.position(), SoundEvents.BELL_BLOCK, 3, 0.7F);
		d.owed.clear();
	}

	/** Every monster that hears it dies a minute later (half a minute for a master), if it is still around. In the court, at once. */
	private static void requiem(ServerPlayer p, Data d) {
		ServerLevel level = p.level();
		double r = 100;
		List<LivingEntity> heard = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(p.position(), r * 2, r * 2, r * 2),
			t -> (t instanceof Enemy || t instanceof Boss || p instanceof Ghost) && canHit(p, t) && t.distanceTo(p) < r));
		if (heard.isEmpty()) { refund(p, Spell.REQUIEM); return; }
		int id = newFx(), sentenced = p instanceof Ghost ? 400 : Progress.perk(p, Art.JUGEMENT, 45) ? SENTENCE / 2 : SENTENCE;
		fx(level, FxKind.REQUIEM, id, p, p.position(), Vec3.ZERO, 40, Spell.REQUIEM.color, 0, sentenced);
		sound(level, p.position(), SoundEvents.BELL_BLOCK, 6, 0.5F);
		boolean[] done = {false};
		Runnable sentence = () -> {
			if (done[0]) return;
			done[0] = true;
			d.requiem = null;
			int shown = 0;
			for (LivingEntity t : heard) {
				if (!t.isAlive() || t.level() != level || t.distanceTo(p) > r) continue;
				if (shown++ < 40) fx(level, FxKind.VERDICT, newFx(), null, t.position(), Vec3.ZERO, Math.max(0.8F, t.getBbWidth()), Spell.REQUIEM.color, 0, 24);
				// a sentence is no fight: it teaches nothing
				execute(p, t, false);
			}
			sound(level, p.position(), SoundEvents.BELL_RESONATE, 6, 0.5F);
		};
		d.requiem = sentence;
		run(p, sentenced, t -> {
			if (done[0] || d.requiem != sentence) return false;
			if (t % 200 == 0 || t > sentenced - 100 && t % 20 == 0) sound(level, p.position(), SoundEvents.BELL_BLOCK, 4, 0.5F + 0.4F * t / sentenced);
			if (t == sentenced - 1) sentence.run();
			return true;
		}, () -> stopFx(level, id));
	}
}
