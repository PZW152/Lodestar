package dev.lodestar.client.mixin.render.dynamic_lights;

import dev.lodestar.client.util.DynamicLights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "setLevel", at = @At("HEAD"))
	private void lodestar$dropLights(ClientLevel level, CallbackInfo ci) {
		DynamicLights.clear();
	}
}
