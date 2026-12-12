package dev.lodestar.mixin.shapes.cube_coords;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.CubePointRange;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * CubeVoxelShape.getCoords allocated a new immutable CubePointRange on every call (each VoxelShape.move,
 * min/max query and shape merge). The ranges depend only on the shape's resolution, so they are cached.
 * Shape merging compares coordinate lists with equals(), never identity, so sharing instances is safe.
 */
@Mixin(CubeVoxelShape.class)
public abstract class CubeVoxelShapeMixin extends VoxelShape {
	@Unique private final DoubleList[] lodestar$coords = new DoubleList[3];

	protected CubeVoxelShapeMixin(DiscreteVoxelShape shape) {
		super(shape);
	}

	/**
	 * @author Lodestar
	 * @reason cache immutable coordinate ranges
	 */
	@Overwrite
	@Override
	public DoubleList getCoords(final Direction.Axis axis) {
		int i = axis.ordinal();
		DoubleList list = this.lodestar$coords[i];
		if (list == null) {
			list = new CubePointRange(this.shape.getSize(axis));
			this.lodestar$coords[i] = list;
		}
		return list;
	}
}
