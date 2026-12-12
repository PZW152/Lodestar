package dev.lodestar;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Lodestar implements ModInitializer {
	public static final String MOD_ID = "lodestar";
	public static final Logger LOGGER = LoggerFactory.getLogger("Lodestar");

	@Override
	public void onInitialize() {
		LodestarConfig.save();
		if (Boolean.getBoolean("lodestar.audit")) {
			// force-load every mixin target now so a broken injection fails loudly at startup
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
			LOGGER.info("Lodestar mixin audit finished");
		}
		LOGGER.info("Lodestar loaded{}", LodestarConfig.allOff() ? " with ALL optimizations disabled (lodestar.allOff)" : "");
	}
}
