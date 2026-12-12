package dev.lodestar.mixin.bugfix;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * MC-206922: lightning keeps striking its area for several ticks, so the drops of a mob it just killed are hit
 * the next tick and burn instantly. Items that appeared after the bolt struck are no longer hit by it; items that
 * were already lying there are still destroyed as in vanilla.
 */
@Mixin(LightningBolt.class)
public abstract class LightningItemsMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;thunderHit(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LightningBolt;)V"))
	private void lodestar$spareFreshDrops(Entity entity, ServerLevel level, LightningBolt bolt, Operation<Void> original) {
		if (entity instanceof ItemEntity item && item.getAge() < bolt.tickCount) return;
		original.call(entity, level, bolt);
	}
}
