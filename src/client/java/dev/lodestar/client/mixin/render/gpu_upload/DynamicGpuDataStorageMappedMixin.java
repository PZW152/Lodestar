package dev.lodestar.client.mixin.render.gpu_upload;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.lodestar.client.util.ParallelGpuWrite;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/** Same as vanilla, with the record loops replaced by {@link ParallelGpuWrite} (identical bytes, all cores). */
@Mixin(DynamicGpuDataStorageMapped.class)
public abstract class DynamicGpuDataStorageMappedMixin<T extends DynamicGpuDataStorage.DynamicGpuData> {
	@Shadow @Final private static Logger LOGGER;
	@Shadow @Final private int blockSize;
	@Shadow private MappableRingBuffer ringBuffer;
	@Shadow private int nextBlock;
	@Shadow private int capacity;
	@Shadow private @Nullable T lastData;
	@Shadow @Final private String label;

	@Shadow
	protected abstract void resizeBuffers(int newCapacity);

	/**
	 * @author Lodestar
	 * @reason parallel record writes
	 */
	@Overwrite
	public GpuBufferSlice writeDataBatched(final List<T> dataList) {
		if (dataList.isEmpty()) {
			return new GpuBufferSlice(null, 0L, 0L);
		}

		if (this.nextBlock + dataList.size() > this.capacity) {
			int newCapacity = Mth.smallestEncompassingPowerOfTwo(Math.max(this.capacity + 1, dataList.size()));
			LOGGER.info("Resizing {}, capacity limit of {} reached during a single frame. New capacity will be {}.", this.label, this.capacity, newCapacity);
			this.resizeBuffers(newCapacity);
		}

		int firstOffset = this.nextBlock * this.blockSize;
		GpuBufferSlice result = this.ringBuffer.currentBuffer().slice(firstOffset, dataList.size() * this.blockSize);

		try (GpuBufferSlice.MappedView view = result.map(false, true)) {
			ByteBuffer byteBuffer = view.data();
			ParallelGpuWrite.write(byteBuffer, 0, this.blockSize, dataList);
		}

		this.nextBlock = this.nextBlock + dataList.size();
		this.lastData = dataList.getLast();
		return result;
	}

	/**
	 * @author Lodestar
	 * @reason parallel record writes
	 */
	@Overwrite
	public GpuBufferSlice[] writeDataBatchedMultiple(final List<List<T>> dataLists) {
		if (dataLists.isEmpty()) {
			return new GpuBufferSlice[0];
		}

		int totalCount = 0;

		for (List<T> data : dataLists) {
			totalCount += data.size();
		}

		if (this.nextBlock + totalCount > this.capacity) {
			int newCapacity = Mth.smallestEncompassingPowerOfTwo(Math.max(this.capacity + 1, totalCount));
			LOGGER.info("Resizing {}, capacity limit of {} reached during a single frame. New capacity will be {}.", this.label, this.capacity, newCapacity);
			this.resizeBuffers(newCapacity);
		}

		int offset = this.nextBlock * this.blockSize;
		GpuBufferSlice[] result = new GpuBufferSlice[dataLists.size()];

		try (GpuBufferSlice.MappedView view = this.ringBuffer.currentBuffer().slice(offset, totalCount * this.blockSize).map(false, true)) {
			ByteBuffer byteBuffer = view.data();

			for (int i = 0; i < dataLists.size(); i++) {
				List<T> dataList = dataLists.get(i);
				result[i] = this.ringBuffer.currentBuffer().slice(offset, dataList.size() * this.blockSize);
				offset += dataList.size() * this.blockSize;
			}

			ParallelGpuWrite.writeAll(byteBuffer, 0, this.blockSize, dataLists);
		}

		this.nextBlock += totalCount;
		this.lastData = dataLists.getLast().getLast();
		return result;
	}
}
