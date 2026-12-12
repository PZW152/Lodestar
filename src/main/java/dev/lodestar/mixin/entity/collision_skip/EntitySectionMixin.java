package dev.lodestar.mixin.entity.collision_skip;

import dev.lodestar.util.CollidableCount;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts the entities in this section whose class can ever be collided with (boats, shulkers, happy ghasts...). */
@Mixin(EntitySection.class)
public abstract class EntitySectionMixin<T extends EntityAccess> implements CollidableCount {
	@Unique private int lodestar$collidable;

	@Inject(method = "add", at = @At("HEAD"))
	private void lodestar$add(T entity, CallbackInfo ci) {
		if (entity instanceof Entity e && CollidableCount.collidableClass(e.getClass())) this.lodestar$collidable++;
	}

	@Inject(method = "remove", at = @At("RETURN"))
	private void lodestar$remove(T entity, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && entity instanceof Entity e && CollidableCount.collidableClass(e.getClass())) this.lodestar$collidable--;
	}

	@Override
	public int lodestar$collidable() {
		return this.lodestar$collidable;
	}
}
