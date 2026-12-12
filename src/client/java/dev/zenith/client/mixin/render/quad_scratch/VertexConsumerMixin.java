package dev.zenith.client.mixin.render.quad_scratch;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Every item and block model quad drawn outside the chunk meshes (dropped items, item frames, held items, block
 * entities) allocated a vector for its normal and one more for each of its four vertices: the largest allocation on
 * the render thread (about 900 MB over a 4,000-frame flight). The same JOML transforms now write into two per-thread
 * scratch vectors, so every vertex gets exactly the same floats.
 */
@Mixin(VertexConsumer.class)
public interface VertexConsumerMixin {
	@Shadow
	void addVertex(float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords, float nx, float ny, float nz);

	/**
	 * @author Zenith
	 * @reason scratch vectors instead of five allocations per quad, see class comment
	 */
	@Overwrite
	default void putBakedQuad(final PoseStack.Pose pose, final BakedQuad quad, final QuadInstance instance) {
		Vector3f[] scratch = dev.zenith.client.util.QuadScratch.get();
		Vector3fc normalVec = quad.direction().getUnitVec3f();
		Matrix4f matrix = pose.pose();
		Vector3f normal = pose.transformNormal(normalVec, scratch[0]);
		float nx = normal.x(), ny = normal.y(), nz = normal.z();
		int lightEmission = quad.materialInfo().lightEmission();
		Vector3f pos = scratch[1];

		for (int vertex = 0; vertex < 4; vertex++) {
			Vector3fc position = quad.position(vertex);
			long packedUv = quad.packedUV(vertex);
			short brightness = instance.getBrightness(vertex);
			int tint = instance.getColor();
			int vertexColor = ARGB.scaleRGB(tint, brightness);
			int light = instance.getLightCoordsWithEmission(vertex, lightEmission);
			matrix.transformPosition(position, pos);
			float u = UVPair.unpackU(packedUv);
			float v = UVPair.unpackV(packedUv);
			this.addVertex(pos.x(), pos.y(), pos.z(), vertexColor, u, v, instance.overlayCoords(), light, nx, ny, nz);
		}
	}
}
