package dev.lodestar.mixin.bugfix;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * MC-30391: chickens, blazes, the wither (anything immune to fall damage) burst up to 375 block particles when
 * they land from a height, although they take no damage. Chicken farms spam these to every nearby client.
 */
@Mixin(LivingEntity.class)
public abstract class FallParticlesMixin {
	@WrapOperation(method = "checkFallDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
	private int lodestar$noParticlesWithoutFallDamage(ServerLevel level, ParticleOptions p, double x, double y, double z, int count, double dx, double dy, double dz, double speed, Operation<Integer> original) {
		if (((LivingEntity) (Object) this).is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) return 0;
		return original.call(level, p, x, y, z, count, dx, dy, dz, speed);
	}
}
