package dev.lodestar.util;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Whether a block class overrides the context-aware collision shape method. Blocks that do not use the
 * default implementation, which ignores the context and is exactly what BlockState's shape cache stores.
 */
public final class CollisionShapeInfo {
	private CollisionShapeInfo() {
	}

	public static boolean overridesContextCollision(Class<?> blockClass) {
		for (Class<?> c = blockClass; c != null && c != BlockBehaviour.class; c = c.getSuperclass()) {
			try {
				Method m = c.getDeclaredMethod("getCollisionShape", BlockState.class, BlockGetter.class, BlockPos.class, CollisionContext.class);
				if (m != null) return true;
			} catch (NoSuchMethodException ignored) {
			}
		}
		return false;
	}
}
