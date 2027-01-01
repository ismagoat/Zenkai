package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.ismagoat.zenkai.mixin.MobAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The dead called back: shadows of defeated mobs, fighting for a player. They drop nothing and never stay in the world. */
final class Servants {
	static final String TAG = "zenkai_servant";
	/** With the perk of the art the army has 15 shadows. */
	static final int SHADOWS = 10, SHADOWS_MORE = 15;

	/** Where somebody died, for the extraction. */
	record Corpse(String type, ServerLevel level, Vec3 at, long time) {}

	/** Saved with the player: the shadows extracted. killed is only kept for the worlds that have it. */
	record Souls(List<String> killed, List<String> shadows) {
		private static final Codec<Souls> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.listOf().fieldOf("killed").forGetter(Souls::killed), Codec.STRING.listOf().fieldOf("shadows").forGetter(Souls::shadows)
		).apply(i, Souls::new));
		private static final AttachmentType<Souls> TYPE = AttachmentRegistry.create(ZenkaiMod.id("souls"), b -> b.persistent(CODEC).copyOnDeath());
	}

	static final class Servant {
		final Mob mob;
		final ServerPlayer owner;
		final FxKind look;
		final float power;
		/** Neither blows nor time: only the end of what called it. */
		final boolean immortal;
		private final int fx = newFx();
		private LivingEntity foe;
		private boolean shown;

		private Servant(Mob mob, ServerPlayer owner, FxKind look, float power, boolean immortal) {
			this.mob = mob;
			this.owner = owner;
			this.look = look;
			this.power = power;
			this.immortal = immortal;
		}
	}

	private static final Map<UUID, Servant> LIVE = new HashMap<>();

	private Servants() {}

	/** Loads the class that holds the attachment before any player joins. */
	static void register() {
		Souls.TYPE.identifier();
	}

	static Souls souls(ServerPlayer p) {
		return p.getAttachedOrElse(Souls.TYPE, new Souls(List.of(), List.of()));
	}

	static void setShadows(ServerPlayer p, List<String> shadows) {
		p.setAttached(Souls.TYPE, new Souls(souls(p).killed, List.copyOf(shadows)));
	}

	/** The dead and the shadows of a keeper. */
	static void give(Ghost g, List<String> killed, List<String> shadows) {
		g.setAttached(Souls.TYPE, new Souls(killed, shadows));
	}

	static Servant of(Entity e) {
		return e == null ? null : LIVE.get(e.getUUID());
	}

	static ServerPlayer owner(Entity e) {
		Servant s = of(e);
		return s == null ? null : s.owner;
	}

	static int count(ServerPlayer p, FxKind look) {
		int n = 0;
		for (Servant s : LIVE.values()) if (s.owner == p && s.look == look) n++;
		return n;
	}

	static void killed(ServerPlayer p, LivingEntity victim) {
		if (!(victim instanceof Mob) || of(victim) != null || victim.getType() == EntityType.ENDER_DRAGON || victim.getType() == EntityType.WITHER) return;
		String type = EntityType.getKey(victim.getType()).toString();
		List<Corpse> corpses = data(p).corpses;
		corpses.add(new Corpse(type, p.level(), victim.position(), p.level().getGameTime()));
		if (corpses.size() > 40) corpses.removeFirst();
	}

	// ---- calling ----

	/** Around a point; null if this kind of mob cannot be made. */
	static Servant summon(ServerPlayer p, String type, Vec3 at, FxKind look, float power, boolean immortal) {
		ServerLevel level = p.level();
		EntityType<?> kind = EntityType.byString(type).orElse(null);
		if (kind == null || !(kind.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob m)) return null;
		for (double up = 0; up <= 3; up += 0.5) {
			m.snapTo(at.x, at.y + up, at.z, p.getYRot(), 0);
			if (level.noCollision(m)) break;
			if (up == 3) m.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
		}
		arm(m);
		// no will of its own: tick() chooses the enemies, and moves those who have no idea how to fight
		((MobAccessor) m).zenkai$targets().removeAllGoals(g -> true);
		m.getBrain().removeAllBehaviors();
		m.setPersistenceRequired();
		m.addTag(TAG);
		Servant s = new Servant(m, p, look, power, immortal);
		LIVE.put(m.getUUID(), s);
		level.addFreshEntity(m);
		fx(level, FxKind.SUMMON, newFx(), null, m.position(), Vec3.ZERO, Math.max(0.8F, m.getBbWidth()), color(look), 0, 20);
		return s;
	}

	private static int color(FxKind look) {
		return Spell.ARISE.color;
	}

	private static void arm(Mob m) {
		EntityType<?> t = m.getType();
		var item = t == EntityType.SKELETON || t == EntityType.STRAY || t == EntityType.BOGGED ? Items.BOW
			: t == EntityType.PILLAGER ? Items.CROSSBOW : t == EntityType.VINDICATOR ? Items.IRON_AXE : t == EntityType.WITHER_SKELETON ? Items.STONE_SWORD
			: t == EntityType.PIGLIN || t == EntityType.ZOMBIFIED_PIGLIN ? Items.GOLDEN_SWORD : t == EntityType.PIGLIN_BRUTE ? Items.GOLDEN_AXE : null;
		if (item != null) m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
	}

	/** Around the caster, for a time; what is left goes when it is over. savage = attacks everything alive, not only enemies. */
	static List<Servant> host(ServerPlayer p, List<String> types, FxKind look, float power, boolean immortal, boolean savage, int duration) {
		List<Servant> list = new ArrayList<>();
		for (int i = 0; i < types.size(); i++) {
			double a = Math.toRadians(p.getYRot()) + Math.PI * 2 * i / types.size() + Math.PI / 2;
			Servant s = summon(p, types.get(i), p.position().add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5), look, power, immortal);
			if (s != null) list.add(s);
		}
		follow(p, list, savage, duration);
		return list;
	}

	/** The list may still grow while it runs. */
	static void follow(ServerPlayer p, List<Servant> list, boolean savage, int duration) {
		ServerLevel level = p.level();
		run(p, duration, t -> {
			list.removeIf(s -> {
				if (of(s.mob) == s && s.mob.isAlive() && !s.mob.isRemoved()) return false;
				vanish(s);
				return true;
			});
			for (int i = 0; i < list.size(); i++) tick(level, list.get(i), savage, t + i * 3);
			return !list.isEmpty();
		}, () -> list.forEach(Servants::vanish));
	}

	static void dismiss(ServerPlayer p, FxKind look) {
		for (Servant s : new ArrayList<>(LIVE.values())) if (s.owner == p && s.look == look) vanish(s);
	}

	/** Takes back every shadow that is out; returns how many. */
	static int absorb(ServerPlayer p) {
		int n = 0;
		for (Servant s : new ArrayList<>(LIVE.values())) if (s.owner == p && s.look == FxKind.SHADOW) {
			fx(p.level(), FxKind.SOUL, newFx(), p, s.mob.position(), Vec3.ZERO, 1, Spell.ABSORB.color, 0, 30);
			vanish(s);
			n++;
		}
		return n;
	}

	static void vanish(Servant s) {
		if (LIVE.remove(s.mob.getUUID()) == null) return;
		if (s.mob.level() instanceof ServerLevel level) {
			stopFx(level, s.fx);
			if (!s.mob.isRemoved()) fx(level, FxKind.POOF, newFx(), null, s.mob.position(), Vec3.ZERO, 1, color(s.look), 0, 8);
		}
		s.mob.discard();
	}

	private static void tick(ServerLevel level, Servant s, boolean savage, int t) {
		Mob m = s.mob;
		ServerPlayer p = s.owner;
		m.clearFire();
		if (t % 40 == 0 || !s.shown) fx(level, s.look, s.fx, m, m.position(), Vec3.ZERO, m.getBbWidth(), color(s.look), t % 1000, t % 1000 + 60);
		s.shown = true;
		if (s.foe == null || !canHit(p, s.foe) || s.foe.distanceToSqr(m) > 32 * 32 || t % 20 == 0) {
			s.foe = null;
			double best = 1e9;
			for (LivingEntity e : around(p, m.position(), 24)) {
				if (!savage && !foe(p, e)) continue;
				// what fights back comes first
				double d = e.distanceTo(m) + (foe(p, e) ? 0 : 30);
				if (d < best) { best = d; s.foe = e; }
			}
		}
		if (m.getTarget() != s.foe) m.setTarget(s.foe);
		if (s.foe == null) {
			double away = m.distanceTo(p);
			if (away > 32) m.teleportTo(p.getX(), p.getY(), p.getZ());
			else if (away > 7 && t % 10 == 0) m.getNavigation().moveTo(p, 1.2);
			return;
		}
		// a keeper moves a lot and is hard to hurt: they give it all
		boolean keeper = s.foe instanceof Boss;
		double dist = m.distanceTo(s.foe), reach = 1.6 + (m.getBbWidth() + s.foe.getBbWidth()) / 2;
		if (dist > reach && t % 8 == 0 && !(m instanceof RangedAttackMob)) m.getNavigation().moveTo(s.foe, keeper ? 1.6 : 1.25);
		if (dist > reach || t % 15 != 0) return;
		m.getLookControl().setLookAt(s.foe);
		m.swing(InteractionHand.MAIN_HAND, true);
		var strength = m.getAttribute(Attributes.ATTACK_DAMAGE);
		hit(p, s.foe, Math.max(5, strength == null ? 0 : (float) strength.getValue() * 1.5F) * s.power * (keeper ? 2.5F : 1));
	}

	// ---- life and death ----

	static boolean allowDamage(Servant s, DamageSource src) {
		if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		Entity from = src.getEntity();
		// neither the sun, nor a fall, nor friends
		return !s.immortal && from != null && from != s.owner && owner(from) != s.owner;
	}

	/** A servant never dies like a mob: no loot, no experience. */
	static boolean allowDeath(LivingEntity e) {
		Servant s = of(e);
		if (s == null) return true;
		e.setHealth(e.getMaxHealth());
		vanish(s);
		return false;
	}
}
