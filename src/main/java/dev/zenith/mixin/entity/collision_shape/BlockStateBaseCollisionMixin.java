package dev.zenith.mixin.entity.collision_shape;

import dev.zenith.util.ContextCollisionFlag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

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

	@Shadow
	protected abstract BlockState asState();

	/** Set when initCache() has finished (the shape cache exists) and the block ignores the collision context. */
	@Unique private boolean zenith$contextFree;

	@Inject(method = "initCache", at = @At("TAIL"))
	private void zenith$markCacheReady(CallbackInfo ci) {
		this.zenith$contextFree = !this.getBlock().hasDynamicShape() && !((ContextCollisionFlag) this.getBlock()).zenith$hasCustomContextCollision();
	}

	/**
	 * @author Zenith
	 * @reason cached shape for context-free blocks without allocating a callback object on every call
	 */
	@Overwrite
	public VoxelShape getCollisionShape(final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		// before the cache exists the context-free path would call back into this method
		if (this.zenith$contextFree) return this.getCollisionShape(level, pos);
		return ((ContextCollisionFlag) this.getBlock()).zenith$collisionShape(this.asState(), level, pos, context);
	}
}
