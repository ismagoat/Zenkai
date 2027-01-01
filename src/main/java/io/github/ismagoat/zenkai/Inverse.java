package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The inversion: energy turned over. It heals, and each art done backwards gives one more technique. */
final class Inverse {
	private Inverse() {}

	static void cast(ServerPlayer p, Spell s, Data d) {
		switch (s) {
			case HEAL_OTHER -> healOther(p);
			case SUTURE -> suture(p);
			case TRANSFUSION -> transfusion(p);
			case ABSORB -> absorb(p);
			case RECALL -> recall(p);
			case GRACE -> grace(p);
			case HALT -> halt(p);
			case UNDO -> undo(p, d);
			case FROST -> frost(p);
			case PARALYSIS -> paralysis(p);
			case DROUGHT -> drought(p);
			case ATTRACTION -> attraction(p);
			case SWALLOW -> swallow(p);
			default -> throw new IllegalStateException(s.id);
		}
	}

	// ---- helpers ----

	/** Whoever is aimed at, friend or not. */
	private static LivingEntity anybody(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition(), end = aim(p, range);
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1), e -> e != p && e.isAlive() && !e.isSpectator()
			&& e.getBoundingBox().inflate(0.6).clip(eye, end).isPresent()).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
	}

	/** It can neither move nor strike for a while. The keepers shake it off sooner. */
	static void pin(ServerPlayer p, LivingEntity e, int ticks, int color) {
		int span = e instanceof Boss || boss(e) ? Math.min(ticks, 40) : ticks, id = newFx();
		if (e instanceof Boss b) b.stun(span);
		Fists.cancel(e);
		Brawler.stun(e, span);
		Vec3 at = e.position();
		fx(p.level(), FxKind.FREEZE, id, e, at, Vec3.ZERO, Math.max(e.getBbWidth(), 0.6F), color, 0, span);
		run(p, span, t -> {
			if (!e.isAlive() || e.level() != p.level()) return false;
			move(e, Vec3.ZERO);
			if (!(e instanceof Boss) && e.position().distanceTo(at) > 0.4) e.teleportTo(at.x, at.y, at.z);
			if (t % 5 == 0) {
				Domains.effect(e, MobEffects.SLOWNESS, 10, 9);
				Domains.effect(e, MobEffects.WEAKNESS, 10, 9);
			}
			if (e instanceof Mob m) m.getNavigation().stop();
			return true;
		}, () -> stopFx(p.level(), id));
	}

	private static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double r) {
		List<LivingEntity> list = around(p, at, r);
		list.removeIf(e -> !foe(p, e));
		return list;
	}

	// ---- the inversion itself ----

	private static void healOther(ServerPlayer p) {
		LivingEntity t = anybody(p, 24);
		if (t == null || t instanceof Boss) { refund(p, Spell.HEAL_OTHER); return; }
		t.heal(20);
		t.clearFire();
		for (MobEffectInstance e : new ArrayList<>(t.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) t.removeEffect(e.getEffect());
		Domains.effect(t, MobEffects.REGENERATION, 100, 2);
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(p.level(), FxKind.HEAL, newFx(), t, t.position(), Vec3.ZERO, 1, Spell.HEAL.color, 0, 30);
		sound(p.level(), t.position(), SoundEvents.TOTEM_USE, 0.6F, 1.6F);
	}

	// ---- cutting backwards: what was torn grows together ----

	private record Torn(ServerLevel level, BlockPos pos, BlockState state, long time) {}

	private static final Deque<Torn> TORN = new ArrayDeque<>();
	private static final int KEPT = 150_000, FORGOTTEN = 12_000;

	/** A technique is about to remove a block. */
	static void torn(ServerLevel level, BlockPos pos, BlockState state) {
		TORN.addLast(new Torn(level, pos.immutable(), state, level.getGameTime()));
		if (TORN.size() > KEPT) TORN.removeFirst();
	}

	static void clear() {
		TORN.clear();
	}

	private static void suture(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		double r = 32;
		List<Torn> list = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		// the oldest one of a place is what was there first
		for (Torn b : TORN) if (b.level == level && level.getGameTime() - b.time < FORGOTTEN && Vec3.atCenterOf(b.pos).distanceTo(c) < r && seen.add(b.pos)
			&& level.isLoaded(b.pos) && level.getBlockState(b.pos).canBeReplaced()) list.add(b);
		if (list.isEmpty() || !p.mayBuild()) { refund(p, Spell.SUTURE, "no_tear"); return; }
		TORN.removeIf(b -> b.level == level && seen.contains(b.pos));
		list.sort(Comparator.comparingInt((Torn b) -> b.pos.getY()).thenComparingDouble(b -> Vec3.atCenterOf(b.pos).distanceToSqr(c)));
		int step = Math.max(40, list.size() / 60);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 1.5F, 1.3F);
		run(p, list.size() / step + 2, t -> {
			for (int i = t * step; i < Math.min(list.size(), (t + 1) * step); i++) {
				Torn b = list.get(i);
				if (!level.getBlockState(b.pos).canBeReplaced() || !level.mayInteract(p, b.pos)) continue;
				if (!b.state.getCollisionShape(level, b.pos).isEmpty()) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(b.pos))) e.teleportTo(e.getX(), b.pos.getY() + 1, e.getZ());
				level.setBlock(b.pos, b.state, 2 | 16);
				if (i % Math.max(1, step / 3) == 0) fx(level, FxKind.THREADS, newFx(), null, p.getEyePosition().add(0, -0.4, 0), Vec3.atCenterOf(b.pos).subtract(p.getEyePosition()), new Vec3(0.03, 0, 0), 1, Spell.SUTURE.color, 0, 7);
			}
			if (t % 4 == 0) sound(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.8F + t * 0.01F);
			return true;
		}, null);
	}

	private static void transfusion(ServerPlayer p) {
		LivingEntity t = anybody(p, 24);
		if (t == null || t instanceof Boss || t.getHealth() >= t.getMaxHealth()) { refund(p, Spell.TRANSFUSION); return; }
		t.heal(Spell.TRANSFUSION.blood() * 2.5F);
		Domains.effect(t, MobEffects.ABSORPTION, 600, 1);
		fx(p.level(), FxKind.DRIP, newFx(), t, p.position().add(0, 1.1, 0), Vec3.ZERO, 1, Spell.TRANSFUSION.color, 0, 26);
		sound(p.level(), t.position(), SoundEvents.HONEY_DRINK.value(), 1.5F, 0.7F);
	}

	private static void absorb(ServerPlayer p) {
		int n = Servants.absorb(p);
		if (n == 0) { refund(p, Spell.ABSORB, "no_shadow_out"); return; }
		p.heal(4 * n);
		giveEnergy(p, Progress.maxEnergy(p) * 0.05F * n);
		fx(p.level(), FxKind.HEAL, newFx(), p, p.position(), Vec3.ZERO, 1, Spell.ABSORB.color, 0, 30);
		sound(p.level(), p.position(), SoundEvents.WARDEN_HEARTBEAT, 3, 1.2F);
		sound(p.level(), p.position(), SoundEvents.SOUL_ESCAPE.value(), 2, 0.6F);
	}

	private static void recall(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity t = aimEntity(p, 80, 0.8);
		if (t == null) { refund(p, Spell.RECALL); return; }
		Vec3 old = t.position(), to = p.position().add(Spells.flat(p).scale(1.8 + t.getBbWidth() / 2));
		if (boss(t) && !(t instanceof Boss)) move(t, to.subtract(old).normalize().scale(2.4));
		else {
			fx(level, FxKind.BLINK, newFx(), null, old, Vec3.ZERO, 1, Spell.RECALL.color, 0, 10);
			t.teleportTo(to.x, to.y + 0.1, to.z);
			t.resetFallDistance();
			fx(level, FxKind.BLINK, newFx(), null, to, Vec3.ZERO, 1, Spell.RECALL.color, 0, 10);
		}
		hit(p, t, 14);
		pin(p, t, 25, Spell.RECALL.color);
		sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.7F);
	}

	private static void grace(ServerPlayer p) {
		LivingEntity t = aimEntity(p, 50, 1);
		if (t == null) { refund(p, Spell.GRACE); return; }
		int life = t instanceof Boss ? 60 : 300, id = newFx();
		fx(p.level(), FxKind.HOLOGRAM, id, t, t.position(), Vec3.ZERO, 1, Spell.GRACE.color, 0, life);
		sound(p.level(), t.position(), SoundEvents.BELL_BLOCK, 2, 1.6F);
		if (t instanceof Boss b) b.stun(life);
		run(p, life, k -> {
			if (!t.isAlive()) return false;
			if (t instanceof Mob m && !(m instanceof Boss)) {
				m.setTarget(null);
				m.setLastHurtByMob(null);
				m.setAggressive(false);
			}
			if (k % 10 == 0) Domains.effect(t, MobEffects.WEAKNESS, 20, 9);
			return true;
		}, () -> stopFx(p.level(), id));
	}

	/** The light stops, and everything with it, but for its master. */
	private static void halt(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		double r = 40;
		fx(level, FxKind.FLASH, newFx(), p, p.getEyePosition(), Vec3.ZERO, 6, Spell.HALT.color, 0, 10);
		fx(level, FxKind.SHOCKWAVE, newFx(), null, c.add(0, 1, 0), Vec3.ZERO, (float) r, Spell.HALT.color, 0, 14);
		sound(level, c, SoundEvents.BEACON_DEACTIVATE, 3, 1.8F);
		for (LivingEntity e : around(p, c, r)) pin(p, e, 60, Spell.HALT.color);
		run(p, 60, t -> {
			for (Projectile pr : level.getEntitiesOfClass(Projectile.class, AABB.ofSize(c, r * 2, r * 2, r * 2))) if (pr.getOwner() != p) move(pr, Vec3.ZERO);
			return true;
		}, () -> sound(level, p.position(), SoundEvents.BEACON_ACTIVATE, 2, 2));
	}

	// ---- one step back ----

	/** Where somebody was, and in what state. */
	record Past(ServerLevel level, Vec3 at, float yaw, float pitch, float health, int food) {}

	private static final int EVERY = 5, BACK = 20;

	/** Called for every player who may need it. */
	static void remember(ServerPlayer p, Data d) {
		if (p.tickCount % EVERY != 0) return;
		d.past.addLast(new Past(p.level(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(), p.getFoodData().getFoodLevel()));
		if (d.past.size() > BACK + 1) d.past.removeFirst();
	}

	private static void undo(ServerPlayer p, Data d) {
		Past o = d.past.peekFirst();
		if (o == null || o.level != p.level()) { refund(p, Spell.UNDO); return; }
		ServerLevel level = p.level();
		fx(level, FxKind.GLITCH, newFx(), null, p.position(), Vec3.ZERO, 1.8F, Spell.UNDO.color, 0, 16);
		p.teleportTo(level, o.at.x, o.at.y, o.at.z, Set.of(), o.yaw, o.pitch, true);
		p.resetFallDistance();
		p.clearFire();
		d.noFall = 60;
		p.setHealth(Math.max(p.getHealth(), o.health));
		p.getFoodData().setFoodLevel(Math.max(p.getFoodData().getFoodLevel(), o.food));
		d.past.clear();
		fx(level, FxKind.GLITCH, newFx(), null, o.at, Vec3.ZERO, 1.8F, Spell.UNDO.color, 0, 16);
		sound(level, o.at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.5F, 1.8F);
	}

	// ---- the elements ----

	/** Fire taken away: everything in front freezes, even the water. */
	private static void frost(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 look = look(p);
		double reach = 18;
		p.swing(InteractionHand.MAIN_HAND, true);
		fx(level, FxKind.GUST, newFx(), null, Spells.front(p, 1), look, (float) reach, Spell.FROST.color, 0, 16);
		sound(level, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 3, 0.6F);
		sound(level, p.position(), SoundEvents.GLASS_BREAK, 2, 0.6F);
		for (LivingEntity e : Spells.before(p, reach, 32)) {
			e.clearFire();
			e.setTicksFrozen(400);
			hit(p, e, 26);
			pin(p, e, 50, Spell.FROST.color);
			Domains.effect(e, MobEffects.SLOWNESS, 200, 3);
		}
		if (!Config.breakBlocks || !p.mayBuild()) return;
		BlockPos o = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(o.offset(-18, -5, -18), o.offset(18, 5, 18))) {
			Vec3 to = Vec3.atCenterOf(b).subtract(p.getEyePosition());
			if (to.length() > reach || to.horizontal().normalize().dot(look.horizontal().normalize()) < 0.8 || !level.mayInteract(p, b)) continue;
			BlockState s = level.getBlockState(b);
			if (s.is(Blocks.FIRE)) level.removeBlock(b, false);
			else if (s.getBlock() instanceof LiquidBlock && s.getFluidState().isSource() && level.getBlockState(b.above()).isAir())
				level.setBlock(b.immutable(), s.getFluidState().is(FluidTags.LAVA) ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.FROSTED_ICE.defaultBlockState(), 3);
		}
	}

	/** The current goes in and stays: from the one aimed at to the nearest others. */
	private static void paralysis(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity t = aimEntity(p, 40, 1);
		if (t == null) { refund(p, Spell.PARALYSIS); return; }
		List<LivingEntity> list = foes(p, t.position(), 9);
		list.remove(t);
		list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(t)));
		list = new ArrayList<>(list.subList(0, Math.min(5, list.size())));
		list.addFirst(t);
		p.swing(InteractionHand.MAIN_HAND, true);
		Vec3 from = Spells.front(p, 1);
		for (LivingEntity e : list) {
			Vec3 to = e.getBoundingBox().getCenter();
			fx(level, FxKind.THREADS, newFx(), null, from, to.subtract(from), new Vec3(0.09, 1, 0), 1, Spell.PARALYSIS.color, 0, 12);
			hit(p, e, 16);
			pin(p, e, 80, Spell.PARALYSIS.color);
			from = to;
		}
		sound(level, t.position(), SoundEvents.TRIDENT_THUNDER.value(), 1, 1.9F);
		sound(level, t.position(), SoundEvents.BEE_LOOP_AGGRESSIVE, 2, 0.5F);
	}

	/** The water leaves everything, the living too. */
	private static void drought(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		int r = 16;
		fx(level, FxKind.SHOCKWAVE, newFx(), null, c.add(0, 1, 0), Vec3.ZERO, r, Spell.DROUGHT.color, 0, 18);
		sound(level, c, SoundEvents.FIRE_EXTINGUISH, 3, 0.5F);
		for (LivingEntity e : foes(p, c, r)) {
			hit(p, e, 30);
			Domains.effect(e, MobEffects.WEAKNESS, 200, 2);
			Domains.effect(e, MobEffects.SLOWNESS, 200, 1);
			Domains.effect(e, MobEffects.HUNGER, 200, 3);
		}
		if (!Config.breakBlocks || !p.mayBuild()) return;
		BlockPos o = p.blockPosition();
		for (BlockPos b : BlockPos.betweenClosed(o.offset(-r, -r / 2, -r), o.offset(r, r / 2, r))) {
			BlockState s = level.getBlockState(b);
			if (!(s.getBlock() instanceof LiquidBlock) || !s.getFluidState().is(FluidTags.WATER) || Vec3.atCenterOf(b).distanceTo(c) > r || !level.mayInteract(p, b)) continue;
			if (s.getFluidState().isSource()) torn(level, b, s);
			level.setBlock(b.immutable(), Blocks.AIR.defaultBlockState(), 2 | 16);
		}
	}

	/** Everybody around comes, whether they like it or not. */
	private static void attraction(ServerPlayer p) {
		ServerLevel level = p.level();
		double r = 32;
		List<LivingEntity> list = around(p, p.position(), r);
		if (list.isEmpty()) { refund(p, Spell.ATTRACTION); return; }
		fx(level, FxKind.VORTEX, newFx(), null, p.position().add(0, 1, 0), Vec3.ZERO, 5, Spell.ATTRACTION.color, 0, 16);
		sound(level, p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 3, 1.5F);
		Set<Entity> done = new HashSet<>();
		run(p, 18, t -> {
			for (LivingEntity e : list) {
				if (!e.isAlive() || done.contains(e)) continue;
				Vec3 in = p.position().add(0, 0.5, 0).subtract(e.position());
				if (in.length() > 2.6) { move(e, in.normalize().scale(Math.min(2.6, 0.5 + in.length() * 0.22)).add(0, 0.05, 0)); continue; }
				done.add(e);
				hit(p, e, 24);
				pin(p, e, 20, Spell.ATTRACTION.color);
			}
			return true;
		}, null);
	}

	/** The ground opens under one enemy and those close to it, closes, and spits them out. */
	private static void swallow(ServerPlayer p) {
		ServerLevel level = p.level();
		LivingEntity t = aimEntity(p, 40, 1);
		if (t == null) { refund(p, Spell.SWALLOW); return; }
		sound(level, t.position(), SoundEvents.WARDEN_DIG, 3, 0.6F);
		fx(level, FxKind.QUAKE, newFx(), null, t.position(), Vec3.ZERO, 4, Spell.SWALLOW.color, 0, 60);
		for (LivingEntity e : around(p, t.position(), 4)) {
			int span = e instanceof Boss ? 40 : 60;
			Vec3 at = e.position();
			boolean sinks = !(e instanceof Boss) && !(e instanceof Player) && e.onGround();
			run(p, span, k -> {
				if (!e.isAlive() || e.level() != level) return false;
				move(e, Vec3.ZERO);
				// up to the neck, no further: nobody is lost under the earth
				if (sinks) e.teleportTo(at.x, at.y - Math.min(0.75 * e.getBbHeight(), k * 0.12), at.z);
				if (k % 10 == 9) hit(p, e, 6);
				if (k % 12 == 0) sound(level, at, SoundEvents.ROOTED_DIRT_BREAK, 2, 0.6F);
				return true;
			}, () -> {
				if (!e.isAlive() || e.level() != level) return;
				if (sinks) e.teleportTo(at.x, at.y + 0.1, at.z);
				hit(p, e, 24);
				move(e, new Vec3(0, 0.95, 0));
				fx(level, FxKind.SPIKE, newFx(), null, at, Vec3.ZERO, new Vec3(0, 1, 0), 1.6F, 0xFF000000 | Spell.SWALLOW.color, 0, 30);
			});
			if (e instanceof Boss b) b.stun(span);
			Brawler.stun(e, span);
			Domains.effect(e, MobEffects.WEAKNESS, span, 9);
		}
	}
}
