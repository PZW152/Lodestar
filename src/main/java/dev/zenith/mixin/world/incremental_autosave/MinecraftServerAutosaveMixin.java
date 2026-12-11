package dev.zenith.mixin.world.incremental_autosave;

import dev.zenith.util.Autosave;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerAutosaveMixin {
	@Inject(method = "autoSave", at = @At("HEAD"))
	private void zenith$autosaveStart(CallbackInfo ci) {
		Autosave.active = true;
	}

	@Inject(method = "autoSave", at = @At("RETURN"))
	private void zenith$autosaveEnd(CallbackInfo ci) {
		Autosave.active = false;
	}
}
