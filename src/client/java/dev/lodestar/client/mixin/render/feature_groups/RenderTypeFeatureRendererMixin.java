package dev.lodestar.client.mixin.render.feature_groups;

import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Vanilla bug (quadratic work): after preparing each group of entity/item/block-entity geometry, prepareGroup asks the
 * index buffer to fit the index count of every draw of every group prepared so far this frame, not just the new one.
 * With N groups (every strictly ordered translucent submit is its own group) that is N^2/2 calls. The request is a
 * running maximum, earlier groups' draws no longer grow, and the condition it checks only changes in upload(), which
 * runs after all groups are prepared, so asking only for the new group's draws gives the same index buffer size.
 */
@Mixin(RenderTypeFeatureRenderer.class)
public abstract class RenderTypeFeatureRendererMixin {
	@Redirect(method = "prepareGroup", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0))
	private Iterator<?> lodestar$onlyNewGroup(List<?> groups) {
		return groups.isEmpty() ? groups.iterator() : List.of(groups.getLast()).iterator();
	}
}
