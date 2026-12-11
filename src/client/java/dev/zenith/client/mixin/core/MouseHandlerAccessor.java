package dev.zenith.client.mixin.core;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	double zenith$xpos();

	@Accessor("accumulatedDX")
	double zenith$accumulatedDX();

	@Accessor("accumulatedDX")
	void zenith$setAccumulatedDX(double v);

	@Accessor("ignoreFirstMove")
	void zenith$setIgnoreFirstMove(boolean v);
}
