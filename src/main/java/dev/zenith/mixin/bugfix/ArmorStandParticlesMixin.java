package dev.zenith.mixin.bugfix;

import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MC-132878: armor stands destroyed by explosions, fire or lava vanish without the wood particles a player break shows. */
@Mixin(ArmorStand.class)
public abstract class ArmorStandParticlesMixin {
	@Shadow
	private void showBreakingParticles() {
		throw new AssertionError();
	}

	@Inject(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ArmorStand;brokenByAnything(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private void zenith$explosionParticles(CallbackInfoReturnable<Boolean> cir) {
		this.showBreakingParticles();
	}

	@Inject(method = "causeDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/ArmorStand;brokenByAnything(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V"))
	private void zenith$burnParticles(CallbackInfo ci) {
		this.showBreakingParticles();
	}
}
