package io.github.ismagoat.zenkai;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One dimension for every fight: round floors in the void, one per slot and far from each other. */
final class Arena {
	static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, ZenkaiMod.id("arena"));
	/** Radius of the floor, height of its surface, depth down to the bedrock, and how high one may go. */
	static final int R = 34, FLOOR = 64, DEEP = 6, SKY = 46;
	private static final int APART = 1024, QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** Blocks of an arena: ground, its pattern, wall, light. */
	private record Style(Block ground, Block pattern, Block wall, Block light) {}

	private Arena() {}

	static boolean is(Level level) {
		return level.dimension() == KEY;
	}

	/** Middle of a slot, where one stands. */
	static Vec3 center(int slot) {
		return new Vec3(slot * APART + 0.5, FLOOR + 1, 0.5);
	}

	private static Vec3 near(Vec3 at) {
		return center((int) Math.max(0, Math.round(at.x / APART)));
	}

	/** The closest point inside the arena; the same one everywhere else. */
	static Vec3 inside(Level level, Vec3 at, double margin) {
		if (!is(level)) return at;
		Vec3 c = near(at), out = at.subtract(c).horizontal();
		double max = R - margin, y = Math.min(at.y, FLOOR + SKY);
		if (out.length() > max) out = out.normalize().scale(max);
		return new Vec3(c.x + out.x, y, c.z + out.z);
	}

	/** Nobody leaves: brings back whoever went over the edge, or into the void. */
	static void keep(Entity e) {
		Vec3 at = e.position(), in = inside(e.level(), at, 0.8);
		if (at.y < FLOOR - DEEP - 6) {
			Vec3 c = near(at);
			e.teleportTo(c.x, c.y + 1, c.z);
			Engine.move(e, Vec3.ZERO);
			e.resetFallDistance();
		} else if (in.distanceToSqr(at) > 1e-6) {
			e.teleportTo(in.x, in.y, in.z);
			Vec3 back = near(at).subtract(in).horizontal().normalize().scale(0.25);
			Engine.move(e, new Vec3(back.x, Math.min(e.getDeltaMovement().y, 0), back.z));
		}
	}

	private static Style style(Art a) {
		return switch (a) {
			case INFINI -> new Style(Blocks.CALCITE, Blocks.LAPIS_BLOCK, Blocks.QUARTZ_BRICKS, Blocks.SEA_LANTERN);
			case TRANCHANT -> new Style(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.SHROOMLIGHT);
			case SANG -> new Style(Blocks.NETHERRACK, Blocks.REDSTONE_BLOCK, Blocks.CRIMSON_PLANKS, Blocks.SHROOMLIGHT);
			case OMBRES -> new Style(Blocks.BLACK_CONCRETE, Blocks.PURPLE_TERRACOTTA, Blocks.DEEPSLATE_TILES, Blocks.PEARLESCENT_FROGLIGHT);
			case END -> new Style(Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR, Blocks.PEARLESCENT_FROGLIGHT);
			case JUGEMENT -> new Style(Blocks.SMOOTH_SANDSTONE, Blocks.GOLD_BLOCK, Blocks.CUT_SANDSTONE, Blocks.OCHRE_FROGLIGHT);
			case LUMIERE -> new Style(Blocks.SMOOTH_QUARTZ, Blocks.YELLOW_STAINED_GLASS, Blocks.QUARTZ_PILLAR, Blocks.SEA_LANTERN);
			case DIGITAL -> new Style(Blocks.GRAY_CONCRETE, Blocks.LIME_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.VERDANT_FROGLIGHT);
			case FEU -> new Style(Blocks.STRIPPED_OAK_WOOD, Blocks.RED_TERRACOTTA, Blocks.DARK_OAK_PLANKS, Blocks.SHROOMLIGHT);
			case FOUDRE -> new Style(Blocks.CUT_COPPER, Blocks.YELLOW_CONCRETE, Blocks.POLISHED_DEEPSLATE, Blocks.OCHRE_FROGLIGHT);
			case EAU -> new Style(Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.SEA_LANTERN);
			case VENT -> new Style(Blocks.SMOOTH_STONE, Blocks.CYAN_TERRACOTTA, Blocks.BAMBOO_PLANKS, Blocks.VERDANT_FROGLIGHT);
			case TERRE -> new Style(Blocks.PACKED_MUD, Blocks.MUD_BRICKS, Blocks.STONE_BRICKS, Blocks.OCHRE_FROGLIGHT);
			case ENERGIE, CLONAGE, DEPLACEMENT, AVATAR, INVERSION, BARRIERE -> new Style(Blocks.ORANGE_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA, Blocks.OCHRE_FROGLIGHT);
		};
	}

	/** Block of an arena at a place counted from the middle of the floor, null = air. */
	private static Block at(Style s, int x, int y, int z) {
		double d = Math.sqrt(x * x + z * z);
		if (d > R + 1.5) return null;
		if (y < -DEEP) return null;
		if (y == -DEEP) return Blocks.BEDROCK;
		if (y < 0) return s.ground;
		double turn = Math.atan2(z, x) / Math.PI * 6;
		boolean spoke = Math.abs(turn - Math.round(turn)) * d * Math.PI / 6 < 0.8;
		if (y == 0) {
			if (spoke && Math.abs(d - 24) < 0.8) return s.light;
			if (d < 2.5 || Math.abs(d - 12) < 0.6 || Math.abs(d - 24) < 0.6 || spoke && d > 12 || d > R) return s.pattern;
			return s.ground;
		}
		if (d <= R) return null;
		if (spoke) return y < 9 ? s.wall : y == 9 ? s.light : null;
		return y < 4 ? s.wall : null;
	}

	/** Keeps the whole floor loaded for two seconds: to be asked again during all the fight. */
	static void hold(ServerLevel level, int slot) {
		level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, ChunkPos.containing(BlockPos.containing(center(slot))), 5);
	}

	/** Creatures can stand there. One that comes too early is put away with the ground, and lost. */
	static boolean ready(ServerLevel level, Vec3 at) {
		BlockPos pos = BlockPos.containing(at);
		return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.containing(pos).pack());
	}

	/** Builds the arena, or repairs what the last fight broke. */
	static void build(ServerLevel level, int slot, Art art) {
		Style s = style(art);
		Vec3 c = center(slot);
		int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z), n = R + 2;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
			var chunk = level.getChunk(cx + x >> 4, cz + z >> 4);
			for (int y = -DEEP; y <= SKY + 8; y++) {
				Block want = at(s, x, y, z);
				if (want == null && y > 9 && chunk.getSection(chunk.getSectionIndex(FLOOR + y)).hasOnlyAir()) {
					// nothing was built up there
					y |= 15;
					continue;
				}
				pos.set(cx + x, FLOOR + y, cz + z);
				BlockState state = (want == null ? Blocks.AIR : want).defaultBlockState();
				if (chunk.getBlockState(pos) != state) level.setBlock(pos.immutable(), state, QUIET);
			}
		}
		clear(level, slot);
	}

	/** A sound patch of floor, for what appears when the fight is over. */
	static void patch(ServerLevel level, int slot, Art art, int x, int z) {
		Style s = style(art);
		Vec3 c = center(slot);
		for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) for (int y = -DEEP; y <= 4; y++) {
			Block want = at(s, x + i, y, z + k);
			level.setBlock(BlockPos.containing(c.x + x + i, FLOOR + y, c.z + z + k), (want == null ? Blocks.AIR : want).defaultBlockState(), QUIET);
		}
	}

	/** Whatever lies there is lost: objects on the ground, creatures, everything but the players and what is in a fight. */
	static void clear(ServerLevel level, int slot) {
		for (Entity e : new ArrayList<>(level.getEntities((Entity) null, AABB.ofSize(center(slot), R * 2 + 40, 200, R * 2 + 40),
			e -> !(e instanceof ServerPlayer) && !(e instanceof Boss b && b.foe != null) && Servants.of(e) == null && !e.entityTags().contains(Engine.CLONE_TAG)))) e.discard();
	}
}
