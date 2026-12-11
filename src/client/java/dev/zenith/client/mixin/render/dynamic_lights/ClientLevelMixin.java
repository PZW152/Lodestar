package dev.zenith.client.mixin.render.dynamic_lights;

import dev.zenith.client.util.DynamicLights;
import java.util.function.BooleanSupplier;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void zenith$collectLights(BooleanSupplier haveTime, CallbackInfo ci) {
		DynamicLights.tick((ClientLevel) (Object) this);
	}
}
