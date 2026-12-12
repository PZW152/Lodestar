package dev.lodestar.client.util;

import dev.lodestar.util.LodestarPool;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.DynamicGpuDataStorage;

/**
 * Writes per-frame GPU data records (tens of thousands of terrain draw commands and section infos every frame) into
 * their buffer on all cores. Every record goes to its own fixed slot, base + index * blockSize, exactly where the
 * sequential loop puts it, so the bytes are identical. Only the two terrain record types are written in parallel:
 * their write() only puts their own final fields into the buffer.
 */
public final class ParallelGpuWrite {
	private static final int MIN_PARALLEL = 4096;
	private static final int GRAIN = 1024;

	private ParallelGpuWrite() {
	}

	private static boolean pure(Object sample) {
		Class<?> c = sample.getClass();
		return c == DynamicGpuData.IndexedDraw.class || c == DynamicGpuData.ChunkSectionInfo.class;
	}

	/** Writes lists[0..] back to back starting at slot 0 = byte offset base, leaving the buffer as the sequential loop would. */
	public static void writeAll(ByteBuffer buffer, int base, int blockSize, List<? extends List<? extends DynamicGpuDataStorage.DynamicGpuData>> lists) {
		int listCount = lists.size();
		int total = 0;
		for (int i = 0; i < listCount; i++) total += lists.get(i).size();
		if (total >= MIN_PARALLEL && pure(lists.getFirst().isEmpty() ? firstNonEmpty(lists) : lists.getFirst().getFirst())) {
			int[] starts = new int[listCount + 1];
			for (int i = 0; i < listCount; i++) starts[i + 1] = starts[i] + lists.get(i).size();
			int last = total - 1; // written last, on this thread, so the buffer position ends where vanilla leaves it
			int blocks = (last + GRAIN - 1) / GRAIN;
			LodestarPool.forEach(blocks, 1, LodestarPool.THREADS, b -> {
				ByteBuffer local = buffer.duplicate().order(buffer.order());
				int from = b * GRAIN, to = Math.min(last, from + GRAIN);
				int li = java.util.Arrays.binarySearch(starts, from);
				if (li < 0) li = -li - 2;
				while (starts[li + 1] <= from) li++;
				List<? extends DynamicGpuDataStorage.DynamicGpuData> list = lists.get(li);
				for (int g = from; g < to; g++) {
					while (g >= starts[li + 1]) list = lists.get(++li);
					local.position(base + g * blockSize);
					list.get(g - starts[li]).write(local);
				}
			});
			List<? extends DynamicGpuDataStorage.DynamicGpuData> lastList = lists.getLast();
			for (int i = listCount - 1; lastList.isEmpty(); ) lastList = lists.get(--i);
			buffer.position(base + last * blockSize);
			lastList.getLast().write(buffer);
			return;
		}
		int index = 0;
		for (int i = 0; i < listCount; i++) {
			for (DynamicGpuDataStorage.DynamicGpuData data : lists.get(i)) {
				buffer.position(base + index++ * blockSize);
				data.write(buffer);
			}
		}
	}

	public static void write(ByteBuffer buffer, int base, int blockSize, List<? extends DynamicGpuDataStorage.DynamicGpuData> list) {
		writeAll(buffer, base, blockSize, List.of(list));
	}

	private static Object firstNonEmpty(List<? extends List<?>> lists) {
		for (List<?> l : lists) {
			if (!l.isEmpty()) return l.getFirst();
		}
		return "";
	}
}
