package dev.zenith.client.util;

import dev.zenith.Zenith;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.LongBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;
import org.lwjgl.vulkan.VkPipelineCacheCreateInfo;

/**
 * Persistent VkPipelineCache. Vanilla compiles every pipeline with VK_NULL_HANDLE as cache, so each launch starts
 * from scratch (apart from whatever the driver keeps on its own). The cache blob is only fed back if its header
 * matches this exact GPU (vendor, device, pipelineCacheUUID); written atomically on device shutdown.
 */
public final class VkPipelineCacheStore {
	private static VkDevice device;
	private static long cache;
	private static final java.util.concurrent.atomic.AtomicLong compileNanos = new java.util.concurrent.atomic.AtomicLong();
	private static final java.util.concurrent.atomic.AtomicInteger compiles = new java.util.concurrent.atomic.AtomicInteger();

	private VkPipelineCacheStore() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getGameDir().resolve(".cache").resolve("zenith").resolve("vk_pipeline_cache.bin");
	}

	public static synchronized long get(VkDevice dev) {
		if (device == dev && cache != 0L) return cache;
		device = dev;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			VkPhysicalDeviceProperties props = VkPhysicalDeviceProperties.malloc(stack);
			VK10.vkGetPhysicalDeviceProperties(dev.getPhysicalDevice(), props);
			ByteBuffer initial = null;
			Path f = file();
			if (Files.isRegularFile(f)) {
				byte[] data = Files.readAllBytes(f);
				if (headerMatches(data, props)) {
					initial = MemoryUtil.memAlloc(data.length).put(data).flip();
				} else {
					Zenith.LOGGER.info("Zenith: pipeline cache belongs to another GPU/driver, starting fresh");
				}
			}
			VkPipelineCacheCreateInfo info = VkPipelineCacheCreateInfo.calloc(stack).sType$Default();
			if (initial != null) info.pInitialData(initial);
			LongBuffer out = stack.mallocLong(1);
			int r = VK10.vkCreatePipelineCache(dev, info, null, out);
			if (initial != null) MemoryUtil.memFree(initial);
			cache = r == VK10.VK_SUCCESS ? out.get(0) : 0L;
			Zenith.LOGGER.info("Zenith: Vulkan pipeline cache {} ({} bytes loaded)", cache != 0L ? "ready" : "unavailable", initial != null ? initial.capacity() : 0);
		} catch (Exception e) {
			Zenith.LOGGER.warn("Zenith: pipeline cache disabled", e);
			cache = 0L;
		}
		return cache;
	}

	private static boolean headerMatches(byte[] d, VkPhysicalDeviceProperties props) {
		if (d.length < 32) return false;
		ByteBuffer b = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
		int headerSize = b.getInt(0), version = b.getInt(4), vendor = b.getInt(8), dev = b.getInt(12);
		if (headerSize < 32 || version != VK10.VK_PIPELINE_CACHE_HEADER_VERSION_ONE) return false;
		if (vendor != props.vendorID() || dev != props.deviceID()) return false;
		ByteBuffer uuid = props.pipelineCacheUUID();
		for (int i = 0; i < 16; i++) if (d[16 + i] != uuid.get(i)) return false;
		return true;
	}

	public static void recordCompile(long nanos) {
		compileNanos.addAndGet(nanos);
		compiles.incrementAndGet();
	}

	public static synchronized void save(VkDevice dev) {
		Zenith.LOGGER.info("Zenith: {} pipelines compiled, {} ms total", compiles.get(), compileNanos.get() / 1_000_000);
		if (cache == 0L || dev != device) return;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			PointerBuffer size = stack.mallocPointer(1);
			if (VK10.vkGetPipelineCacheData(dev, cache, size, null) == VK10.VK_SUCCESS && size.get(0) > 0) {
				ByteBuffer data = MemoryUtil.memAlloc((int) size.get(0));
				try {
					if (VK10.vkGetPipelineCacheData(dev, cache, size, data) == VK10.VK_SUCCESS) {
						byte[] bytes = new byte[(int) size.get(0)];
						data.get(0, bytes);
						Path f = file();
						Files.createDirectories(f.getParent());
						Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
						Files.write(tmp, bytes);
						Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
						Zenith.LOGGER.info("Zenith: saved Vulkan pipeline cache ({} bytes)", bytes.length);
					}
				} finally {
					MemoryUtil.memFree(data);
				}
			}
		} catch (Exception e) {
			Zenith.LOGGER.warn("Zenith: could not save pipeline cache", e);
		} finally {
			VK10.vkDestroyPipelineCache(dev, cache, null);
			cache = 0L;
		}
	}
}
