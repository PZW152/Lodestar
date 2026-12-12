package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MC-121706: while strafing, skeletons only snap their rotation with lookAt and never give the LookControl a
 * target, so the LookControl resets their pitch every tick and they can't look up or down at the player.
 */
@Mixin(RangedBowAttackGoal.class)
public abstract class RangedBowLookMixin<T extends Monster & RangedAttackMob> {
	@Shadow @Final private T mob;

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;lookAt(Lnet/minecraft/world/entity/Entity;FF)V", shift = At.Shift.AFTER))
	private void lodestar$keepPitch(CallbackInfo ci) {
		LivingEntity target = this.mob.getTarget();
		if (target != null) this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
	}
}
