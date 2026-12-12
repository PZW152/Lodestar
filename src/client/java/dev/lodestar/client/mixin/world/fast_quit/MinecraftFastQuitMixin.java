package dev.lodestar.client.mixin.world.fast_quit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.lodestar.client.util.PendingSaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * "Save and Quit to Title" returns to the menu at once; the integrated server finishes writing the world on its own
 * thread (it already does all of the saving there; vanilla only blocks the menu until it is done).
 * Anything that needs the world folder or the process to end waits for the save first: opening, creating, editing or
 * deleting any world goes through LevelStorageSource, and closing the game goes through Minecraft.close.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftFastQuitMixin {
	@WrapOperation(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/server/IntegratedServer;isShutdown()Z"))
	private boolean lodestar$dontWait(IntegratedServer server, Operation<Boolean> original) {
		if (!original.call(server)) PendingSaves.add(server);
		return true;
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void lodestar$finishSavesBeforeExit(CallbackInfo ci) {
		PendingSaves.awaitAll("game closing");
	}
}
