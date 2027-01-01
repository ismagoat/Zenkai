package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Two barriers: one around the body, that keeps the domains of others out of it, and one around a place, for those who do not fight. */
final class Barrier {
	/** Energy for a tick, besides all that would have come back by itself: at rest, and against a domain. */
	private static final float IDLE = 0.4F, HELD = 4;

	private record Zone(ServerPlayer owner, ServerLevel level, Vec3 center, double radius) {
		boolean holds(LivingEntity e) {
			return e.level() == level && e.position().distanceTo(center) < radius;
		}
	}

	private static final List<Zone> ZONES = new ArrayList<>();

	private Barrier() {}

	/** What a domain does to everybody inside does not reach this one. */
	static boolean closed(LivingEntity e) {
		return e instanceof ServerPlayer p && !(p instanceof Ghost) && data(p).shell;
	}

	static void shell(ServerPlayer p, boolean on) {
		Data d = data(p);
		if (d.shell == on) return;
		d.shell = on;
		if (on) {
			d.shellFx = newFx();
			sound(p.level(), p.position(), SoundEvents.BEACON_POWER_SELECT, 1, 1.4F);
		} else {
			stopFx(p.level(), d.shellFx);
			sound(p.level(), p.position(), SoundEvents.GLASS_BREAK, 0.6F, 1.5F);
		}
	}

	static void tick(ServerPlayer p, Data d) {
		if (!d.shell) return;
		boolean held = Domains.caught(p);
		if (!Progress.knows(p, Spell.BARRIER) || !Engine.pay(p, Progress.maxEnergy(p) / REST + (held ? HELD : IDLE))) { shell(p, false); return; }
		if (p.tickCount % 10 == 0) fx(p.level(), FxKind.SHELL, d.shellFx, p, p.position(), Vec3.ZERO, held ? 2 : 1, Spell.BARRIER.color, p.tickCount % 1000, p.tickCount % 1000 + 14);
	}

	/** One of those a zone of this player protects: not even its master can hurt it. */
	static boolean shelters(ServerPlayer p, LivingEntity e) {
		if (ZONES.isEmpty()) return false;
		for (Zone z : ZONES) if (z.owner == p && z.holds(e) && peaceful(p, e)) return true;
		return false;
	}

	private static boolean peaceful(ServerPlayer p, LivingEntity e) {
		return !hostile(e) && !(e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p);
	}

	/** As wide as the domain its master could open; one minute at first, three at the top. */
	static void zone(ServerPlayer p) {
		ServerLevel level = p.level();
		float k = Magic.level(p) / (float) Magic.MAX;
		ZONES.removeIf(z -> z.owner == p);
		Zone z = new Zone(p, level, p.position(), Domains.room(p));
		int id = newFx(), life = (int) (1200 + 2400 * k);
		ZONES.add(z);
		sound(level, z.center, SoundEvents.BEACON_ACTIVATE, 3, 1.2F);
		run(p, life, t -> {
			if (!ZONES.contains(z)) return false;
			if (t % 40 == 0) fx(level, FxKind.ZONE, id, null, z.center, Vec3.ZERO, (float) z.radius, Spell.ZONE.color, t, life);
			if (t % 20 == 0) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(z.center, z.radius * 2, z.radius * 2, z.radius * 2), e -> z.holds(e) && (e == p || peaceful(p, e)))) {
				Domains.effect(e, MobEffects.RESISTANCE, 40, e == p ? 0 : 2);
				if (e != p) Domains.effect(e, MobEffects.REGENERATION, 60, 0);
			}
			return true;
		}, () -> {
			ZONES.remove(z);
			stopFx(level, id);
			sound(level, z.center, SoundEvents.BEACON_DEACTIVATE, 3, 1.2F);
		});
	}

	static void clear() {
		ZONES.clear();
	}
}
