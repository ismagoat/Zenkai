package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.BrewItem;
import io.github.ismagoat.zenkai.Wild;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every cleric who became a master sells the opening brew and the map to a keeper, on top of its own trades. */
@Mixin(Villager.class)
public abstract class VillagerMixin {
	@Inject(method = "startTrading", at = @At("HEAD"))
	private void zenkai$brew(Player player, CallbackInfo ci) {
		Villager self = (Villager) (Object) this;
		if (self.getVillagerData().profession().is(VillagerProfession.CLERIC)) {
			boolean master = self.getVillagerData().level() >= VillagerData.MAX_VILLAGER_LEVEL;
			BrewItem.offer(self.getOffers(), master);
			Wild.offer(self, self.getOffers(), master);
		}
	}
}
