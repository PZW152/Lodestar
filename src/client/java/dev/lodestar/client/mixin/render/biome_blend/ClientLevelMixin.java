package dev.lodestar.client.mixin.render.biome_blend;

import dev.lodestar.client.util.TintLayerSource;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Shadow @Final private Object2ObjectArrayMap<ColorResolver, BlockTintCache> tintCaches;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$layerSources(CallbackInfo ci) {
		this.tintCaches.forEach((resolver, cache) -> ((TintLayerSource) cache).lodestar$setLayerSource((ClientLevel) (Object) this, resolver));
	}
}
