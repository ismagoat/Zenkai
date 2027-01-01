package io.github.ismagoat.zenkai;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

/** The opening brew: a cleric gives it for the breath of a dragon, and drinking it opens the chakras. */
public final class BrewItem extends Item {
	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, ZenkaiMod.id("opening_brew"));
	public static final Item BREW = new BrewItem(new Properties().setId(KEY).stacksTo(1).rarity(Rarity.EPIC)
		.component(DataComponents.CONSUMABLE, Consumables.defaultDrink().build()).usingConvertsTo(Items.GLASS_BOTTLE));

	private BrewItem(Properties properties) {
		super(properties);
	}

	static void register() {
		Registry.register(BuiltInRegistries.ITEM, KEY, BREW);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> out.accept(BREW));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer p && Magic.awake(p)) {
			p.sendOverlayMessage(Component.translatable("zenkai.already_open"));
			return InteractionResult.FAIL;
		}
		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
		if (drinker instanceof ServerPlayer p) Magic.awaken(p);
		return super.finishUsingItem(stack, level, drinker);
	}

	/** Added after the trades of the cleric when somebody comes to trade; taken back from those who are not masters yet. */
	public static void offer(MerchantOffers offers, boolean master) {
		if (!master) { offers.removeIf(o -> o.getResult().is(BREW)); return; }
		for (MerchantOffer o : offers) if (o.getResult().is(BREW)) return;
		offers.add(new MerchantOffer(new ItemCost(Items.DRAGON_BREATH), new ItemStack(BREW), Integer.MAX_VALUE, 0, 0));
	}
}
