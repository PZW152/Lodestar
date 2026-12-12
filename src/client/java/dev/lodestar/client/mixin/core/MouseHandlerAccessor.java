package dev.lodestar.client.mixin.core;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	double lodestar$xpos();

	@Accessor("accumulatedDX")
	double lodestar$accumulatedDX();

	@Accessor("accumulatedDX")
	void lodestar$setAccumulatedDX(double v);

	@Accessor("ignoreFirstMove")
	void lodestar$setIgnoreFirstMove(boolean v);
}
