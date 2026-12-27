package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.Net;
import io.github.ismagoat.zenkai.Shapes;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Effects running on this client. */
final class ClientFx {
	static final class Fx {
		FxKind kind;
		int id, owner, color, age, duration;
		Vec3 pos, dir;
		float size;
		/** size, eased between two updates. */
		float show, showO;
		/** Domains only: ground squares (x, y, z of the corner), measured once. */
		int[] floor;
	}

	static final Map<Integer, Fx> ACTIVE = new LinkedHashMap<>();
	private static ClientLevel level;

	private ClientFx() {}

	static void start(Net.Fx p) {
		if (p.kind() < 0 || p.kind() >= FxKind.ALL.length) return;
		Fx f = ACTIVE.get(p.id());
		boolean fresh = f == null;
		if (fresh) {
			f = new Fx();
			ACTIVE.put(p.id(), f);
		}
		f.kind = FxKind.ALL[p.kind()];
		f.id = p.id();
		f.owner = p.owner();
		f.color = p.color();
		f.age = p.age();
		f.duration = p.duration();
		f.pos = p.pos();
		f.dir = p.dir();
		f.size = p.size();
		if (fresh) {
			f.show = f.showO = f.size;
			born(f);
		}
	}

	private static void born(Fx f) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		RandomSource r = mc.level.getRandom();
		double dist = mc.player.position().distanceTo(f.pos);
		switch (f.kind) {
			case DOMAIN_VOID, DOMAIN_SHRINE -> {
				f.floor = floor(mc.level, f.pos, f.size, f.kind == FxKind.DOMAIN_SHRINE);
				if (f.age < 20 && dist < f.size * 1.5) Hud.domain(f.kind == FxKind.DOMAIN_VOID ? "domain_void" : "domain_shrine", f.color);
			}
			case BLACK_FLASH -> { if (dist < 24) Hud.flash(0xFF1A0004, 5); }
			case PURPLE_ORB -> { if (f.size > 2 && dist < 40) Hud.flash(0xFFD9A6FF, 9); }
			case KAME_BEAM -> { if (f.size > 1 && dist < 24) Hud.flash(0xFFBFEAFF, 5); }
			case BLAST -> {
				int n = (int) Math.min(40, 6 + f.size * 3);
				for (int i = 0; i < n; i++) {
					Vec3 v = Draw.unit(r).scale(0.06 * f.size + 0.1);
					particle(i % 3 == 0 ? ParticleTypes.LARGE_SMOKE : dust(f.color, 1.6F), f.pos.add(v.scale(3)), v);
				}
				if (f.size > 4) particle(ParticleTypes.EXPLOSION_EMITTER, f.pos, Vec3.ZERO);
				if (f.size > 12 && dist < 90) Hud.flash(0xFFFFFFFF, 10);
			}
			case POOF -> { for (int i = 0; i < 24; i++) particle(ParticleTypes.CLOUD, f.pos.add(r.nextGaussian() * 0.35, r.nextDouble() * 1.9, r.nextGaussian() * 0.35), Draw.unit(r).scale(0.05)); }
			case SHOCKWAVE -> {
				for (int i = 0; i < 48; i++) {
					double a = Math.PI * 2 * i / 48;
					particle(ParticleTypes.CLOUD, f.pos.add(Math.cos(a), -0.7, Math.sin(a)), new Vec3(Math.cos(a), 0.05, Math.sin(a)).scale(f.size / 16));
				}
			}
			default -> { }
		}
	}

	static void stop(int id) {
		ACTIVE.remove(id);
	}

	static void tick(Minecraft mc) {
		if (mc.level != level) {
			ACTIVE.clear();
			level = mc.level;
		}
		if (level == null || mc.isPaused()) return;
		ACTIVE.values().removeIf(f -> ++f.age >= f.duration);
		for (Fx f : ACTIVE.values()) {
			f.showO = f.show;
			f.show += (f.size - f.show) * 0.45F;
			particles(mc, f);
		}
	}

	private static void particles(Minecraft mc, Fx f) {
		RandomSource r = mc.level.getRandom();
		Entity owner = f.owner == 0 ? null : mc.level.getEntity(f.owner);
		Vec3 at = f.pos.add(f.dir.scale(f.age));
		switch (f.kind) {
			case BLUE_ORB -> { for (int i = 0; i < 4; i++) { Vec3 u = Draw.unit(r); particle(dust(f.color, 1.1F), f.pos.add(u.scale(5)), u.scale(-0.4)); } }
			case RED_ORB, KI, GENKI -> particle(dust(f.color, 1 + f.size * 0.4F), at.add(Draw.unit(r).scale(f.size)), Vec3.ZERO);
			case PURPLE_ORB -> { for (int i = 0; i < 6; i++) particle(dust(i % 2 == 0 ? 0xB04CFF : 0xFFB0FF, 2), at.add(Draw.unit(r).scale(f.size * 1.3)), Vec3.ZERO); }
			case FIREBALL -> { for (int i = 0; i < 8; i++) particle(i % 4 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, at.add(Draw.unit(r).scale(f.size)), Draw.unit(r).scale(0.04)); }
			case KATON_CHARGE -> { if (owner != null) particle(ParticleTypes.FLAME, owner.getEyePosition().add(owner.getLookAngle().scale(0.6)), owner.getLookAngle().scale(0.1).add(Draw.unit(r).scale(0.03))); }
			case AMATERASU -> {
				Vec3 b = owner != null ? owner.position() : f.pos;
				double w = owner != null ? owner.getBbWidth() * 0.6 : f.size * 0.8, h = owner != null ? owner.getBbHeight() : 0.4;
				for (int i = 0; i < 3; i++) particle(i == 0 ? ParticleTypes.LARGE_SMOKE : dust(0x100008, 1.8F), b.add(r.nextGaussian() * w, r.nextDouble() * h, r.nextGaussian() * w), new Vec3(0, 0.08, 0));
			}
			case HEAL -> { if (owner != null) for (int i = 0; i < 3; i++) particle(ParticleTypes.HAPPY_VILLAGER, owner.position().add(r.nextGaussian() * 0.5, r.nextDouble() * 2, r.nextGaussian() * 0.5), Vec3.ZERO); }
			case CHARGE, SSJ -> {
				if (owner != null && !firstPerson(owner)) {
					double a = r.nextDouble() * 6.283;
					particle(dust(f.color, 1), owner.position().add(Math.cos(a) * 0.8, 0.1, Math.sin(a) * 0.8), new Vec3(0, 0.25, 0));
				}
			}
			case KAME_CHARGE, GENKI_CHARGE -> {
				if (owner != null) {
					Vec3 c = f.kind == FxKind.KAME_CHARGE ? FxRenderer.hand(owner, 1, FxRenderer.Hand.HIP) : owner.position().add(0, 3.2 + Shapes.genki(Math.min(1, f.show)), 0);
					double d = f.kind == FxKind.KAME_CHARGE ? 1.5 : 8;
					for (int i = 0; i < 3; i++) { Vec3 u = Draw.unit(r); particle(dust(f.color, 0.8F), c.add(u.scale(d)), u.scale(-0.12 * d)); }
				}
			}
			case RASENGAN, CHIDORI -> {
				if (owner != null) particle(f.kind == FxKind.CHIDORI ? ParticleTypes.ELECTRIC_SPARK : dust(f.color, 0.8F), FxRenderer.hand(owner, 1, FxRenderer.Hand.RIGHT).add(Draw.unit(r).scale(0.4)), Draw.unit(r).scale(0.2));
			}
			case DOMAIN_SHRINE -> { for (int i = 0; i < 6; i++) particle(ParticleTypes.CRIMSON_SPORE, f.pos.add(r.nextGaussian() * 9, r.nextDouble() * 6, r.nextGaussian() * 9), Vec3.ZERO); }
			default -> { }
		}
	}

	static boolean firstPerson(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	private static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(rgb & 0xFFFFFF, Math.min(4, size));
	}

	private static void particle(ParticleOptions p, Vec3 at, Vec3 speed) {
		level().addParticle(p, at.x, at.y, at.z, speed.x, speed.y, speed.z);
	}

	private static ClientLevel level() {
		return Minecraft.getInstance().level;
	}

	/** Top faces around a domain; follows caves and hills, unlike a height map. */
	private static int[] floor(ClientLevel level, Vec3 c, float r, boolean sparse) {
		int n = (int) r, count = 0;
		int[] out = new int[(2 * n + 1) * (2 * n + 1) * 3];
		BlockPos o = BlockPos.containing(c);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
			if (x * x + z * z > r * r) continue;
			for (int y = 6; y >= -10; y--) {
				pos.set(o.getX() + x, o.getY() + y, o.getZ() + z);
				if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
				pos.move(0, 1, 0);
				if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) break;
				out[count++] = pos.getX();
				out[count++] = pos.getY();
				out[count++] = pos.getZ();
				break;
			}
		}
		return java.util.Arrays.copyOf(out, count);
	}

	/** Pose of a player's arms while an effect of theirs runs; null = normal animation. */
	static FxKind pose(int entity) {
		for (Fx f : ACTIVE.values()) {
			if (f.owner != entity) continue;
			switch (f.kind) {
				case HAND_CHARGE, KAME_CHARGE, KAME_BEAM, GENKI_CHARGE, RASENGAN, CHIDORI, RED_CHARGE, PURPLE_CHARGE, KATON_CHARGE, CHARGE -> { return f.kind; }
				case DOMAIN_VOID, DOMAIN_SHRINE -> { if (f.age < 40) return f.kind; }
				default -> { }
			}
		}
		return null;
	}
}
