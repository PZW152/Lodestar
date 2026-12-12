package dev.lodestar.mixin.core;

import dev.lodestar.LodestarConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SystemReport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a "Lodestar" line to every crash report and system report: the version and which features were disabled,
 * so a report shows at a glance whether a switch was involved and which one to try turning off.
 */
@Mixin(SystemReport.class)
public abstract class SystemReportMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$addDetail(CallbackInfo ci) {
		((SystemReport) (Object) this).setDetail("Lodestar", () -> {
			String version = FabricLoader.getInstance().getModContainer("lodestar")
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
			return version + ", disabled features: " + LodestarConfig.describeDisabled()
				+ " (switches: config/lodestar.properties or Options > Lodestar)";
		});
	}
}
