package io.github.ismagoat.zenkai.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ismagoat.zenkai.Brawler;
import io.github.ismagoat.zenkai.Digital;
import io.github.ismagoat.zenkai.Engine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Protection: applied after armour and potions, on what is really about to be lost. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
	private void zenkai$guard(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ServerPlayer p) cir.setReturnValue(Engine.guard(p, source, cir.getReturnValue()));
		else if (source.getEntity() != null && Brawler.is((LivingEntity) (Object) this)) cir.setReturnValue(Brawler.guard((LivingEntity) (Object) this, cir.getReturnValue()));
	}

	/** What a blow pushes through armour does not go through a totem. */
	@ModifyExpressionValue(method = "checkTotemDeathProtection", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;is(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean zenkai$totem(boolean useless, DamageSource source) {
		return useless && !Engine.totemHelps(source);
	}

	@Inject(method = "checkTotemDeathProtection", at = @At("RETURN"))
	private void zenkai$saved(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue() && (Object) this instanceof ServerPlayer p) Engine.saved(p);
	}

	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
	private void zenkai$nothing(ServerLevel level, DamageSource source, CallbackInfo ci) {
		if (Digital.deleted((LivingEntity) (Object) this)) ci.cancel();
	}
}
