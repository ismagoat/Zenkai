package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import io.github.ismagoat.zenkai.mixin.MannequinAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Spells cast at once; the attacks that charge are in Charged. */
final class Spells {
	static final Set<UUID> LIVE_CLONES = new HashSet<>();

	private Spells() {}

	static void cast(ServerPlayer p, Spell s, Engine.Data d) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition(), look = Engine.look(p);
		switch (s) {
			case INFINITY -> infinity(p, true);
			case CLEAVE -> {
				d.cleave = 200;
				d.cleaveFx = newFx();
				sound(level, eye, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.5F);
			}
			case BLACK_FLASH -> {
				sound(level, eye, SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 2);
			}
			case HEAL -> {
				p.heal(20);
				p.clearFire();
				p.getFoodData().eat(6, 0.6F);
				for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects()))
					if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) p.removeEffect(e.getEffect());
				p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2, false, false));
				attached(p, FxKind.HEAL, s, 30);
				sound(level, eye, SoundEvents.TOTEM_USE, 0.6F, 1.6F);
			}
			case GASH -> gash(p);
			case DISSECTION -> dissection(p);
			case BLOOD_ARMOR -> Blood.armor(p, d);
			case HEAL_OTHER, SUTURE, TRANSFUSION, ABSORB, RECALL, GRACE, HALT, UNDO, FROST, PARALYSIS, DROUGHT, ATTRACTION, SWALLOW -> Inverse.cast(p, s, d);
			case PORTALS -> Doors.open(p);
			case BARRIER -> Barrier.shell(p, true);
			case ZONE -> Barrier.zone(p);
			case EXTRACT, ARISE, DARKNESS -> Shadow.cast(p, s, d);
			case WATER, EARTH -> Avatar.cast(p, s);
			case WATER_PRISON -> Elements.prison(p);
			case DODGE, LEVITATE, BREATH -> End.cast(p, s, d);
			case MIRROR, DEFENSE, REQUIEM -> Judgement.cast(p, s, d);
			case FLASHBANG, HASTE, HOLOGRAM -> Light.cast(p, s);
			case MANIPULATE, CHEAT, CORRUPT -> Digital.cast(p, s, d);
			case TELEPORT -> teleport(p);
			case CLONES -> clones(p);
			case AMATERASU -> amaterasu(p);
			default -> {
				if (!s.domain()) throw new IllegalStateException(s + " is a charged attack");
				Domains.cast(p, s, 1);
			}
		}
	}

	// ---- Jujutsu Kaisen ----

	static void blackFlash(ServerPlayer p, LivingEntity t) {
		ServerLevel level = p.level();
		Vec3 at = t.getBoundingBox().getCenter(), look = Engine.look(p);
		hit(p, t, 45);
		move(t, new Vec3(look.x * 2.6, 0.6, look.z * 2.6));
		fx(level, FxKind.BLACK_FLASH, newFx(), p, at, look, 3.5F, Spell.BLACK_FLASH.color, 0, 14);
		for (LivingEntity o : around(p, at, 3)) if (o != t) hit(p, o, 15);
		sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 2, 0.7F);
		sound(level, at, SoundEvents.TRIDENT_THUNDER.value(), 1.5F, 1.4F);
		// landing one puts the sorcerer "in the zone"
		giveEnergy(p, 150);
	}

	/** By touch, and adapts to its victim: death for whoever has less health left than the caster, a deep gash for the others. */
	static void cleave(ServerPlayer p, LivingEntity t) {
		ServerLevel level = p.level();
		boolean fatal = t.getHealth() <= p.getHealth() && !(t instanceof net.minecraft.world.entity.player.Player);
		p.swing(InteractionHand.MAIN_HAND, true);
		for (int i = 0; i < 6; i++) later(p, i, () -> {
			fx(level, FxKind.SLASH_HIT, newFx(), null, t.getBoundingBox().getCenter(), Vec3.ZERO, t.getBbHeight() * 1.7F, Spell.CLEAVE.color, 0, 8);
			sound(level, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F + p.getRandom().nextFloat());
		});
		later(p, 6, () -> {
			hit(p, t, fatal ? 100 + t.getMaxHealth() * 20 : Math.min(90, t.getMaxHealth() * 0.4F));
			sound(level, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 2, 0.5F);
		});
	}

	/** Everybody in front of the caster, close enough and in sight. */
	static List<LivingEntity> before(ServerPlayer p, double range, double angle) {
		Vec3 eye = p.getEyePosition(), look = Engine.look(p);
		double cos = Math.cos(Math.toRadians(angle));
		List<LivingEntity> list = around(p, eye, range);
		list.removeIf(t -> {
			Vec3 d = t.getBoundingBox().getCenter().subtract(eye);
			return d.length() > 2.5 && d.normalize().dot(look) < cos || !p.hasLineOfSight(t);
		});
		return list;
	}

	/** The strong ones: a deep cut that goes on bleeding. */
	private static void gash(ServerPlayer p) {
		List<LivingEntity> list = before(p, 14, 60);
		list.removeIf(t -> t.getHealth() <= p.getHealth());
		if (list.isEmpty()) { refund(p, Spell.GASH, "no_stronger"); return; }
		p.swing(InteractionHand.MAIN_HAND, true);
		for (LivingEntity t : list) {
			slashes(p, t, 2, 0);
			hit(p, t, Math.min(60, t.getMaxHealth() * 0.25F));
			t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 2, false, false));
			run(p, 121, k -> {
				if (!t.isAlive()) return false;
				if (k > 0 && k % 20 == 0) {
					hit(p, t, 4);
					slashes(p, t, 1, 0);
				}
				return true;
			}, null);
		}
	}

	/** The weak ones: every creature with no more life than the caster falls to pieces. Players are only gashed. */
	private static void dissection(ServerPlayer p) {
		List<LivingEntity> list = before(p, 16, 60);
		list.removeIf(t -> t.getHealth() > p.getHealth());
		if (list.isEmpty()) { refund(p, Spell.DISSECTION, "no_weaker"); return; }
		p.swing(InteractionHand.MAIN_HAND, true);
		for (int i = 0; i < list.size(); i++) {
			LivingEntity t = list.get(i);
			slashes(p, t, 4, i);
			later(p, i + 5, () -> hit(p, t, t instanceof net.minecraft.world.entity.player.Player ? 25 : 100 + t.getMaxHealth() * 20));
		}
	}

	private static void slashes(ServerPlayer p, LivingEntity t, int n, int delay) {
		for (int i = 0; i < n; i++) later(p, delay + i, () -> {
			fx(p.level(), FxKind.SLASH_HIT, newFx(), null, t.getBoundingBox().getCenter(), Vec3.ZERO, t.getBbHeight() * 1.6F, Spell.DISSECTION.color, 0, 8);
			sound(p.level(), t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.6F + p.getRandom().nextFloat());
		});
	}

	// ---- Dragon Ball Z ----

	private static void teleport(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity target = aimEntity(p, 90, 0.8);
		Vec3 old = p.position(), to;
		float yaw = p.getYRot(), pitch = p.getXRot();
		if (target != null) {
			Vec3 behind = Vec3.directionFromRotation(0, target.getYRot()).scale(-(1.4 + target.getBbWidth()));
			to = room(p, target.position().add(behind));
			if (to == null) to = room(p, target.position().subtract(flat(p).scale(1.4 + target.getBbWidth())));
			if (to != null) {
				Vec3 d = target.getEyePosition().subtract(to.add(0, p.getEyeHeight(), 0));
				yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
				pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
			}
		} else {
			Vec3 eye = p.getEyePosition();
			BlockHitResult h = clip(p, eye, eye.add(look(p).scale(90)));
			Vec3 n = Vec3.atLowerCornerOf(h.getDirection().getUnitVec3i());
			to = room(p, h.getType() == HitResult.Type.MISS ? h.getLocation() : h.getLocation().add(n.scale(0.6)));
		}
		if (to == null) {
			refund(p, Spell.TELEPORT);
			return;
		}
		fx(level, FxKind.BLINK, newFx(), null, old, Vec3.ZERO, 1, Spell.TELEPORT.color, 0, 10);
		p.teleportTo(level, to.x, to.y, to.z, Set.of(), yaw, pitch, true);
		p.resetFallDistance();
		data(p).noFall = 80;
		fx(level, FxKind.BLINK, newFx(), null, to, Vec3.ZERO, 1, Spell.TELEPORT.color, 0, 10);
		sound(level, old, SoundEvents.ENDERMAN_TELEPORT, 1, 1.7F);
		sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 1, 1.7F);
	}

	/** Free spot for the player at or just above a point, or null. */
	static Vec3 room(ServerPlayer p, Vec3 at) {
		for (double up = 0; up <= 3; up += 0.5) {
			Vec3 v = at.add(0, up, 0);
			if (p.level().noCollision(p, p.getBoundingBox().move(v.subtract(p.position())))) return v;
		}
		return null;
	}

	// ---- Naruto ----

	private static void clones(ServerPlayer p) {
		ServerLevel level = p.level();
		List<Mannequin> list = new ArrayList<>();
		boolean more = Progress.perk(p, Art.CLONAGE, 40);
		int n = more ? 9 : 5;
		for (int i = 0; i < n; i++) {
			double a = Math.toRadians(p.getYRot() + 360.0 / n * i);
			Vec3 at = room(p, p.position().add(Math.cos(a) * 1.8, 0, Math.sin(a) * 1.8));
			if (at == null) at = p.position();
			Mannequin m = copy(p, at);
			if (m == null) continue;
			list.add(m);
		}
		sound(level, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 1);
		Map<Mannequin, LivingEntity> targets = new HashMap<>();
		run(p, 500, t -> {
			list.removeIf(m -> {
				if (m.isAlive()) return false;
				vanish(level, m);
				return true;
			});
			for (int i = 0; i < list.size(); i++) {
				Mannequin m = list.get(i);
				LivingEntity foe = targets.get(m);
				if (foe == null || !foe.isAlive() || (t + i * 4) % 30 == 0) {
					foe = null;
					double best = 1e9;
					for (LivingEntity e : around(p, m.position(), 20)) {
						// hostile first, and spread over the enemies; peaceful animals are left alone
						if (!foe(p, e)) continue;
						double d = e.distanceTo(m) + (targets.containsValue(e) ? 6 : 0);
						if (d < best) { best = d; foe = e; }
					}
					if (foe == null) targets.remove(m); else targets.put(m, foe);
					if (foe instanceof Mob mob && mob.getTarget() == p) mob.setTarget(m);
				}
				Entity goal = foe != null ? foe : p;
				Vec3 d = goal.position().subtract(m.position());
				double dist = d.horizontalDistance();
				float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
				m.setYRot(yaw);
				m.setYHeadRot(yaw);
				double stop = foe != null ? 1.6 + foe.getBbWidth() / 2 : 3.5 + i;
				if (dist > stop) {
					Vec3 go = new Vec3(d.x / dist * 0.34, m.getDeltaMovement().y, d.z / dist * 0.34);
					if (m.horizontalCollision && m.onGround()) go = new Vec3(go.x, 0.48, go.z);
					m.setDeltaMovement(go);
					m.needsSync = true;
				}
				if (foe != null && dist < stop + 1 && Math.abs(d.y) < 3 && (t + i * 3) % 10 == 0) {
					m.swing(InteractionHand.MAIN_HAND, true);
					hit(p, foe, more ? 10 : 7);
				}
				if (foe == null && dist > 30) m.teleportTo(p.getX(), p.getY(), p.getZ());
				m.resetFallDistance();
			}
			return !list.isEmpty();
		}, () -> list.forEach(m -> vanish(level, m)));
	}

	/** A double of the caster, with the same skin and equipment. */
	static Mannequin copy(ServerPlayer p, Vec3 at) {
		ServerLevel level = p.level();
		Mannequin m = Mannequin.create(EntityType.MANNEQUIN, level);
		if (m == null) return null;
		((MannequinAccessor) m).zenkai$setProfile(p instanceof Ghost g ? skin(g.art) : ResolvableProfile.createResolved(p.getGameProfile()));
		((MannequinAccessor) m).zenkai$setHideDescription(true);
		m.snapTo(at.x, at.y, at.z, p.getYRot(), 0);
		m.setYHeadRot(p.getYRot());
		m.addTag(CLONE_TAG);
		for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) m.setItemSlot(slot, p.getItemBySlot(slot).copy());
		LIVE_CLONES.add(m.getUUID());
		level.addFreshEntity(m);
		fx(level, FxKind.POOF, newFx(), null, at, Vec3.ZERO, 1, -1, 0, 8);
		return m;
	}

	private static ResolvableProfile skin(Art a) {
		var json = new com.google.gson.JsonObject();
		json.addProperty("texture", "zenkai:entity/boss/" + a.id);
		return ResolvableProfile.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
	}

	static void vanish(ServerLevel level, Mannequin m) {
		fx(level, FxKind.POOF, newFx(), null, m.position(), Vec3.ZERO, 1, -1, 0, 8);
		sound(level, m.position(), SoundEvents.FIRE_EXTINGUISH, 0.5F, 1.4F);
		LIVE_CLONES.remove(m.getUUID());
		m.discard();
	}

	private static void amaterasu(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity target = aimEntity(p, 60, 0.7);
		sound(level, p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1.5F, 0.5F);
		if (target != null) { burn(p, target, new HashSet<>()); return; }
		Vec3 at = aim(p, 60);
		int id = newFx();
		fx(level, FxKind.AMATERASU, id, null, at, Vec3.ZERO, 3, Spell.AMATERASU.color, 0, 200);
		Set<Entity> burning = new HashSet<>();
		run(p, 200, t -> {
			if (t % 5 == 0) for (LivingEntity e : around(p, at, 3)) if (!burning.contains(e)) burn(p, e, burning);
			return true;
		}, () -> stopFx(level, id));
	}

	/** Black flames: water does not help, and they jump to whoever comes close. */
	private static void burn(ServerPlayer p, LivingEntity target, Set<Entity> burning) {
		if (!burning.add(target) || burning.size() > 24) return;
		ServerLevel level = p.level();
		int id = newFx();
		fx(level, FxKind.AMATERASU, id, target, target.position(), Vec3.ZERO, target.getBbWidth(), Spell.AMATERASU.color, 0, 200);
		sound(level, target.position(), SoundEvents.FIRECHARGE_USE, 1, 0.5F);
		run(p, 200, t -> {
			if (!target.isAlive()) return false;
			if (t % 10 == 0) hit(p, target, 7);
			if (t % 15 == 14) for (LivingEntity e : around(p, target.position(), 2.5)) burn(p, e, burning);
			return true;
		}, () -> stopFx(level, id));
	}

	// ---- small helpers ----

	private static void attached(ServerPlayer p, FxKind kind, Spell s, int duration) {
		fx(p.level(), kind, newFx(), p, p.position(), Vec3.ZERO, 1, s.color, 0, duration);
	}

	/** A point in front of the chest, never inside a wall. */
	static Vec3 front(ServerPlayer p, double dist) {
		Vec3 eye = p.getEyePosition(), to = eye.add(look(p).scale(dist)).add(0, -0.25, 0);
		BlockHitResult h = clip(p, eye, to);
		return h.getType() == HitResult.Type.MISS ? to : h.getLocation().subtract(look(p).scale(0.2));
	}

	static Vec3 flat(ServerPlayer p) {
		Vec3 look = Engine.look(p);
		return look.horizontalDistanceSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : look.horizontal().normalize();
	}

	static Vec3 right(ServerPlayer p) {
		return flat(p).cross(new Vec3(0, 1, 0));
	}

	static void scatterFire(ServerPlayer p, Vec3 at, int r, int tries) {
		if (!Config.breakBlocks || !p.mayBuild()) return;
		ServerLevel level = p.level();
		RandomSource rnd = p.getRandom();
		for (int i = 0; i < tries; i++) {
			BlockPos pos = BlockPos.containing(at).offset(rnd.nextInt(2 * r + 1) - r, 2, rnd.nextInt(2 * r + 1) - r);
			for (int k = 0; k < 7 && level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isAir(); k++) pos = pos.below();
			if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir())
				level.setBlock(pos, BaseFireBlock.getState(level, pos), 3);
		}
		level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 30, 2, 1, 2, 0);
	}
}
