package dev.lodestar.mixin.world.explosions;

import dev.lodestar.util.BlockChangeCounter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
	@Shadow @Final private Level level;

	@Inject(method = "setBlockState", at = @At("HEAD"))
	private void lodestar$changed(CallbackInfoReturnable<?> cir) {
		((BlockChangeCounter) this.level).lodestar$bumpBlockChanges();
	}
}
