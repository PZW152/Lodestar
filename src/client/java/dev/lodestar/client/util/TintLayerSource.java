package dev.lodestar.client.util;

import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;

public interface TintLayerSource {
	void lodestar$setLayerSource(Level level, ColorResolver resolver);
}
