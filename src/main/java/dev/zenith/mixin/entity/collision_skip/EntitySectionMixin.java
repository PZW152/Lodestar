package dev.zenith.mixin.entity.collision_skip;

import dev.zenith.util.CollidableCount;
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
	@Unique private int zenith$collidable;

	@Inject(method = "add", at = @At("HEAD"))
	private void zenith$add(T entity, CallbackInfo ci) {
		if (entity instanceof Entity e && CollidableCount.collidableClass(e.getClass())) this.zenith$collidable++;
	}

	@Inject(method = "remove", at = @At("RETURN"))
	private void zenith$remove(T entity, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && entity instanceof Entity e && CollidableCount.collidableClass(e.getClass())) this.zenith$collidable--;
	}

	@Override
	public int zenith$collidable() {
		return this.zenith$collidable;
	}
}
