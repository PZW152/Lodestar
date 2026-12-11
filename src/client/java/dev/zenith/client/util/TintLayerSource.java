package dev.zenith.client.util;

import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;

public interface TintLayerSource {
	void zenith$setLayerSource(Level level, ColorResolver resolver);
}
