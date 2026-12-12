package dev.lodestar.client.mixin.render.fluid_faces;

import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Every fluid block compares itself with its six neighbours; vanilla does it through the neighbour's registry holder
 * (fluid state → fluid → holder → bound value), two extra dependent loads per face. A fluid state's holder is its
 * fluid's built-in holder, whose value is that fluid, so comparing the fluids directly gives the same answer.
 */
@Mixin(FluidRenderer.class)
public abstract class FluidRendererMixin {
	/**
	 * @author Lodestar
	 * @reason compare fluids directly, see class comment
	 */
	@Overwrite
	private static boolean isNeighborSameFluid(final FluidState fluidState, final FluidState neighborFluidState) {
		return neighborFluidState.getType() == fluidState.getType();
	}
}
