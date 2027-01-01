package io.github.ismagoat.zenkai;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/** An old book found in a chest: it shows the hand signs of one technique. Whoever read it remembers them. */
public final class Grimoire extends Item {
	public static final Map<Spell, Item> ALL = new EnumMap<>(Spell.class);
	/** The signs a player has read. */
	private static final AttachmentType<List<String>> TYPE = AttachmentRegistry.create(ZenkaiMod.id("signs"), b -> b.persistent(Codec.STRING.listOf()).copyOnDeath());
	/** Which chests hide the books of each element; the deepest ones have them all. */
	private static final Map<Art, List<String>> PLACES = Map.of(
		Art.FEU, List.of("nether_bridge", "bastion", "ruined_portal"),
		Art.FOUDRE, List.of("desert_pyramid", "jungle_temple", "woodland_mansion"),
		Art.EAU, List.of("shipwreck", "underwater_ruin", "buried_treasure"),
		Art.VENT, List.of("pillager_outpost", "igloo", "village"),
		Art.TERRE, List.of("abandoned_mineshaft", "simple_dungeon", "trial_chambers"));
	private static final List<String> DEEP = List.of("stronghold", "ancient_city", "end_city");

	private final Spell spell;

	private Grimoire(Spell spell, Properties properties) {
		super(properties);
		this.spell = spell;
	}

	static void register() {
		for (Spell s : Spell.ALL) {
			if (Signs.of(s) == null) continue;
			var key = ResourceKey.create(Registries.ITEM, ZenkaiMod.id("grimoire_" + s.id));
			ALL.put(s, Registry.register(BuiltInRegistries.ITEM, key, new Grimoire(s, new Item.Properties().setId(key).stacksTo(1).rarity(s.last() ? Rarity.EPIC : Rarity.UNCOMMON))));
		}
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			String key = table.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
			if (!key.startsWith("chests/")) return;
			Spell s = draw(key, context.getRandom());
			if (s != null) drops.add(new ItemStack(ALL.get(s)));
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> ALL.values().forEach(out::accept));
		ServerPlayerEvents.JOIN.register(Grimoire::sync);
	}

	/** What a chest hides: most of the time nothing. */
	static Spell draw(String chest, RandomSource r) {
		boolean deep = DEEP.stream().anyMatch(chest::contains);
		float chance = deep ? 0.35F : 0;
		List<Spell> can = new ArrayList<>();
		for (Spell s : ALL.keySet()) {
			// the first signs come with the scroll
			if (s == Signs.first(s.art)) continue;
			boolean here = PLACES.getOrDefault(s.art, List.of()).stream().anyMatch(chest::contains);
			// villages have a lot of chests
			if (here) chance = Math.max(chance, chest.contains("village") ? 0.1F : 0.28F);
			if (!deep && !here) continue;
			// the strongest ones are deep below, and rare anywhere else
			int weight = s.last() ? deep ? 3 : 1 : deep ? 2 : s.level >= 18 ? 2 : 4;
			for (int i = 0; i < weight; i++) can.add(s);
		}
		return can.isEmpty() || r.nextFloat() >= chance ? null : can.get(r.nextInt(can.size()));
	}

	// ---- what is remembered ----

	static Set<Spell> known(ServerPlayer p) {
		Set<Spell> set = new HashSet<>();
		List<String> read = p.getAttachedOrElse(TYPE, List.of());
		for (Spell s : ALL.keySet()) if (Progress.open(p) || read.contains(s.id) || s == Signs.first(s.art) && Progress.learned(p, s.art)) set.add(s);
		return set;
	}

	static void learn(ServerPlayer p, Spell s) {
		List<String> read = new ArrayList<>(p.getAttachedOrElse(TYPE, List.of()));
		if (!read.contains(s.id)) {
			read.add(s.id);
			p.setAttached(TYPE, List.copyOf(read));
		}
		sync(p);
	}

	static void sync(ServerPlayer p) {
		if (!ServerPlayNetworking.canSend(p, Net.Known.TYPE)) return;
		ServerPlayNetworking.send(p, new Net.Known(known(p).stream().mapToInt(Spell::ordinal).toArray()));
	}

	static void show(ServerPlayer p, Spell s) {
		if (ServerPlayNetworking.canSend(p, Net.Page.TYPE)) ServerPlayNetworking.send(p, new Net.Page(s.ordinal()));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
		learn(p, spell);
		show(p, spell);
		Engine.sound(p.level(), p.position(), SoundEvents.BOOK_PAGE_TURN, 1, 0.8F);
		return InteractionResult.SUCCESS_SERVER;
	}
}
