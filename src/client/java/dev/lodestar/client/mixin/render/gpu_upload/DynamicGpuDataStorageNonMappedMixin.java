package dev.lodestar.client.mixin.render.gpu_upload;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.lodestar.client.util.ParallelGpuWrite;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageNonMapped;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/** Same as vanilla, with the record loops replaced by {@link ParallelGpuWrite} (identical bytes, all cores). */
@Mixin(DynamicGpuDataStorageNonMapped.class)
public abstract class DynamicGpuDataStorageNonMappedMixin<T extends DynamicGpuDataStorage.DynamicGpuData> {
	@Shadow @Final private static Logger LOGGER;
	@Shadow @Final private int blockSize;
	@Shadow private GpuBuffer gpuBuffer;
	@Shadow private ByteBuffer cpuBuffer;
	@Shadow private int nextBlock;
	@Shadow private int capacity;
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
		ParallelGpuWrite.write(this.cpuBuffer, firstOffset, this.blockSize, dataList);
		ByteBuffer cpuSlice = this.cpuBuffer.slice(firstOffset, dataList.size() * this.blockSize);
		GpuBufferSlice result = this.gpuBuffer.slice(firstOffset, dataList.size() * this.blockSize);
		RenderSystem.getDevice().createCommandEncoder().writeToBuffer(result, cpuSlice);
		this.nextBlock = this.nextBlock + dataList.size();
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

		int firstOffset = this.nextBlock * this.blockSize;
		int offset = firstOffset;
		GpuBufferSlice[] result = new GpuBufferSlice[dataLists.size()];

		for (int i = 0; i < dataLists.size(); i++) {
			List<T> dataList = dataLists.get(i);
			result[i] = this.gpuBuffer.slice(offset, dataList.size() * this.blockSize);
			offset += dataList.size() * this.blockSize;
		}

		ParallelGpuWrite.writeAll(this.cpuBuffer, firstOffset, this.blockSize, dataLists);
		ByteBuffer cpuSlice = this.cpuBuffer.slice(firstOffset, totalCount * this.blockSize);
		GpuBufferSlice writeSlice = this.gpuBuffer.slice(firstOffset, totalCount * this.blockSize);
		RenderSystem.getDevice().createCommandEncoder().writeToBuffer(writeSlice, cpuSlice);
		this.nextBlock += totalCount;
		return result;
	}
}
