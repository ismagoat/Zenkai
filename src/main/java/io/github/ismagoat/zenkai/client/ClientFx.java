package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.Net;
import io.github.ismagoat.zenkai.Shapes;
import java.util.HashMap;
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
		Vec3 pos, dir, side;
		/** pos at the last two ticks, for what is moved by its updates. */
		Vec3 here, last;
		float size;
		/** size, eased between two updates. */
		float show, showO;
		/** Domains only: ground squares (x, y, z of the corner), measured once. */
		int[] floor;
		/** The same tiles, sorted: those alone, and the flat squares of four by four, by their corner. */
		int[] single, square;
	}

	static final Map<Integer, Fx> ACTIVE = new LinkedHashMap<>();
	/** Colour of the summoned, by entity. */
	static final Map<Integer, Integer> TINT = new HashMap<>();
	private static final int WHITE = 0xFFFFFFFF;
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
		f.side = p.side();
		f.size = p.size();
		if (fresh) {
			f.show = f.showO = f.size;
			f.here = f.last = f.pos;
			born(f);
		}
	}

	private static void born(Fx f) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		RandomSource r = mc.level.getRandom();
		double dist = mc.player.position().distanceTo(f.pos);
		if (f.kind.domain()) {
			f.floor = floor(mc.level, f.pos, f.size);
			squares(f);
			if (f.age < 20 && dist < f.size * 1.5) Hud.domain(f.kind.name().toLowerCase(java.util.Locale.ROOT), f.color);
			return;
		}
		switch (f.kind) {
			case FLASH -> {
				boolean own = f.owner == mc.player.getId();
				if (dist < f.size) Hud.flash(WHITE, own ? 6 : 70);
			}
			case MAGIC_ORB -> { if (f.size > 1.5 && dist < 40) Hud.flash(0xFFFFE8FF, 8); }
			case GLITCH -> {
				for (int i = 0; i < 40; i++) particle(dust(i % 3 == 0 ? 0x0A0A0A : f.color, 1.4F),
					f.pos.add(r.nextGaussian() * 0.5, r.nextDouble() * f.size, r.nextGaussian() * 0.5), new Vec3(0, 0.1 + r.nextDouble() * 0.2, 0));
			}
			case GUST -> {
				for (int i = 0; i < 40; i++) particle(ParticleTypes.CLOUD, f.pos, f.dir.add(Draw.unit(r).scale(0.35)).scale(f.size / 14 * (0.5 + r.nextDouble())));
			}
			case IMPACT -> { for (int i = 0; i < 4 + 5 * f.size; i++) particle(ParticleTypes.CRIT, f.pos, f.dir.scale(0.3).add(Draw.unit(r).scale(0.45))); }
			case KIRIN -> { if (dist < 90) Hud.flash(0xFFCFE6FF, 12); }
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
		TINT.clear();
		if (mc.level != level) {
			ACTIVE.clear();
			Anims.clear();
			level = mc.level;
		}
		if (level == null || mc.isPaused()) return;
		ACTIVE.values().removeIf(f -> ++f.age >= f.duration);
		for (Fx f : ACTIVE.values()) {
			f.showO = f.show;
			f.last = f.here;
			f.here = f.pos;
			f.show += (f.size - f.show) * 0.45F;
			if (f.kind == FxKind.SHADOW) TINT.put(f.owner, 0xFF14101E);
			else if (f.kind == FxKind.HOLOGRAM) TINT.put(f.owner, 0xFFFFE98A);
			particles(mc, f);
		}
	}

	private static void particles(Minecraft mc, Fx f) {
		RandomSource r = mc.level.getRandom();
		Entity owner = f.owner == 0 ? null : mc.level.getEntity(f.owner);
		Vec3 at = f.pos.add(f.dir.scale(f.age));
		switch (f.kind) {
			case SUN -> { for (int i = 0; i < 6; i++) particle(i == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, at.add(Draw.unit(r).scale(f.size * 1.05)), Draw.unit(r).scale(0.05)); }
			case SUN_CHARGE -> { if (owner != null) {
				double size = Shapes.genki(Math.min(1, f.show));
				Vec3 o = owner.position().add(0, 3.2 + size, 0);
				for (int i = 0; i < 3; i++) { Vec3 u = Draw.unit(r); particle(ParticleTypes.FLAME, o.add(u.scale(size + 3)), u.scale(-0.18)); }
			} }
			case WAVE -> {
				Vec3 side = f.dir.normalize().cross(new Vec3(0, 1, 0));
				for (int i = 0; i < Math.min(24, 4 + f.size * 1.5); i++) {
					Vec3 o = at.add(side.scale((r.nextDouble() * 2 - 1) * f.size)).add(0, f.side.x * r.nextDouble(), 0);
					particle(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SPLASH, o, f.dir.scale(0.7).add(0, 0.2, 0));
				}
			}
			case PRISON -> { if (owner != null) for (int i = 0; i < 2; i++) particle(ParticleTypes.BUBBLE_POP, owner.getBoundingBox().getCenter().add(Draw.unit(r).scale(f.size)), Vec3.ZERO); }
			case SHURIKEN -> { for (int i = 0; i < 4; i++) particle(ParticleTypes.CLOUD, at.add(Draw.unit(r).scale(f.size * 2)), Draw.unit(r).scale(0.1)); }
			case VORTEX -> { for (int i = 0; i < 8; i++) { Vec3 u = Draw.unit(r); particle(i % 2 == 0 ? ParticleTypes.CLOUD : dust(f.color, 1.4F), f.pos.add(u.scale(f.size)), u.cross(new Vec3(0, 1, 0)).scale(0.35)); } }
			case CHIBAKU -> { for (int i = 0; i < 4; i++) { Vec3 u = Draw.unit(r); particle(dust(i % 2 == 0 ? f.color : 0xFF1A0A24, 1.6F), at.add(u.scale(f.size * 2.4)), u.scale(-0.25)); } }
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
			case CHARGE -> {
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
			case CREST -> { if (owner != null && !firstPerson(owner) && f.age % 3 == 0) particle(dust(f.color, 1.1F), around(owner, r), new Vec3(0, -0.04, 0)); }
			case BLOOD -> { for (int i = 0; i < 2; i++) particle(dust(f.color, 1.2F), at.add(Draw.unit(r).scale(0.2)), new Vec3(0, -0.05, 0)); }
			case DRIP -> {
				// drawn to its owner, or falling where it was shed
				if (owner == null) { if (f.age < 4) for (int i = 0; i < 6; i++) particle(dust(f.color, 1.3F), f.pos.add(Draw.unit(r).scale(0.35)), new Vec3(0, -0.12, 0)); }
				else for (int i = 0; i < 4; i++) particle(dust(f.color, 1.4F), f.pos.lerp(owner.position().add(0, 1, 0), Math.min(1, (f.age + r.nextDouble()) / f.duration)).add(Draw.unit(r).scale(0.15)), Vec3.ZERO);
			}
			case PORTAL -> { if (f.age % 2 == 0) particle(ParticleTypes.PORTAL, f.pos.add(Draw.unit(r).scale(0.9)), Draw.unit(r).scale(0.4)); }
			case SEAL -> { if (owner != null) for (int i = 0; i < 3; i++) { double a = r.nextDouble() * 6.283; particle(dust(f.color, 1.2F), owner.position().add(Math.cos(a) * f.show, 0.1, Math.sin(a) * f.show), new Vec3(0, 0.15, 0)); } }
			case SHADOW -> { if (owner != null) particle(f.age % 4 == 0 ? dust(0x7A3CFF, 1) : dust(0x08040F, 1.6F), around(owner, r), new Vec3(0, 0.08, 0)); }
			case SOUL -> { if (owner != null) {
				double k = Math.min(1, f.age / 25.0);
				Vec3 on = f.pos.lerp(owner.position(), k * k).add(0, 1 + 1.5 * Math.sin(k * Math.PI), 0);
				for (int i = 0; i < 4; i++) particle(dust(i == 0 ? f.color : 0x08040F, 1.8F), on.add(Draw.unit(r).scale(0.3)), Vec3.ZERO);
			} }
			case FLAME -> { if (owner != null) {
				Vec3 look = owner.getLookAngle(), from = FxRenderer.hand(owner, 1, FxRenderer.Hand.RIGHT);
				for (int i = 0; i < 9; i++) particle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, from, look.scale(f.size / 16 * (0.6 + r.nextDouble() * 0.7)).add(Draw.unit(r).scale(0.09)));
			} }
			case THUNDER_ORB -> { for (int i = 0; i < 4; i++) particle(ParticleTypes.ELECTRIC_SPARK, at.add(Draw.unit(r).scale(f.size)), Draw.unit(r).scale(0.4)); }
			case MAGIC_ORB -> { for (int i = 0; i < 5; i++) particle(dust(FxArts.ELEMENTS[i], 1.8F), at.add(Draw.unit(r).scale(f.size * 1.2)), Vec3.ZERO); }
			case WATER -> { if (owner != null) for (int i = 0; i < 4; i++) particle(i == 0 ? ParticleTypes.SPLASH : dust(f.color, 1), around(owner, r), new Vec3(0, 0.12, 0)); }
			case LEVITATE_ORB -> particle(ParticleTypes.END_ROD, at, Draw.unit(r).scale(0.05));
			case DODGE -> { if (owner != null && !firstPerson(owner)) particle(ParticleTypes.PORTAL, around(owner, r), Draw.unit(r).scale(0.3)); }
			case BREATH -> { for (int i = 0; i < 12; i++) {
				double a = r.nextDouble() * 6.283, d = f.size * Math.sqrt(r.nextDouble()) * Math.min(1, f.age / 10.0);
				particle(dust(i % 3 == 0 ? 0xFF9AF0 : 0xB030C0, 2.4F), f.pos.add(Math.cos(a) * d, 0.2 + r.nextDouble() * 0.9, Math.sin(a) * d), new Vec3(0, 0.03, 0));
			} }
			case WRATH -> { if (owner != null && f.size > 0 && !firstPerson(owner)) particle(ParticleTypes.CRIT, around(owner, r), new Vec3(0, 0.3, 0)); }
			case HASTE, HOLOGRAM -> { if (owner != null && !firstPerson(owner)) particle(ParticleTypes.END_ROD, around(owner, r), Vec3.ZERO); }
			case GRAB -> { for (int i = 0; i < 3; i++) particle(dust(f.color, 0.9F), f.pos.add(Draw.unit(r).scale(f.size * 0.7)), Vec3.ZERO); }
			case DOMAIN_BLOOD -> { for (int i = 0; i < 6; i++) particle(dust(i % 2 == 0 ? 0xD01020 : 0x600008, 1.8F), f.pos.add(r.nextGaussian() * 8, 0.3 + r.nextDouble() * 5, r.nextGaussian() * 8), new Vec3(0, 0.05, 0)); }
			case DOMAIN_SHADOWS -> { for (int i = 0; i < 8; i++) particle(dust(i % 2 == 0 ? 0x050208 : 0x3A0010, 2), f.pos.add(r.nextGaussian() * 9, 0.1, r.nextGaussian() * 9), new Vec3(0, 0.15, 0)); }
			case DOMAIN_STAIRS -> { for (int i = 0; i < 3; i++) particle(ParticleTypes.END_ROD, f.pos.add(r.nextGaussian() * 7, 3 + r.nextDouble() * 9, r.nextGaussian() * 7), new Vec3(0, -0.04, 0)); }
			case DOMAIN_SHRINE -> { for (int i = 0; i < 6; i++) particle(ParticleTypes.CRIMSON_SPORE, f.pos.add(r.nextGaussian() * 9, r.nextDouble() * 6, r.nextGaussian() * 9), Vec3.ZERO); }
			default -> { }
		}
	}

	private static Vec3 around(Entity e, RandomSource r) {
		double w = e.getBbWidth() * 0.7;
		return e.position().add((r.nextDouble() * 2 - 1) * w, r.nextDouble() * e.getBbHeight(), (r.nextDouble() * 2 - 1) * w);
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
	private static int[] floor(ClientLevel level, Vec3 c, float r) {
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

	private static void squares(Fx f) {
		int[] all = f.floor;
		java.util.Map<Long, int[]> cells = new java.util.HashMap<>();
		// for each cell its height, and how many tiles have it; a second height spoils it
		for (int i = 0; i < all.length; i += 3) {
			int[] c = cells.computeIfAbsent(cell(all[i], all[i + 2]), k -> new int[2]);
			if (c[1] == 0) c[0] = all[i + 1];
			c[1] += c[0] == all[i + 1] ? 1 : -99;
		}
		int[] single = new int[all.length], square = new int[all.length];
		int n = 0, m = 0;
		for (int i = 0; i < all.length; i += 3) {
			boolean flat = cells.get(cell(all[i], all[i + 2]))[1] == 16;
			if (flat && ((all[i] | all[i + 2]) & 3) != 0) continue;
			int[] to = flat ? square : single;
			int at = flat ? m : n;
			System.arraycopy(all, i, to, at, 3);
			if (flat) m += 3; else n += 3;
		}
		f.single = java.util.Arrays.copyOf(single, n);
		f.square = java.util.Arrays.copyOf(square, m);
	}

	private static long cell(int x, int z) {
		return (long) (x >> 2) << 32 | (z >> 2) & 0xFFFFFFFFL;
	}

	/** Something this player started still follows where they look. */
	static boolean steered(int entity) {
		for (Fx f : ACTIVE.values())
			if (f.owner == entity && (f.kind == FxKind.KAME_BEAM || f.kind == FxKind.RASENGAN || f.kind == FxKind.CHIDORI
				|| f.kind == FxKind.BLACK_BEAM || f.kind == FxKind.FLAME || f.kind == FxKind.GRAB || f.kind == FxKind.BLUE_ORB)) return true;
		return false;
	}

	/** Pose of a player's arms while an effect of theirs runs; null = normal animation. */
	static FxKind pose(int entity) {
		for (Fx f : ACTIVE.values()) {
			if (f.owner != entity) continue;
			switch (f.kind) {
				case HAND_CHARGE, KAME_CHARGE, KAME_BEAM, GENKI_CHARGE, RASENGAN, CHIDORI, RED_CHARGE, PURPLE_CHARGE, KATON_CHARGE, SUN_CHARGE, KIRIN_CHARGE, SHURIKEN_CHARGE, CHARGE, SEAL, BLACK_BEAM, FLAME, GRAB, BLUE_ORB, MAGIC_CHARGE, GUARD -> { return f.kind; }
				default -> { if (f.kind.domain() && f.age < 40) return FxKind.DOMAIN_VOID; }
			}
		}
		return null;
	}
}
