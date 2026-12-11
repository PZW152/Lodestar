package dev.zenith.client.mixin.render.section_scan;

import dev.zenith.util.ZenithPool;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Two loops of every frame walk all visible sections (tens of thousands at a high view distance) to find the few
 * that need a rebuild or carry block entities, one or two cache misses per section on the render thread. Both now get
 * a list pre-filtered on all cores, in the same order. The loops still make every one of their own checks, and the
 * filter only drops sections the loop would skip anyway: a section that is not dirty (only the render thread sets the
 * flag) and one whose mesh has no renderable block entities.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@Shadow private @Nullable SectionUpdateTracker sectionUpdateTracker;

	@Unique private final ObjectArrayList<SectionRenderDispatcher.RenderSection> zenith$dirty = new ObjectArrayList<>();
	@Unique private final ObjectArrayList<SectionRenderDispatcher.RenderSection> zenith$withBlockEntities = new ObjectArrayList<>();
	@Unique private boolean[] zenith$keep = new boolean[0];

	@Unique
	private ObjectArrayList<SectionRenderDispatcher.RenderSection> zenith$filter(
		ObjectArrayList<SectionRenderDispatcher.RenderSection> all, ObjectArrayList<SectionRenderDispatcher.RenderSection> out,
		java.util.function.Predicate<SectionRenderDispatcher.RenderSection> keepIf
	) {
		int n = all.size();
		if (n < 1024) return all;
		if (this.zenith$keep.length < n) this.zenith$keep = new boolean[n * 3 / 2];
		boolean[] keep = this.zenith$keep;
		ZenithPool.forEach(n, 256, ZenithPool.THREADS, i -> keep[i] = keepIf.test(all.get(i)));
		out.clear();
		for (int i = 0; i < n; i++) {
			if (keep[i]) out.add(all.get(i));
		}
		return out;
	}

	@Redirect(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<SectionRenderDispatcher.RenderSection> zenith$dirtySections(LevelRenderer renderer) {
		SectionUpdateTracker tracker = this.sectionUpdateTracker;
		ObjectArrayList<SectionRenderDispatcher.RenderSection> all = renderer.visibleSections();
		if (tracker == null) return all;
		return this.zenith$filter(all, this.zenith$dirty, section -> {
			SectionUpdateTracker.SectionDirtyState state = tracker.getDirtyState(section.getSectionNode());
			return state != null && state.isDirty();
		});
	}

	@Redirect(method = "extractVisibleBlockEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;visibleSections()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<SectionRenderDispatcher.RenderSection> zenith$blockEntitySections(LevelRenderer renderer) {
		return this.zenith$filter(renderer.visibleSections(), this.zenith$withBlockEntities, section -> !section.getSectionMesh().getRenderableBlockEntities().isEmpty());
	}
}
