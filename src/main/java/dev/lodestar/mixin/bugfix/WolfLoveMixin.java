package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MC-93018: feeding meat to a wild wolf shows love hearts, but wild wolves can never breed (canMate needs tame). */
@Mixin(Animal.class)
public abstract class WolfLoveMixin {
	@Inject(method = "canFallInLove", at = @At("HEAD"), cancellable = true)
	private void lodestar$wildWolvesDoNotFallInLove(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof Wolf wolf && !wolf.isTame()) {
			cir.setReturnValue(false);
		}
	}
}
