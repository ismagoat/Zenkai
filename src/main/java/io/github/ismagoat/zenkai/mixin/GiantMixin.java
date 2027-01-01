package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.Brawler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same as MobMixin, for those that have an attack of their own. */
@Mixin({IronGolem.class, Warden.class})
public abstract class GiantMixin {
	@Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
	private void zenkai$fists(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (Brawler.is((Mob) (Object) this)) cir.setReturnValue(false);
	}
}
