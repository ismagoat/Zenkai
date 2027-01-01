package io.github.ismagoat.zenkai;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Each keeper has its place on the surface, always the same in a world, far from where one starts. Clerics sell the
 * maps. Once beaten it is gone, until somebody calls it back: a block of diamond at its place, set alight.
 */
public final class Wild {
	/** Distance from the start of the world, then the distances at which it is felt and at which it appears. */
	private static final int NEAREST = 2000, FURTHEST = 8000, FELT = 192, SEEN = 72, CALL = 24;

	private record Place(int x, int z, boolean beaten) {
		private static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("x").forGetter(Place::x), Codec.INT.fieldOf("z").forGetter(Place::z), Codec.BOOL.fieldOf("beaten").forGetter(Place::beaten)).apply(i, Place::new));

		private double distance(double x, double z) {
			return Math.hypot(this.x - x, this.z - z);
		}
	}

	private static final AttachmentType<Map<String, Place>> TYPE = AttachmentRegistry.create(ZenkaiMod.id("places"), b -> b.persistent(Codec.unboundedMap(Codec.STRING, Place.CODEC)));
	/** Who has already been told about which one, until they go away. */
	private static final Set<String> TOLD = new HashSet<>();

	private Wild() {}

	static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!(player instanceof ServerPlayer p) || p.level().dimension() != Level.OVERWORLD || !p.getItemInHand(hand).is(Items.FLINT_AND_STEEL)
				|| !p.level().getBlockState(hit.getBlockPos()).is(Blocks.DIAMOND_BLOCK) || !p.mayInteract(p.level(), hit.getBlockPos())) return InteractionResult.PASS;
			return call(p.level(), hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

	// ---- places ----

	private static Map<String, Place> places(ServerLevel level) {
		Map<String, Place> m = level.getAttached(TYPE);
		if (m == null) return Map.of();
		// the keeper of the spirit became that of the blood, and did not move
		if (m.containsKey("esprit")) {
			m = new HashMap<>(m);
			Place at = m.remove("esprit");
			m.putIfAbsent(Art.SANG.id, at);
			m = Map.copyOf(m);
			level.setAttached(TYPE, m);
		}
		return m;
	}

	private static void put(ServerLevel level, Art a, Place at) {
		Map<String, Place> m = new HashMap<>(places(level));
		m.put(a.id, at);
		level.setAttached(TYPE, Map.copyOf(m));
	}

	/** Where a keeper lives. Chosen once, from the shape of the world: nothing has to be generated. */
	private static Place place(ServerLevel level, Art a) {
		Place known = places(level).get(a.id);
		if (known != null) return known;
		RandomSource r = RandomSource.create(level.getSeed() ^ a.id.hashCode() * 0x9E3779B97F4A7C15L);
		var source = level.getChunkSource();
		BlockPos start = level.getRespawnData().pos();
		Place at = null;
		for (int i = 0; i < 60; i++) {
			double turn = r.nextDouble() * Math.PI * 2, far = NEAREST + r.nextDouble() * (FURTHEST - NEAREST);
			int x = start.getX() + (int) (Math.cos(turn) * far), z = start.getZ() + (int) (Math.sin(turn) * far);
			// two keepers do not share a hill
			if (places(level).values().stream().anyMatch(o -> o.distance(x, z) < 600)) continue;
			at = new Place(x, z, false);
			int top = source.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState());
			// neither sea nor lake
			if (top == source.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState())) break;
		}
		put(level, a, at);
		return at;
	}

	static void tick(MinecraftServer server) {
		ServerLevel level = server.overworld();
		// one at a time, so that nobody feels it
		if (places(level).size() < 14) for (Art a : Art.ALL) if (a.guarded() && !places(level).containsKey(a.id)) { place(level, a); break; }
		if (server.getTickCount() % 40 != 20) return;
		if (TOLD.size() > 500) TOLD.clear();
		for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator()) for (Art a : Art.ALL) {
			Place at = a.guarded() ? places(level).get(a.id) : null;
			if (at == null) continue;
			double d = at.distance(p.getX(), p.getZ());
			String key = p.getUUID() + a.id;
			if (d > FELT * 1.6) TOLD.remove(key);
			if (at.beaten || d > FELT || Duel.fought(a)) continue;
			if (TOLD.add(key)) tell(p, a, at);
			if (d < SEEN) appear(level, a, at);
		}
	}

	/** On firm ground, as close as possible to its place. */
	private static void appear(ServerLevel level, Art a, Place at) {
		if (!level.isPositionEntityTicking(new BlockPos(at.x, level.getSeaLevel(), at.z))) return;
		if (!level.getEntitiesOfClass(Boss.class, new AABB(at.x - 60, level.getMinY(), at.z - 60, at.x + 60, level.getMaxY(), at.z + 60), b -> b.art() == a).isEmpty()) return;
		Vec3 ground = null;
		for (int i = 0; i < 80 && ground == null; i++) {
			double turn = i * 2.4, far = Math.sqrt(i) * 1.8;
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at.x + Math.cos(turn) * far, 0, at.z + Math.sin(turn) * far));
			if (level.getFluidState(top.below()).isEmpty() && level.getBlockState(top.below()).isFaceSturdy(level, top.below(), net.minecraft.core.Direction.UP)) ground = Vec3.atBottomCenterOf(top);
		}
		if (ground == null) ground = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(at.x, 0, at.z)));
		Boss b = Duel.appear(level, ground, a);
		if (b != null) b.setHomeTo(BlockPos.containing(ground), 10);
	}

	private static void tell(ServerPlayer p, Art a, Place at) {
		// 0 = south, then clockwise, like the yaw
		double yaw = Math.toDegrees(Math.atan2(-(at.x - p.getX()), at.z - p.getZ()));
		String[] names = {"s", "sw", "w", "nw", "n", "ne", "e", "se"};
		p.sendSystemMessage(Component.translatable("zenkai.presence", Component.translatable("zenkai.dir." + names[Math.floorMod(Math.round(yaw / 45), 8)])).withColor(a.color & 0xFFFFFF));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.5F, 0.6F);
	}

	/** Whether this duel was asked for at the place of the keeper. */
	static boolean home(MinecraftServer server, Art a, Duel.Saved s) {
		Place at = places(server.overworld()).get(a.id);
		return at != null && s.dim().equals("minecraft:overworld") && at.distance(s.x(), s.z()) < 80;
	}

	static void beaten(MinecraftServer server, Art a, Duel.Saved s) {
		if (home(server, a, s)) put(server.overworld(), a, new Place(places(server.overworld()).get(a.id).x, places(server.overworld()).get(a.id).z, true));
	}

	/** The ritual: whoever was beaten here comes back. */
	private static boolean call(ServerLevel level, BlockPos pos) {
		for (Art a : Art.ALL) {
			Place at = a.guarded() ? places(level).get(a.id) : null;
			if (at == null || !at.beaten || at.distance(pos.getX(), pos.getZ()) > CALL) continue;
			level.removeBlock(pos, false);
			Vec3 c = Vec3.atBottomCenterOf(pos);
			Avatar.lightning(level, c);
			Engine.fx(level, FxKind.SHOCKWAVE, Engine.newFx(), null, c.add(0, 1, 0), Vec3.ZERO, 12, a.color, 0, 20);
			Engine.sound(level, c, SoundEvents.WARDEN_ROAR, 3, 0.8F);
			put(level, a, new Place(at.x, at.z, false));
			appear(level, a, at);
			return true;
		}
		return false;
	}

	// ---- maps ----

	private static boolean map(MerchantOffer o) {
		return o.getResult().get(DataComponents.ITEM_NAME) instanceof Component n && n.getContents() instanceof TranslatableContents t && t.getKey().equals("zenkai.map");
	}

	/** Each master cleric sells the map to one of the keepers that live the closest. */
	public static void offer(Villager v, MerchantOffers offers, boolean master) {
		if (!master) { offers.removeIf(Wild::map); return; }
		if (!(v.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
		if (offers.stream().anyMatch(Wild::map)) return;
		List<Art> near = new ArrayList<>();
		for (Art a : Art.ALL) if (a.guarded() && !place(level, a).beaten) near.add(a);
		if (near.isEmpty()) return;
		near.sort(java.util.Comparator.comparingDouble(a -> place(level, a).distance(v.getX(), v.getZ())));
		Art a = near.get(Math.floorMod(v.getUUID().hashCode(), Math.min(4, near.size())));
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 24), Optional.of(new ItemCost(Items.COMPASS)), map(level, a), 1, 10, 0));
	}

	static ItemStack map(ServerLevel level, Art a) {
		Place at = place(level, a);
		ItemStack map = MapItem.create(level, at.x, at.z, (byte) 2, true, true);
		MapItem.renderBiomePreviewMap(level, map);
		MapItemSavedData.addTargetDecoration(map, new BlockPos(at.x, level.getSeaLevel(), at.z), "+", MapDecorationTypes.RED_X);
		map.set(DataComponents.ITEM_NAME, Component.translatable("zenkai.map", Boss.name(a)));
		return map;
	}
}
