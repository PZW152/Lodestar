package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC-179072: a creeper keeps swelling and explodes on a player who switched to Creative or Spectator. */
@Mixin(SwellGoal.class)
public abstract class SwellGoalMixin {
	@Shadow private LivingEntity target;

	@Inject(method = "tick", at = @At("HEAD"))
	private void lodestar$dropUnattackableTarget(CallbackInfo ci) {
		if (this.target != null && !this.target.canBeSeenAsEnemy()) {
			this.target = null; // vanilla tick then defuses (swellDir -1)
		}
	}
}
