package dev.zenith.client.mixin.world.fast_quit;

import dev.zenith.client.util.PendingSaves;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelStorageSource.class)
public abstract class LevelStorageFastQuitMixin {
	@Inject(method = {"createAccess", "validateAndCreateAccess"}, at = @At("HEAD"))
	private void zenith$waitForBackgroundSave(String levelId, CallbackInfoReturnable<?> cir) {
		PendingSaves.awaitAll("opening world " + levelId);
	}
}
