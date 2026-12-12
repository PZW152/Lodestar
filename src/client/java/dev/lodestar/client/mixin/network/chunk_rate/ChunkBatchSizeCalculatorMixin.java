package dev.lodestar.client.mixin.network.chunk_rate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ChunkBatchSizeCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The server sends chunks at the rate the client asks for: 7 ms of measured client time per tick, starting from a
 * pessimistic 2 ms per chunk and converging slowly (each batch may move the estimate by at most 3x, averaged over up
 * to 49 batches). The measured time includes waiting for the next frame, so the estimate stays high and a world opens
 * a few chunks per tick while the worker threads that build and mesh them sit idle. In singleplayer the server is in
 * the same process, so the client asks for the protocol maximum (64 per tick); the server still sends no more than it
 * has loaded and the 10-unacknowledged-batches limit still applies. Multiplayer keeps vanilla's estimate.
 */
@Mixin(ChunkBatchSizeCalculator.class)
public abstract class ChunkBatchSizeCalculatorMixin {
	@Inject(method = "getDesiredChunksPerTick", at = @At("RETURN"), cancellable = true)
	private void lodestar$local(CallbackInfoReturnable<Float> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.isLocalServer()) cir.setReturnValue(64.0F);
	}
}
