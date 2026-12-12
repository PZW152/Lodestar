package dev.lodestar.util;

import net.minecraft.world.entity.Entity;

/** Implemented by EntitySection via mixin. */
public interface CollidableCount {
	int lodestar$collidable();

	/** Classes that override Entity.canBeCollidedWith: the only ones vanilla's entity-collision query can return. */
	ClassValue<Boolean> COLLIDABLE = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> c) {
			try {
				return c.getMethod("canBeCollidedWith", Entity.class).getDeclaringClass() != Entity.class;
			} catch (NoSuchMethodException e) {
				return true;
			}
		}
	};

	static boolean collidableClass(Class<?> c) {
		return COLLIDABLE.get(c);
	}
}
