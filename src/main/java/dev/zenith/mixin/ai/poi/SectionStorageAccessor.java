package dev.zenith.mixin.ai.poi;

import java.util.Optional;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SectionStorage.class)
public interface SectionStorageAccessor<R> {
	@Invoker("getOrLoad")
	Optional<R> zenith$getOrLoad(long sectionPos);
}
