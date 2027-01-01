package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The light: dazzle, outrun, mislead. */
final class Light {
	private Light() {}

	static void cast(ServerPlayer p, Spell s) {
		switch (s) {
			case FLASHBANG -> flashbang(p);
			case HASTE -> haste(p);
			case HOLOGRAM -> hologram(p);
			default -> throw new IllegalStateException(s.id);
		}
	}

	private static void flashbang(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 at = p.getEyePosition();
		boolean more = Progress.perk(p, Art.LUMIERE, 40);
		float r = more ? 30 : 20;
		fx(level, FxKind.FLASH, newFx(), p, at, Vec3.ZERO, r, Spell.FLASHBANG.color, 0, 14);
		sound(level, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 4, 1.2F);
		sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 4, 2);
		for (LivingEntity e : around(p, at, r)) {
			if (!foe(p, e) || !e.hasLineOfSight(p)) continue;
			hit(p, e, more ? 24 : 12);
			Domains.effect(e, MobEffects.BLINDNESS, 120, 0);
			Domains.effect(e, MobEffects.SLOWNESS, 120, 2);
			if (e instanceof Mob m) run(p, 120, t -> {
				// staggers about without seeing anybody
				m.setTarget(null);
				if (t == 0) m.getNavigation().stop();
				return m.isAlive();
			}, null);
		}
	}

	private static void haste(ServerPlayer p) {
		ServerLevel level = p.level();
		int life = p instanceof Ghost ? 140 : 300, id = newFx();
		fx(level, FxKind.HASTE, id, p, p.position(), Vec3.ZERO, 1, Spell.HASTE.color, 0, life);
		fx(level, FxKind.SHOCKWAVE, newFx(), null, p.position().add(0, 1, 0), Vec3.ZERO, 30, Spell.HASTE.color, 0, 20);
		sound(level, p.position(), SoundEvents.BEACON_POWER_SELECT, 2, 2);
		Domains.effect(p, MobEffects.SPEED, life, 5);
		Domains.effect(p, MobEffects.HASTE, life, 3);
		Domains.effect(p, MobEffects.JUMP_BOOST, life, 1);
		// a master of light does not slow time down, but stops it
		int slow = Progress.perk(p, Art.LUMIERE, 45) ? 9 : 3;
		run(p, life, t -> {
			if (t % 20 == 0) for (LivingEntity e : around(p, p.position(), 50)) if (foe(p, e)) Domains.effect(e, MobEffects.SLOWNESS, 40, slow);
			return true;
		}, () -> stopFx(level, id));
	}

	/** Stands still and shines: whoever was after the caster goes for it. */
	private static void hologram(ServerPlayer p) {
		ServerLevel level = p.level();
		Mannequin m = Spells.copy(p, p.position());
		if (m == null) { refund(p, Spell.HOLOGRAM); return; }
		int life = 400, id = newFx();
		fx(level, FxKind.HOLOGRAM, id, m, m.position(), Vec3.ZERO, 1, Spell.HOLOGRAM.color, 0, life);
		sound(level, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 1.5F);
		run(p, life, t -> {
			if (!m.isAlive()) return false;
			// light cannot be broken
			m.setHealth(m.getMaxHealth());
			if (t % 5 == 0) for (Mob e : level.getEntitiesOfClass(Mob.class, AABB.ofSize(m.position(), 96, 64, 96))) if (e.getTarget() == p) e.setTarget(m);
			return true;
		}, () -> {
			stopFx(level, id);
			Spells.vanish(level, m);
		});
	}
}
