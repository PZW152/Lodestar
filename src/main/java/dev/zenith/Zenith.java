package dev.zenith;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Zenith implements ModInitializer {
	public static final String MOD_ID = "zenith";
	public static final Logger LOGGER = LoggerFactory.getLogger("Zenith");

	@Override
	public void onInitialize() {
		ZenithConfig.save();
		if (Boolean.getBoolean("zenith.audit")) {
			// force-load every mixin target now so a broken injection fails loudly at startup
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
			LOGGER.info("Zenith mixin audit finished");
		}
		LOGGER.info("Zenith loaded{}", ZenithConfig.allOff() ? " with ALL optimizations disabled (zenith.allOff)" : "");
	}
}
