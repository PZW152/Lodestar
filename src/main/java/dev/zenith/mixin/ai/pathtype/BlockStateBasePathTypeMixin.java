package dev.zenith.mixin.ai.pathtype;

import dev.zenith.util.PathTypeHolder;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBasePathTypeMixin implements PathTypeHolder {
	@Unique private int zenith$pathType;

	@Override
	public int zenith$getPackedPathType() {
		return this.zenith$pathType;
	}

	@Override
	public void zenith$setPackedPathType(int packed) {
		this.zenith$pathType = packed;
	}
}
