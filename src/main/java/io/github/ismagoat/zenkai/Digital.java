package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The digital: whoever sees the code can edit the world. */
public final class Digital {
	private Digital() {}

	static void cast(ServerPlayer p, Spell s, Data d) {
		switch (s) {
			case MANIPULATE -> manipulate(p, d);
			case CHEAT -> cheat(p, d);
			case CORRUPT -> corrupt(p);
			default -> throw new IllegalStateException(s.id);
		}
	}

	/** The prey follows the crosshair for ten seconds. A second press throws it. */
	private static void manipulate(ServerPlayer p, Data d) {
		ServerLevel level = p.level();
		LivingEntity t = aimEntity(p, Progress.perk(p, Art.DIGITAL, 40) ? 70 : 45, 0.7);
		if (t == null) { refund(p, Spell.MANIPULATE); return; }
		d.grab = t;
		d.thrown = false;
		int id = newFx();
		double dist = Math.clamp(t.distanceTo(p), 4 + t.getBbWidth(), 14);
		sound(level, t.position(), SoundEvents.BEACON_ACTIVATE, 1.5F, 1.8F);
		run(p, 200, k -> {
			if (!t.isAlive() || t.level() != level || d.grab != t || d.thrown) return false;
			Vec3 c = t.getBoundingBox().getCenter(), go = p.getEyePosition().add(look(p).scale(dist)).subtract(c).scale(0.35);
			move(t, go.length() > 1.8 ? go.normalize().scale(1.8) : go);
			t.resetFallDistance();
			fx(level, FxKind.GRAB, id, p, c, Vec3.ZERO, t.getBbHeight(), Spell.MANIPULATE.color, k, k + 5);
			return true;
		}, () -> {
			stopFx(level, id);
			boolean hurl = d.thrown && d.grab == t;
			if (d.grab == t) d.grab = null;
			d.thrown = false;
			if (hurl && t.isAlive()) hurl(p, t, look(p));
		});
	}

	private static void hurl(ServerPlayer p, LivingEntity t, Vec3 dir) {
		move(t, dir.scale(3));
		sound(p.level(), t.position(), SoundEvents.WIND_CHARGE_BURST.value(), 2, 0.7F);
		// until it lands, however high it was thrown
		run(p, 160, k -> {
			if (!t.isAlive() || t.level() != p.level()) return false;
			if (k < 2 || !t.horizontalCollision && !t.verticalCollision) return true;
			t.resetFallDistance();
			Vec3 at = t.getBoundingBox().getCenter();
			int times = Progress.perk(p, Art.DIGITAL, 40) ? 2 : 1;
			hit(p, t, 26 * times);
			for (LivingEntity e : around(p, at, 3)) if (e != t) hit(p, e, 12 * times);
			fx(p.level(), FxKind.BLAST, newFx(), null, at, Vec3.ZERO, 3, Spell.MANIPULATE.color, 0, 12);
			sound(p.level(), at, SoundEvents.GENERIC_EXPLODE.value(), 1, 1.4F);
			return false;
		}, null);
	}

	/** Out of any domain, for everything that is left. */
	private static void cheat(ServerPlayer p, Data d) {
		ServerLevel level = p.level();
		List<Domains.Domain> in = Domains.all(p);
		if (in.isEmpty()) { refund(p, Spell.CHEAT, "no_domain"); return; }
		// out of the first one, and further the same way as long as another is in the way
		Vec3 out = p.position().subtract(in.getFirst().center).multiply(1, 0, 1);
		out = out.lengthSqr() < 0.01 ? Spells.flat(p) : out.normalize();
		Vec3 at = in.getFirst().center.add(out.scale(in.getFirst().radius + 4));
		for (int i = 0; i < 200; i++) {
			Vec3 now = at;
			if (in.stream().noneMatch(o -> now.distanceTo(o.center) < o.radius + 3)) break;
			at = at.add(out.scale(2));
		}
		Vec3 to = Spells.room(p, at);
		// inside a hill: on top of it
		if (to == null) to = new Vec3(at.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z)), at.z);
		to = Arena.inside(level, to, 2);
		for (Domains.Domain o : in) o.escaped.add(p.getUUID());
		if (!free(p)) d.energy = 0;
		d.noFall = 200;
		fx(level, FxKind.GLITCH, newFx(), null, p.position(), Vec3.ZERO, 1.8F, Spell.CHEAT.color, 0, 16);
		p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
		fx(level, FxKind.GLITCH, newFx(), null, to, Vec3.ZERO, 1.8F, Spell.CHEAT.color, 0, 16);
		sound(level, to, SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.5F);
	}

	private static void corrupt(ServerPlayer p) {
		LivingEntity t = aimEntity(p, 35, 0.6);
		if (t == null) { refund(p, Spell.CORRUPT); return; }
		corrupt(p, t);
		if (!Progress.perk(p, Art.DIGITAL, 45)) return;
		// the virus spreads to the enemies around
		List<LivingEntity> near = new ArrayList<>(around(p, t.getBoundingBox().getCenter(), 7));
		near.removeIf(e -> e == t || !foe(p, e));
		for (int i = 0; i < Math.min(3, near.size()); i++) corrupt(p, near.get(i));
	}

	private static void corrupt(ServerPlayer p, LivingEntity t) {
		glitch(p, t);
		later(p, 12, () -> {
			if (!canHit(p, t) || t.level() != p.level()) return;
			glitch(p, t);
			if (t instanceof ServerPlayer q) {
				Away.begin(q, GameType.SPECTATOR, p instanceof Ghost ? 60 : 200, true, true);
				q.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("zenkai.corrupted"));
			} else if (boss(t)) execute(p, t, true);
			else erase(p, t);
		});
	}

	/** No corpse, no loot: it was never there. */
	private static void erase(ServerPlayer p, LivingEntity t) {
		Progress.hurt(p, Art.DIGITAL, t, t.getHealth());
		recycle(p);
		t.discard();
	}

	/** In the matrix a single blow deletes. A totem still saves its bearer. */
	static void delete(ServerPlayer p, LivingEntity t) {
		glitch(p, t);
		if (!(t instanceof Player || boss(t))) { erase(p, t); return; }
		deleted = t;
		try { hitExact(p, t, 100 + t.getMaxHealth() * 20); }
		finally { deleted = null; }
	}

	/** The one being deleted: it leaves nothing behind. */
	private static LivingEntity deleted;

	public static boolean deleted(LivingEntity t) {
		return t == deleted;
	}

	private static void glitch(ServerPlayer p, LivingEntity t) {
		fx(p.level(), FxKind.GLITCH, newFx(), null, t.position(), Vec3.ZERO, t.getBbHeight(), Spell.CORRUPT.color, 0, 14);
		sound(p.level(), t.position(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.2F, 1.9F);
	}
}
