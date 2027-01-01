package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The first technique of each element, and what the five make together. */
final class Avatar {
	private Avatar() {}

	static void cast(ServerPlayer p, Spell s) {
		if (s == Spell.WATER) water(p);
		else wall(p);
	}

	/** The picture and the noise only: the damage is up to the caller. */
	static void lightning(ServerLevel level, Vec3 at) {
		var bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) return;
		bolt.snapTo(at.x, at.y, at.z);
		bolt.setVisualOnly(true);
		level.addFreshEntity(bolt);
	}

	private static float grow(float c, double tap, double full) {
		return (float) Mth.lerp(c, tap, full);
	}

	/** Flamethrower: follows the crosshair. Only the second stage sets fire to the terrain. */
	static void fire(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		int id = newFx(), life = (int) grow(c, 14, 70);
		float reach = grow(c, 5, 15) * (Progress.perk(p, Art.FEU, 40) ? 1.4F : 1);
		fx(level, FxKind.FLAME, id, p, p.position(), Vec3.ZERO, reach, Spell.FIRE.color, 0, life);
		run(p, life, t -> {
			if (t % 6 == 0) sound(level, p.position(), SoundEvents.FIRECHARGE_USE, grow(c, 0.6, 1.5), 0.6F);
			if (t % 5 == 0) for (LivingEntity e : Spells.before(p, reach, 22)) {
				hit(p, e, grow(c, 3, 7));
				e.igniteForSeconds(grow(c, 2, 8));
			}
			if (ruin > 0 && t % 5 == 0) {
				Vec3 at = aim(p, reach);
				carve(p, at, 3.2 * ruin, false);
				Spells.scatterFire(p, at, 3, (int) (10 * ruin));
			}
			return true;
		}, () -> stopFx(level, id));
	}

	static void wind(ServerPlayer p, float c, float ruin) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition(), look = Engine.look(p);
		float reach = grow(c, 7, 20) * (Progress.perk(p, Art.VENT, 40) ? 1.4F : 1);
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.GUST, newFx(), null, Spells.front(p, 1), look, reach, Spell.WIND.color, 0, 16);
		sound(level, eye, SoundEvents.WIND_CHARGE_BURST.value(), grow(c, 1, 4), grow(c, 1.3, 0.6));
		for (LivingEntity e : Spells.before(p, reach, 35)) {
			hit(p, e, grow(c, 5, 22));
			move(e, look.scale(grow(c, 1.2, 4)).add(0, grow(c, 0.35, 0.9), 0));
		}
		for (Entity e : level.getEntities(p, AABB.ofSize(eye, reach * 2, reach * 2, reach * 2))) {
			if (!(e instanceof Projectile) && !(e instanceof ItemEntity)) continue;
			Vec3 d = e.position().subtract(eye);
			if (d.length() < reach && d.normalize().dot(look) > 0.6) move(e, look.scale(grow(c, 1, 2.5)));
		}
		if (ruin > 0) for (double k = 4; k < reach; k += 1.5) carve(p, eye.add(look.scale(k)), (1 + k * 0.2) * ruin, false);
	}

	/** Lightning strikes whatever the ball touches. */
	static void thunder(ServerPlayer p, float c, float ruin) {
		sound(p.level(), p.position(), SoundEvents.TRIDENT_THUNDER.value(), grow(c, 0.7, 2.5), 1.6F);
		shoot(p, FxKind.THUNDER_ORB, Spells.front(p, 1), look(p).scale(1.8), grow(c, 0.25, 1), Spell.THUNDER.color, 50, false, null, (at, t) -> {
			int bolts = c < 0.5F ? 1 : 4;
			for (int i = 0; i < bolts; i++) {
				Vec3 where = i == 0 ? at : at.add(p.getRandom().nextGaussian() * 3, 0, p.getRandom().nextGaussian() * 3);
				later(p, i * 3, () -> lightning(p.level(), where));
			}
			blast(p, at, grow(c, 2.5, 8), grow(c, 11, 52), grow(c, 0.4, 1.2), 5.5 * ruin, Spell.THUNDER.color);
			for (LivingEntity e : around(p, at, grow(c, 2.5, 8))) Domains.effect(e, MobEffects.SLOWNESS, 60, 3);
			if (Progress.perk(p, Art.FOUDRE, 45)) chain(p, at, grow(c, 5, 20));
		});
	}

	/** The lightning leaps to the four nearest enemies, one after the other. */
	private static void chain(ServerPlayer p, Vec3 at, float damage) {
		List<LivingEntity> near = around(p, at, 18);
		near.removeIf(e -> !foe(p, e));
		near.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(at)));
		for (int i = 0; i < Math.min(4, near.size()); i++) {
			LivingEntity e = near.get(i);
			later(p, 6 + i * 4, () -> {
				if (!e.isAlive()) return;
				lightning(p.level(), e.position());
				hit(p, e, damage);
			});
		}
	}

	/** The five elements at once: explosion, fire, lightning, wind, and water that heals its master. */
	static void magic(ServerPlayer p, float c, float ruin) {
		float size = grow(c, 0.4, 2.4);
		sound(p.level(), p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 3, 0.6F);
		if (c > 0.5F) sound(p.level(), p.position(), SoundEvents.WARDEN_SONIC_BOOM, 3, 0.7F);
		shoot(p, FxKind.MAGIC_ORB, Spells.front(p, 0.8 + size), look(p).scale(1.4), size, Spell.MAGIC.color, 70, false, null, (at, t) -> {
			float r = grow(c, 4, 17);
			blast(p, at, r, grow(c, 16, 115), grow(c, 1, 3), 10 * ruin, Spell.MAGIC.color);
			for (LivingEntity e : around(p, at, r)) {
				e.igniteForSeconds(grow(c, 2, 8));
				Domains.effect(e, MobEffects.SLOWNESS, 100, 3);
			}
			for (int i = 0; i < 1 + 6 * c; i++) {
				double a = Math.PI * 2 * i / (1 + 6 * c);
				later(p, i * 2, () -> lightning(p.level(), at.add(Math.cos(a) * r * 0.5, 0, Math.sin(a) * r * 0.5)));
			}
			for (int color : new int[] {0xFFFF6A1A, 0xFF4FA8FF, 0xFFD8FFF0, 0xFFB08050, 0xFFFFF060})
				fx(p.level(), FxKind.BLAST, newFx(), null, at.add(p.getRandom().nextGaussian() * r * 0.3, p.getRandom().nextDouble() * r * 0.3, p.getRandom().nextGaussian() * r * 0.3), Vec3.ZERO, r * 0.5F, color, 0, 20);
			p.heal(grow(c, 2, 8));
		});
	}

	/** Twice as good with water around. */
	private static void water(ServerPlayer p) {
		boolean wet = p.isInWaterOrRain() || Progress.perk(p, Art.EAU, 40);
		p.heal(wet ? 16 : 8);
		p.clearFire();
		Domains.effect(p, MobEffects.REGENERATION, 200, wet ? 3 : 1);
		Domains.effect(p, MobEffects.ABSORPTION, 600, wet ? 3 : 1);
		fx(p.level(), FxKind.WATER, newFx(), p, p.position(), Vec3.ZERO, wet ? 1.4F : 1, Spell.WATER.color, 0, 50);
		sound(p.level(), p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1.2F);
	}

	/** Rises row by row in front of the caster, and falls back to dust twenty seconds later. */
	private static void wall(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 ahead = Spells.flat(p), side = Spells.right(p), mid = p.position().add(ahead.scale(3));
		if (!p.mayBuild() || !level.mayInteract(p, BlockPos.containing(mid))) { refund(p, Spell.EARTH, "no_room"); return; }
		Map<BlockPos, BlockState> placed = new HashMap<>();
		BlockState[] kinds = {Blocks.PACKED_MUD.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState(), Blocks.ROOTED_DIRT.defaultBlockState()};
		sound(level, mid, SoundEvents.WARDEN_DIG, 1.5F, 1.3F);
		boolean more = Progress.perk(p, Art.TERRE, 40);
		int top = more ? 7 : 4;
		double wide = more ? 7.5 : 4.5;
		run(p, more ? 800 : 400, t -> {
			if (t % 2 != 0 || t > 2 * top) return true;
			// half a block between two columns, so that a slanted wall has no hole
			for (double k = -wide; k <= wide; k += 0.5) {
				BlockPos base = BlockPos.containing(mid.add(side.scale(k)));
				int down = 3;
				while (down > -4 && level.getBlockState(base.above(down - 1)).getCollisionShape(level, base.above(down - 1)).isEmpty()) down--;
				BlockPos pos = base.above(down);
				if (pos.getY() - base.getY() > top || down <= -4 && t == 0) continue;
				if (placed.containsKey(pos.below()) != t > 0) continue;
				if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos).getFluidState().isEmpty()) continue;
				if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) continue;
				BlockState s = kinds[p.getRandom().nextInt(kinds.length)];
				level.setBlock(pos, s, 3);
				placed.put(pos.immutable(), s);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0);
			}
			return true;
		}, () -> placed.forEach((pos, s) -> {
			// only what is still ours
			if (level.isLoaded(pos) && level.getBlockState(pos) == s) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}));
	}
}
