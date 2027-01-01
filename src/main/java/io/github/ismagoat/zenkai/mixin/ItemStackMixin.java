package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.Engine;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The matrix: blocks are placed without being used up. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "consume", at = @At("HEAD"), cancellable = true)
	private void zenkai$matrix(int amount, LivingEntity owner, CallbackInfo ci) {
		if (owner instanceof ServerPlayer p && ((ItemStack) (Object) this).getItem() instanceof BlockItem && Engine.matrix(p)) ci.cancel();
	}
}
