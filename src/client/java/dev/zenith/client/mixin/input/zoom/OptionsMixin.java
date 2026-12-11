package dev.zenith.client.mixin.input.zoom;

import dev.zenith.client.util.Zoom;
import java.util.Arrays;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers the zoom key so it appears in Controls and is saved in options.txt like any vanilla key. */
@Mixin(Options.class)
public abstract class OptionsMixin {
	@Shadow @Final @Mutable public KeyMapping[] keyMappings;

	@Inject(method = "load", at = @At("HEAD"))
	private void zenith$addZoomKey(CallbackInfo ci) {
		if (!Arrays.asList(this.keyMappings).contains(Zoom.KEY)) {
			KeyMapping[] keys = Arrays.copyOf(this.keyMappings, this.keyMappings.length + 1);
			keys[keys.length - 1] = Zoom.KEY;
			this.keyMappings = keys;
		}
	}
}
