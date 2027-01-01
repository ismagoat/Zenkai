package io.github.ismagoat.zenkai;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * The book of knowledge, made of the eight specific scrolls around a book. As long as it is in the hotbar every art is
 * known, each with its own mastery to raise; what was learned that way is remembered, and sleeps when the book is away.
 */
public final class BookItem {
	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, ZenkaiMod.id("knowledge_book"));
	public static final Item BOOK = new Item(new Item.Properties().setId(KEY).stacksTo(1).rarity(Rarity.EPIC).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

	private BookItem() {}

	static void register() {
		Registry.register(BuiltInRegistries.ITEM, KEY, BOOK);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> out.accept(BOOK));
	}

	static boolean held(ServerPlayer p) {
		if (p instanceof Ghost) return false;
		for (int i = 0; i < Inventory.getSelectionSize(); i++) if (p.getInventory().getItem(i).is(BOOK)) return true;
		return false;
	}
}
