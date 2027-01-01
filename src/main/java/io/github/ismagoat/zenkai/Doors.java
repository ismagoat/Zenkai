package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Two doors of the End for each caster: what goes into one comes out of the other, the attacks too. */
final class Doors {
	private static final int LIFE = 1200, REST = 15;
	private static final double WIDE = 1.25;

	/** out = the side one comes out of, always level. */
	private record Door(ServerLevel level, Vec3 at, Vec3 out, int fx, long until) {}

	/** The oldest first. */
	private static final Map<UUID, List<Door>> OPEN = new HashMap<>();
	/** Who has just come out, until when. */
	private static final Map<UUID, Long> PASSED = new HashMap<>();

	private Doors() {}

	static void clear() {
		OPEN.clear();
		PASSED.clear();
	}

	static void open(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 eye = p.getEyePosition(), look = look(p);
		var h = clip(p, eye, eye.add(look.scale(48)));
		boolean wall = h.getType() != HitResult.Type.MISS && h.getDirection().getAxis().isHorizontal();
		Vec3 out = wall ? Vec3.atLowerCornerOf(h.getDirection().getUnitVec3i()) : Spells.flat(p).scale(-1), at = h.getLocation().add(out.scale(0.35));
		// standing on the ground, its foot just above it
		Vec3 floor = clip(p, at.add(0, 0.2, 0), at.add(0, -2, 0)).getLocation();
		at = new Vec3(at.x, Math.max(at.y, floor.y + 1.35), at.z);
		List<Door> list = OPEN.computeIfAbsent(p.getUUID(), u -> new ArrayList<>());
		list.removeIf(d -> { if (d.level == level) return false; stopFx(d.level, d.fx); return true; });
		if (list.size() > 1) stopFx(level, list.removeFirst().fx);
		// a second one gives its time to the first
		List<Door> again = new ArrayList<>();
		long until = level.getGameTime() + LIFE;
		for (Door d : list) again.add(new Door(level, d.at, d.out, d.fx, until));
		again.add(new Door(level, at, out, newFx(), until));
		OPEN.put(p.getUUID(), again);
		for (Door d : again) fx(level, FxKind.PORTAL, d.fx, null, d.at, Vec3.ZERO, d.out, 1.35F, Spell.PORTALS.color, 0, LIFE);
		sound(level, at, SoundEvents.END_PORTAL_FRAME_FILL, 2, 0.6F);
		sound(level, at, SoundEvents.ENDERMAN_TELEPORT, 1, 0.5F);
	}

	static void forget(ServerPlayer p) {
		List<Door> list = OPEN.remove(p.getUUID());
		if (list != null) for (Door d : list) stopFx(d.level, d.fx);
	}

	static void tick(MinecraftServer server) {
		if (OPEN.isEmpty()) return;
		for (List<Door> list : OPEN.values()) {
			list.removeIf(d -> { if (d.level.getGameTime() < d.until) return false; stopFx(d.level, d.fx); return true; });
			if (list.size() == 2) for (int i = 0; i < 2; i++) pass(list.get(i), list.get(1 - i));
		}
		OPEN.values().removeIf(List::isEmpty);
		if (server.getTickCount() % 200 == 0) PASSED.values().removeIf(t -> t < server.overworld().getGameTime() - 100);
	}

	private static void pass(Door in, Door to) {
		long now = in.level.getGameTime();
		if (!in.level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(in.at)) || !to.level.isLoaded(net.minecraft.core.BlockPos.containing(to.at))) return;
		for (Entity e : in.level.getEntities((Entity) null, AABB.ofSize(in.at, 2 * WIDE, 2.8, 2 * WIDE), e -> e.isAlive() && !e.isSpectator() && !e.isPassenger() && !(e instanceof Boss))) {
			if (PASSED.getOrDefault(e.getUUID(), 0L) > now) continue;
			Vec3 c = e.getBoundingBox().getCenter(), v = e.getDeltaMovement(), from = c.subtract(in.at);
			// its middle is in the opening, or will be
			if (Math.abs(from.dot(in.out)) > 0.45 + Math.abs(v.dot(in.out)) + e.getBbWidth() / 2) continue;
			PASSED.put(e.getUUID(), now + REST);
			Vec3 at = to.at.add(to.out.scale(0.7 + e.getBbWidth() / 2)).add(0, e instanceof net.minecraft.world.entity.LivingEntity ? -1.3 : 0, 0);
			Vec3 speed = to.out.scale(Math.max(0.25, v.horizontalDistance())).add(0, v.y, 0);
			float yaw = (float) Math.toDegrees(Math.atan2(-to.out.x, to.out.z));
			if (e instanceof ServerPlayer p) p.teleportTo(to.level, at.x, at.y, at.z, Set.of(), yaw, p.getXRot(), true);
			else { e.teleportTo(at.x, at.y, at.z); if (!(e instanceof Player)) e.setYRot(yaw); }
			move(e, speed);
			e.resetFallDistance();
			sound(to.level, to.at, SoundEvents.ENDERMAN_TELEPORT, 0.7F, 1.5F);
		}
	}

	/** Where a technique that flies from a to b comes out, and its new speed; null = it meets no door. */
	static Vec3[] through(ServerLevel level, Vec3 a, Vec3 b) {
		if (OPEN.isEmpty()) return null;
		Vec3 go = b.subtract(a);
		for (List<Door> list : OPEN.values()) if (list.size() == 2) for (int i = 0; i < 2; i++) {
			Door in = list.get(i), to = list.get(1 - i);
			if (in.level != level) continue;
			double before = a.subtract(in.at).dot(in.out), after = b.subtract(in.at).dot(in.out);
			if (before * after > 0 || before == after) continue;
			Vec3 at = a.add(go.scale(before / (before - after)));
			if (at.distanceTo(in.at) > 1.5) continue;
			return new Vec3[] {to.at.add(to.out.scale(0.6)), to.out.scale(go.length())};
		}
		return null;
	}
}
