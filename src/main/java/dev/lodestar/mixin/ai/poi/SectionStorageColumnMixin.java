package dev.lodestar.mixin.ai.poi;

import dev.lodestar.util.SectionColumnIndex;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Optional;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Tracks which chunk columns contain at least one present section. Sections are only ever added
 * (getOrCreate, unpackChunk) and never removed from the storage map, so a grow-only set is exact.
 */
@Mixin(SectionStorage.class)
public abstract class SectionStorageColumnMixin<R> implements SectionColumnIndex {
	@Shadow @Final private Long2ObjectMap<Optional<R>> storage;
	@Unique private final LongOpenHashSet lodestar$nonEmptyColumns = new LongOpenHashSet();

	@Redirect(
		method = {"getOrCreate", "unpackChunk(Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/storage/SectionStorage$PackedChunk;)V"},
		at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;put(JLjava/lang/Object;)Ljava/lang/Object;")
	)
	private Object lodestar$trackPut(Long2ObjectMap<Object> map, long key, Object value) {
		if (value instanceof Optional<?> opt && opt.isPresent()) {
			this.lodestar$nonEmptyColumns.add(ChunkPos.pack(SectionPos.x(key), SectionPos.z(key)));
		}
		return map.put(key, value);
	}

	@Override
	public boolean lodestar$isColumnKnownEmpty(int chunkX, int chunkZ, int anySectionY) {
		return !this.lodestar$nonEmptyColumns.contains(ChunkPos.pack(chunkX, chunkZ))
			&& this.storage.containsKey(SectionPos.asLong(chunkX, anySectionY, chunkZ));
	}
}
