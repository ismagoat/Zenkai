package io.github.ismagoat.zenkai.mixin;

import io.github.ismagoat.zenkai.Magic;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A large mob may end its path just out of reach, and wait there as long as its target stands still: whoever guards
 * would never be struck again. It takes the last step.
 */
@Mixin(MeleeAttackGoal.class)
public abstract class MeleeAttackGoalMixin {
	@Shadow @Final protected PathfinderMob mob;
	@Shadow @Final private double speedModifier;

	@Inject(method = "tick", at = @At("TAIL"))
	private void zenkai$step(CallbackInfo ci) {
		LivingEntity t = mob.getTarget();
		if (!(t instanceof ServerPlayer p) || !Magic.awake(p) || !mob.getNavigation().isDone() || mob.distanceToSqr(t) > 16 || mob.isWithinMeleeAttackRange(t)) return;
		mob.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), speedModifier);
	}
}
