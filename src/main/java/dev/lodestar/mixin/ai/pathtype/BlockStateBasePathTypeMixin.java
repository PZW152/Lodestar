package dev.lodestar.mixin.ai.pathtype;

import dev.lodestar.util.PathTypeHolder;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBasePathTypeMixin implements PathTypeHolder {
	@Unique private int lodestar$pathType;

	@Override
	public int lodestar$getPackedPathType() {
		return this.lodestar$pathType;
	}

	@Override
	public void lodestar$setPackedPathType(int packed) {
		this.lodestar$pathType = packed;
	}
}
