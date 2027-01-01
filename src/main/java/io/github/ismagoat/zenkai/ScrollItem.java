package io.github.ismagoat.zenkai;

import com.mojang.serialization.JsonOps;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

/** Reading it teaches an art. Found in the chest of an arena, once its keeper is beaten; the single techniques in the chests of the world. */
public final class ScrollItem extends Item {
	public static final Map<Art, Item> ALL = new EnumMap<>(Art.class);
	/** Which chests of the world may hold an enchanted golden apple. */
	private static final Map<LootTable, Boolean> APPLES = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
	private final Art art;

	private static boolean drawing;

	private static boolean apple(LootTable table, LootContext context) {
		return LootTable.DIRECT_CODEC.encodeStart(context.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), table)
			.result().map(j -> j.toString().contains("minecraft:enchanted_golden_apple")).orElse(false);
	}

	private ScrollItem(Art art, Properties properties) {
		super(properties);
		this.art = art;
	}

	static void register() {
		for (Art a : Art.ALL) {
			if (!a.scroll()) continue;
			var id = ZenkaiMod.id("scroll_" + a.id);
			var key = ResourceKey.create(Registries.ITEM, id);
			ALL.put(a, Registry.register(BuiltInRegistries.ITEM, key, new ScrollItem(a, new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.RARE)
				.component(DataComponents.LORE, new ItemLore(List.of(
					Component.translatable("zenkai.art." + a.id + ".motto").withStyle(s -> s.withItalic(true).withColor(a.color & 0xFFFFFF)),
					Component.translatable("zenkai.scroll.use").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))))))));
		}
		// found in worlds from before the elements
		old("esprit", Art.SANG);
		old("ki", Art.ENERGIE);
		old("chakra", Art.FEU, Art.FOUDRE, Art.VENT);
		old("avatar", Art.FEU, Art.FOUDRE, Art.EAU, Art.VENT, Art.TERRE);
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			// drawing it again comes back here
			if (drawing) return;
			String key = table.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
			if (!key.startsWith("chests/") || !APPLES.computeIfAbsent(table.value(), t -> apple(t, context))) return;
			// exactly as rare as the enchanted golden apple of this chest: it is drawn again, for each of them
			drawing = true;
			try {
				for (Art a : Art.ALL) if (a.chest()) {
					boolean[] found = {false};
					table.value().getRandomItemsRaw(context, s -> found[0] |= s.is(Items.ENCHANTED_GOLDEN_APPLE));
					if (found[0]) drops.add(new ItemStack(ALL.get(a)));
				}
			} finally {
				drawing = false;
			}
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> ALL.values().forEach(out::accept));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
		if (!Magic.awake(p)) {
			p.sendOverlayMessage(Component.translatable("zenkai.closed"));
			return InteractionResult.FAIL;
		}
		if (Progress.owned(p, art)) {
			p.sendOverlayMessage(Component.translatable("zenkai.scroll.known"));
			return InteractionResult.FAIL;
		}
		var ways = Choice.ways(p, art);
		if (!ways.isEmpty()) {
			Choice.ask(p, art, ways);
			return InteractionResult.SUCCESS_SERVER;
		}
		p.getItemInHand(hand).consume(1, p);
		Progress.learn(p, art);
		return InteractionResult.SUCCESS_SERVER;
	}

	private static void old(String id, Art... heirs) {
		var key = ResourceKey.create(Registries.ITEM, ZenkaiMod.id("scroll_" + id));
		Registry.register(BuiltInRegistries.ITEM, key, new Old(new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.RARE), heirs));
	}

	/** A scroll of an art that no longer exists: it turns into that of one of its heirs, by chance among those not known yet. */
	private static final class Old extends Item {
		private final Art[] heirs;

		private Old(Properties properties, Art[] heirs) {
			super(properties);
			this.heirs = heirs;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
			List<Art> can = new java.util.ArrayList<>(List.of(heirs));
			if (!can.stream().allMatch(a -> Progress.owned(p, a))) can.removeIf(a -> Progress.owned(p, a));
			Art a = can.get(p.getRandom().nextInt(can.size()));
			p.setItemInHand(hand, new ItemStack(ALL.get(a)));
			Engine.fx(p.level(), FxKind.SHOCKWAVE, Engine.newFx(), null, p.position().add(0, 1, 0), net.minecraft.world.phys.Vec3.ZERO, 3, a.color, 0, 12);
			Engine.sound(p.level(), p.position(), net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE, 1, 1.2F);
			return InteractionResult.SUCCESS_SERVER;
		}
	}
}
