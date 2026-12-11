package dev.zenith.client.mixin.render.section_draws;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import dev.zenith.client.util.SectionDrawCache;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The per-frame terrain draw list. Vanilla allocates, for every visible section and every layer, a buffer-slice
 * record, a section-info record and a draw record (85% of everything the render thread allocates, ~400 KB per frame
 * at view distance 24), and looks up GPU buffer slices even for layers the section has no geometry in.
 * Same algorithm, same output; the changes:
 * - layers without geometry are skipped before the buffer lookup (the lookup's result was discarded anyway),
 * - the three records are reused from the previous frame when all their fields are equal (records compare by value,
 *   so the list contents are identical),
 * - no ChunkSectionLayer.values() clone per section, no hash map rehashing, the info list is presized,
 * - the per-section part (mesh, GPU allocation lookups, offsets, records) runs on all cores; only the order-dependent
 *   part (list indices, draw groups) stays on the render thread and reads flat arrays.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Unique private static final ChunkSectionLayer[] ZENITH$LAYERS = ChunkSectionLayer.values();
	@Unique private final Int2ObjectOpenHashMap<LevelRenderer.ChunkDrawGroup> zenith$groupCache = new Int2ObjectOpenHashMap<>();
	/** Per layer, up to MEMO recent (key, group) pairs of drawGroupCache: the sections of one layer alternate between a
	 * handful of GPU buffer heaps, so a single remembered key missed on most sections. */
	@Unique private static final int MEMO = 8;
	@Unique private final int[] zenith$memoKey = new int[ZENITH$LAYERS.length * MEMO];
	@Unique private final LevelRenderer.ChunkDrawGroup[] zenith$memoGroup = new LevelRenderer.ChunkDrawGroup[ZENITH$LAYERS.length * MEMO];
	@Unique private final int[] zenith$memoNext = new int[ZENITH$LAYERS.length];

	// per (section, layer) results of the parallel phase, reused between frames
	@Unique private GpuBuffer[] zenith$vbuf = new GpuBuffer[0], zenith$ibuf = new GpuBuffer[0];
	@Unique private IndexType[] zenith$itype = new IndexType[0];
	@Unique private int[] zenith$hash = new int[0], zenith$first = new int[0], zenith$count = new int[0];
	@Unique private DynamicGpuData.ChunkSectionInfo[] zenith$infos = new DynamicGpuData.ChunkSectionInfo[0];
	@Unique private DynamicGpuData.IndexedDraw[] zenith$cand = new DynamicGpuData.IndexedDraw[0];
	@Unique private SectionDrawCache[] zenith$caches = new SectionDrawCache[0];

	@Unique
	private void zenith$ensure(int slots) {
		int sections = slots / ZENITH$LAYERS.length + 1;
		if (this.zenith$caches.length < sections) this.zenith$caches = new SectionDrawCache[sections * 3 / 2];
		if (this.zenith$vbuf.length >= slots) return;
		int cap = slots * 3 / 2;
		this.zenith$vbuf = new GpuBuffer[cap];
		this.zenith$ibuf = new GpuBuffer[cap];
		this.zenith$itype = new IndexType[cap];
		this.zenith$hash = new int[cap];
		this.zenith$first = new int[cap];
		this.zenith$count = new int[cap];
		this.zenith$infos = new DynamicGpuData.ChunkSectionInfo[cap];
		this.zenith$cand = new DynamicGpuData.IndexedDraw[cap];
	}

	@Shadow @Final private ObjectArrayList<SectionRenderDispatcher.RenderSection> visibleSections;
	@Shadow @Final private OptionsRenderState optionsRenderState;
	@Shadow private @Nullable SectionRenderDispatcher sectionRenderDispatcher;

	/**
	 * In prepareChunkRendersIndirect (the Vulkan path) the section-info list and every draw list are copied into GPU
	 * buffers before the method returns and nothing keeps them, so the same lists are reused every frame.
	 * Other callers of extractSectionDrawGroups keep allocating fresh lists.
	 */
	@Unique private final ArrayList<DynamicGpuData.ChunkSectionInfo> zenith$infoList = new ArrayList<>();
	@Unique private final ArrayList<ArrayList<DynamicGpuData.IndexedDraw>> zenith$drawListPool = new ArrayList<>();
	@Unique private int zenith$drawListsUsed;
	@Unique private boolean zenith$pooling;

	@Inject(method = "prepareChunkRendersIndirect", at = @At("HEAD"))
	private void zenith$poolOn(CallbackInfoReturnable<?> cir) {
		this.zenith$pooling = true;
		this.zenith$drawListsUsed = 0;
	}

	@Inject(method = "prepareChunkRendersIndirect", at = @At("RETURN"))
	private void zenith$poolOff(CallbackInfoReturnable<?> cir) {
		this.zenith$pooling = false;
	}

	@Redirect(method = "prepareChunkRendersIndirect", at = @At(value = "NEW", target = "()Ljava/util/ArrayList;", ordinal = 0))
	private ArrayList<?> zenith$reusedSectionInfos() {
		ArrayList<DynamicGpuData.ChunkSectionInfo> list = this.zenith$infoList;
		list.clear();
		return list;
	}

	@Unique
	private List<DynamicGpuData.IndexedDraw> zenith$drawList(int expected) {
		if (!this.zenith$pooling) return new ArrayList<>(Math.max(16, expected));
		ArrayList<ArrayList<DynamicGpuData.IndexedDraw>> pool = this.zenith$drawListPool;
		if (this.zenith$drawListsUsed == pool.size()) pool.add(new ArrayList<>(Math.max(16, expected)));
		ArrayList<DynamicGpuData.IndexedDraw> list = pool.get(this.zenith$drawListsUsed++);
		list.clear();
		return list;
	}

	/**
	 * @author Zenith
	 * @reason allocation-free rewrite of the per-frame terrain draw list, see class comment
	 */
	@Overwrite
	private int extractSectionDrawGroups(
		final boolean respectTranslucentOrder,
		final List<DynamicGpuData.ChunkSectionInfo> sectionInfos,
		final Map<ChunkSectionLayer, List<LevelRenderer.ChunkDrawGroup>> drawGroups
	) {
		int largestIndexCount = 0;
		Int2ObjectOpenHashMap<LevelRenderer.ChunkDrawGroup> drawGroupCache = this.zenith$groupCache;
		drawGroupCache.clear();
		SectionRenderDispatcher dispatcher = this.sectionRenderDispatcher;
		if (dispatcher != null) {
			dispatcher.lock();
			long fadeDuration = Util.toMillis(this.optionsRenderState.chunkSectionFadeInTime);
			long now = Util.getMillis();
			int lastTransparentGroupHash = 0;
			int formatSizeBytes = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();
			// one memo slot per layer mirroring drawGroupCache for one key: nearly every section of a layer lands in
			// the same group, so the hash map is only consulted when the key changes. Every put also updates the memo.
			int[] memoKey = this.zenith$memoKey;
			LevelRenderer.ChunkDrawGroup[] memoGroup = this.zenith$memoGroup;
			java.util.Arrays.fill(memoGroup, null);

			try {
				ObjectArrayList<SectionRenderDispatcher.RenderSection> sections = this.visibleSections;
				int n = sections.size();
				int layers = ZENITH$LAYERS.length;
				this.zenith$ensure(n * layers);
				GpuBuffer[] vbuf = this.zenith$vbuf, ibuf = this.zenith$ibuf;
				IndexType[] itype = this.zenith$itype;
				int[] hash = this.zenith$hash, firstIdx = this.zenith$first, count = this.zenith$count;
				DynamicGpuData.ChunkSectionInfo[] infos = this.zenith$infos;
				DynamicGpuData.IndexedDraw[] cand = this.zenith$cand;
				SectionDrawCache[] caches = this.zenith$caches;
				// Phase 1, on all cores: everything that only depends on the section itself (mesh, GPU buffer allocations,
				// offsets, the section-info record). This pointer chasing dominated the render thread. Every writer of the
				// buffer allocation maps takes the copy lock, which this thread holds, so the maps are read-only meanwhile.
				java.util.function.IntConsumer prepare = s -> {
					SectionRenderDispatcher.RenderSection section = sections.get(s);
					SectionMesh sectionMesh = section.getSectionMesh();
					BlockPos renderOffset = section.getRenderOrigin();
					SectionDrawCache cache = sectionMesh instanceof SectionDrawCache c ? c : null;
					caches[s] = cache;
					float visibility = Float.NaN;
					for (int li = 0; li < layers; li++) {
						int k = s * layers + li;
						vbuf[k] = null;
						ChunkSectionLayer layer = ZENITH$LAYERS[li];
						SectionMesh.SectionDraw draw = sectionMesh.getSectionDraw(layer);
						if (draw == null) continue;
						SectionRenderDispatcher.RenderSectionBufferSlice slice = dispatcher.getRenderSectionSlice(sectionMesh, layer);
						if (slice == null || (draw.hasCustomIndexBuffer() && slice.indexBuffer() == null)) continue;
						int combinedHash = 173;
						GpuBuffer vertexBuffer = slice.vertexBuffer();
						combinedHash = 31 * combinedHash + vertexBuffer.hashCode();
						int firstIndex = 0;
						if (!draw.hasCustomIndexBuffer()) {
							ibuf[k] = null;
							itype[k] = null;
						} else {
							GpuBuffer indexBuffer = slice.indexBuffer();
							IndexType indexType = draw.indexType();
							combinedHash = 31 * combinedHash + indexBuffer.hashCode();
							combinedHash = 31 * combinedHash + indexType.hashCode();
							firstIndex = (int) (slice.indexBufferOffset() / indexType.bytes);
							ibuf[k] = indexBuffer;
							itype[k] = indexType;
						}
						long faceCount = Long.divideUnsigned(draw.indexCount(), 6L);
						long bakedFaceStartOffset = slice.vertexBufferOffset() + faceCount * layer.vertexBufferFaceSize();
						int vertexStartIndex = (int) Long.divideUnsigned(slice.vertexBufferOffset(), formatSizeBytes);
						int bakedFaceStartIndex = (int) Long.divideUnsigned(bakedFaceStartOffset, formatSizeBytes);
						if (Float.isNaN(visibility)) visibility = section.getVisibility(now, fadeDuration);
						DynamicGpuData.ChunkSectionInfo info = cache != null ? cache.zenith$infos()[li] : null;
						if (info == null || info.x() != renderOffset.getX() || info.y() != renderOffset.getY() || info.z() != renderOffset.getZ()
							|| Float.floatToIntBits(info.visibility()) != Float.floatToIntBits(visibility)
							|| info.bufferStartOffset() != vertexStartIndex || info.bakedBufferOffset() != bakedFaceStartIndex) {
							info = new DynamicGpuData.ChunkSectionInfo(renderOffset.getX(), renderOffset.getY(), renderOffset.getZ(), visibility, vertexStartIndex, bakedFaceStartIndex);
							if (cache != null) cache.zenith$infos()[li] = info;
						}
						infos[k] = info;
						cand[k] = cache != null ? cache.zenith$draws()[li] : null;
						hash[k] = combinedHash;
						firstIdx[k] = firstIndex;
						count[k] = draw.indexCount();
						vbuf[k] = vertexBuffer;
					}
				};
				if (n >= 512) {
					dev.zenith.util.ZenithPool.forEach(n, 64, dev.zenith.util.ZenithPool.THREADS, prepare);
				} else {
					for (int s = 0; s < n; s++) prepare.accept(s);
				}

				// Phase 2, in order: what depends on the position in the lists (section-info index, draw groups).
				for (int s = 0; s < n; s++) {
					for (int li = 0; li < layers; li++) {
						int k = s * layers + li;
						GpuBuffer vertexBuffer = vbuf[k];
						if (vertexBuffer == null) continue;
						ChunkSectionLayer layer = ZENITH$LAYERS[li];
						GpuBuffer indexBuffer = ibuf[k];
						int combinedHash = hash[k];
						int indexCount = count[k];
						if (indexBuffer == null && indexCount > largestIndexCount) largestIndexCount = indexCount;
						int sectionInfoDataIndex = sectionInfos.size();
						sectionInfos.add(infos[k]);
						LevelRenderer.ChunkDrawGroup drawGroup = null;
						if (layer.translucent() && respectTranslucentOrder) {
							if (combinedHash == lastTransparentGroupHash) {
								drawGroup = drawGroups.get(layer).getLast();
							}

							lastTransparentGroupHash = combinedHash;
						} else {
							int mb = li * MEMO;
							for (int m = mb; m < mb + MEMO; m++) {
								if (memoKey[m] == combinedHash && memoGroup[m] != null) {
									drawGroup = memoGroup[m];
									break;
								}
							}
							if (drawGroup == null) {
								drawGroup = drawGroupCache.get(combinedHash);
								if (drawGroup != null) {
									int slot = mb + this.zenith$memoNext[li];
									this.zenith$memoNext[li] = (this.zenith$memoNext[li] + 1) % MEMO;
									memoKey[slot] = combinedHash;
									memoGroup[slot] = drawGroup;
								}
							}
						}

						if (drawGroup == null) {
							drawGroup = new LevelRenderer.ChunkDrawGroup(vertexBuffer.slice(), indexBuffer != null ? indexBuffer.slice() : null, itype[k], this.zenith$drawList(n));
							drawGroupCache.put(combinedHash, drawGroup);
							for (int m = 0; m < memoGroup.length; m++) {
								if (memoGroup[m] != null && memoKey[m] == combinedHash) memoGroup[m] = drawGroup;
							}
							if (!(layer.translucent() && respectTranslucentOrder)) {
								int slot = li * MEMO + this.zenith$memoNext[li];
								this.zenith$memoNext[li] = (this.zenith$memoNext[li] + 1) % MEMO;
								memoKey[slot] = combinedHash;
								memoGroup[slot] = drawGroup;
							}
							drawGroups.get(layer).add(drawGroup);
						}

						int firstIndex = firstIdx[k];
						DynamicGpuData.IndexedDraw indexed = cand[k];
						if (indexed == null || indexed.indexCount() != indexCount || indexed.firstIndex() != firstIndex || indexed.baseInstance() != sectionInfoDataIndex) {
							indexed = new DynamicGpuData.IndexedDraw(indexCount, 1, firstIndex, 0, sectionInfoDataIndex);
							SectionDrawCache cache = caches[s];
							if (cache != null) cache.zenith$draws()[li] = indexed;
						}
						drawGroup.draws().add(indexed);
					}
				}
			} finally {
				dispatcher.unlock();
			}
		}

		return largestIndexCount;
	}
}
