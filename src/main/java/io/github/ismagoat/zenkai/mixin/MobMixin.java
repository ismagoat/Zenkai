package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.Brawler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob that learnt to fight strikes in its own way: real gestures, that can be seen coming. */
@Mixin(Mob.class)
public abstract class MobMixin {
	@Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
	private void zenkai$fists(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (Brawler.is((Mob) (Object) this)) cir.setReturnValue(false);
	}
}
