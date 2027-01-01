package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The End: enderman, shulker and dragon in one body. */
final class End {
	private End() {}

	static void cast(ServerPlayer p, Spell s, Data d) {
		ServerLevel level = p.level();
		switch (s) {
			case DODGE -> {
				stopFx(level, d.dodgeFx);
				d.dodge = 400;
				d.dodgeFx = newFx();
				fx(level, FxKind.DODGE, d.dodgeFx, p, p.position(), Vec3.ZERO, 1, s.color, 0, 400);
				sound(level, p.position(), SoundEvents.ENDERMAN_STARE, 0.6F, 1.6F);
			}
			case LEVITATE -> {
				sound(level, p.position(), SoundEvents.SHULKER_SHOOT, 2, 0.8F);
				boolean more = Progress.perk(p, Art.END, 40);
				float r = more ? 9 : 5;
				shoot(p, FxKind.LEVITATE_ORB, Spells.front(p, 1), look(p).scale(1.7), 0.45F, s.color, 45, false, null, (at, t) -> {
					fx(level, FxKind.SHOCKWAVE, newFx(), null, at, Vec3.ZERO, r, s.color, 0, 12);
					sound(level, at, SoundEvents.SHULKER_BULLET_HIT, 2, 0.7F);
					for (LivingEntity e : around(p, at, r)) {
						hit(p, e, 10);
						Domains.effect(e, MobEffects.LEVITATION, 100, 3);
						// then the sky lets go
						if (more) later(p, 60, () -> {
							if (!e.isAlive()) return;
							e.removeEffect(MobEffects.LEVITATION);
							move(e, new Vec3(0, -2.5, 0));
							hit(p, e, 20);
							fx(level, FxKind.BLAST, newFx(), null, e.position(), Vec3.ZERO, 2, s.color, 0, 10);
						});
					}
				});
			}
			case BREATH -> {
				// at the feet of whoever is aimed at, otherwise where the sight stops
				LivingEntity prey = aimEntity(p, 45, 0.5);
				Vec3 at = prey != null ? prey.position() : aim(p, 45);
				boolean more = Progress.perk(p, Art.END, 45);
				float r = more ? 9 : 5.5F;
				int id = newFx(), life = 160;
				fx(level, FxKind.BREATH, id, null, at, Vec3.ZERO, r, s.color, 0, life);
				sound(level, p.position(), SoundEvents.ENDER_DRAGON_SHOOT, 2, 0.8F);
				run(p, life, t -> {
					if (t >= 10 && t % 10 == 0) for (LivingEntity e : around(p, at, r)) if (hit(p, e, 7) && more) p.heal(1);
					if (t % 40 == 20) sound(level, at, SoundEvents.DRAGON_FIREBALL_EXPLODE, 0.6F, 0.5F);
					return true;
				}, () -> stopFx(level, id));
			}
			default -> throw new IllegalStateException(s.id);
		}
	}

	/** Gone before the blow lands. Always true: even without a free spot, the blow misses. */
	static boolean dodge(ServerPlayer p) {
		ServerLevel level = p.level();
		RandomSource r = p.getRandom();
		Vec3 old = p.position();
		for (int i = 0; i < 24; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = 4 + r.nextDouble() * 5;
			Vec3 from = old.add(Math.cos(a) * d, 2, Math.sin(a) * d);
			var ground = clip(p, from, from.add(0, -6, 0));
			if (ground.getType() == HitResult.Type.MISS || !level.getFluidState(ground.getBlockPos().above()).isEmpty()) continue;
			Vec3 to = Spells.room(p, ground.getLocation());
			if (to == null || to.distanceTo(old) < 3) continue;
			fx(level, FxKind.BLINK, newFx(), null, old, Vec3.ZERO, 1, Spell.DODGE.color, 0, 10);
			p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), false);
			p.resetFallDistance();
			fx(level, FxKind.BLINK, newFx(), null, to, Vec3.ZERO, 1, Spell.DODGE.color, 0, 10);
			break;
		}
		sound(level, old, SoundEvents.ENDERMAN_TELEPORT, 1, 1.2F);
		return true;
	}
}
