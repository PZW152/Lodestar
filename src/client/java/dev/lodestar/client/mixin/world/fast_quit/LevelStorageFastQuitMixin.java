package dev.lodestar.client.mixin.world.fast_quit;

import dev.lodestar.client.util.PendingSaves;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelStorageSource.class)
public abstract class LevelStorageFastQuitMixin {
	@Inject(method = {"createAccess", "validateAndCreateAccess"}, at = @At("HEAD"))
	private void lodestar$waitForBackgroundSave(String levelId, CallbackInfoReturnable<?> cir) {
		PendingSaves.awaitAll("opening world " + levelId);
	}
}
