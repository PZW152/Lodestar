package dev.zenith.mixin.entity.collision_shape;

import dev.zenith.util.ContextCollisionFlag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Entity movement asks for the context-aware collision shape of every nearby block, which always calls into the
 * block's shape code. Vanilla's own context-free getCollisionShape(level, pos) already returns the per-state
 * cached shape; for blocks that keep the default (context-ignoring) implementation both are by definition the
 * same, so we route those through the cached path. Blocks with custom context logic (scaffolding, powder snow,
 * fluids, ...) are untouched.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseCollisionMixin {
	@Shadow
	public abstract Block getBlock();

	@Shadow
	public abstract VoxelShape getCollisionShape(BlockGetter level, BlockPos pos);

	/** Set once initCache() has finished and the shape cache exists (it is still null while being built). */
	@Unique private boolean zenith$shapeCacheReady;

	@Inject(method = "initCache", at = @At("TAIL"))
	private void zenith$markCacheReady(CallbackInfo ci) {
		this.zenith$shapeCacheReady = !this.getBlock().hasDynamicShape();
	}

	@Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
	private void zenith$cachedWhenContextFree(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
		// without a finished cache the context-free path would call back into this method
		if (this.zenith$shapeCacheReady && !((ContextCollisionFlag) this.getBlock()).zenith$hasCustomContextCollision()) {
			cir.setReturnValue(this.getCollisionShape(level, pos));
		}
	}
}
