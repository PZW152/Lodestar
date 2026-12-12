package dev.zenith.mixin.world.ticking_chunks;

import dev.zenith.util.SimulationStamp;
import dev.zenith.util.Verify;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Every tick, vanilla finds the block-ticking chunks by walking the whole simulation-level hash map and looking each
 * entity-ticking position up in the chunk holder map: two hash tables' worth of cache misses for every loaded chunk,
 * 11% of a tick at simulation distance 32. Both maps only change when tickets move (the player crosses a chunk
 * border, a chunk finishes loading). The holders are remembered in exactly the order vanilla would visit them and the
 * list is rebuilt the same way whenever either map may have changed; each holder's ticking chunk is still read every
 * tick.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
	@Shadow private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;

	@Shadow
	public abstract net.minecraft.server.level.DistanceManager getDistanceManager();

	@Unique private ChunkHolder[] zenith$holders = new ChunkHolder[0];
	@Unique private int zenith$count = -1;
	@Unique private int zenith$stamp;
	@Unique private Long2ObjectLinkedOpenHashMap<ChunkHolder> zenith$builtFrom;

	@Unique
	private void zenith$rebuild(int stamp, Long2ObjectLinkedOpenHashMap<ChunkHolder> map) {
		List<ChunkHolder> holders = new ArrayList<>();
		this.getDistanceManager().forEachEntityTickingChunk(chunkPos -> {
			ChunkHolder holder = map.get(chunkPos);
			if (holder != null) holders.add(holder);
		});
		this.zenith$holders = holders.toArray(new ChunkHolder[0]);
		this.zenith$count = this.zenith$holders.length;
		this.zenith$stamp = stamp;
		this.zenith$builtFrom = map;
	}

	/**
	 * @author Zenith
	 * @reason remembered holder list, see class comment
	 */
	@Overwrite
	public void forEachBlockTickingChunk(final Consumer<LevelChunk> tickingChunkConsumer) {
		Long2ObjectLinkedOpenHashMap<ChunkHolder> map = this.visibleChunkMap;
		int stamp = ((SimulationStamp) this.getDistanceManager()).zenith$simulationStamp();
		if (this.zenith$count < 0 || stamp != this.zenith$stamp || map != this.zenith$builtFrom) {
			this.zenith$rebuild(stamp, map);
		}
		ChunkHolder[] holders = this.zenith$holders;
		if (Verify.ENABLED) {
			List<ChunkHolder> vanilla = new ArrayList<>();
			this.getDistanceManager().forEachEntityTickingChunk(chunkPos -> {
				ChunkHolder holder = map.get(chunkPos);
				if (holder != null) vanilla.add(holder);
			});
			boolean same = vanilla.size() == holders.length;
			for (int i = 0; same && i < holders.length; i++) same = vanilla.get(i) == holders[i];
			Verify.check("world.ticking_chunks", same, () -> "cached " + holders.length + " vanilla " + vanilla.size());
		}
		for (ChunkHolder holder : holders) {
			LevelChunk chunk = holder.getTickingChunk();
			if (chunk != null) {
				tickingChunkConsumer.accept(chunk);
			}
		}
	}
}
