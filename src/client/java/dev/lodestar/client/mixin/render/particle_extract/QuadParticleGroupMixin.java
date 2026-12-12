package dev.lodestar.client.mixin.render.particle_extract;

import dev.lodestar.util.LodestarPool;
import java.util.Map;
import java.util.Queue;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Particle extraction (camera-facing rotation, interpolation, a light lookup per particle) on all cores when a group
 * holds many particles (explosions, campfires, rain splashes). Contiguous runs of the particle queue extract into their
 * own buffers, which are then appended in run order, so every layer receives its particles in the same order as the
 * sequential loop. Extraction only reads the level and the camera, and writes the particle's own fields.
 */
@Mixin(QuadParticleGroup.class)
public abstract class QuadParticleGroupMixin extends ParticleGroup<SingleQuadParticle> {
	@Unique private static final int LODESTAR$MIN_PARALLEL = 2048;
	@Unique private static final int LODESTAR$RUN = 512;

	@Shadow @Final private ParticleRenderType particleType;
	@Shadow @Final private QuadParticleRenderState particleTypeRenderState;

	@Unique private SingleQuadParticle[] lodestar$snapshot = new SingleQuadParticle[0];
	@Unique private QuadParticleRenderState[] lodestar$runs = new QuadParticleRenderState[0];

	protected QuadParticleGroupMixin(ParticleEngine engine) {
		super(engine);
	}

	@Unique
	private void lodestar$extractOne(SingleQuadParticle particle, QuadParticleRenderState into, Frustum frustum, Camera camera, float partialTickTime) {
		if (frustum.pointInFrustum(particle.x, particle.y, particle.z)) {
			try {
				particle.extract(into, camera, partialTickTime);
			} catch (Throwable throwable) {
				CrashReport report = CrashReport.forThrowable(throwable, "Rendering Particle");
				CrashReportCategory category = report.addCategory("Particle being rendered");
				category.setDetail("Particle", particle::toString);
				category.setDetail("Particle Type", this.particleType::toString);
				throw new ReportedException(report);
			}
		}
	}

	/**
	 * @author Lodestar
	 * @reason parallel extraction for large groups, see class comment
	 */
	@Overwrite
	public ParticleGroupRenderState extractRenderState(final Frustum frustum, final Camera camera, final float partialTickTime) {
		Queue<SingleQuadParticle> queue = this.particles;
		int n = queue.size();
		QuadParticleRenderState target = this.particleTypeRenderState;
		if (n < LODESTAR$MIN_PARALLEL) {
			for (SingleQuadParticle particle : queue) this.lodestar$extractOne(particle, target, frustum, camera, partialTickTime);
			return target;
		}
		if (this.lodestar$snapshot.length < n) this.lodestar$snapshot = new SingleQuadParticle[n * 3 / 2];
		SingleQuadParticle[] all = queue.toArray(this.lodestar$snapshot);
		int runs = (n + LODESTAR$RUN - 1) / LODESTAR$RUN;
		if (this.lodestar$runs.length < runs) {
			QuadParticleRenderState[] grown = java.util.Arrays.copyOf(this.lodestar$runs, runs);
			for (int i = this.lodestar$runs.length; i < runs; i++) grown[i] = new QuadParticleRenderState();
			this.lodestar$runs = grown;
		}
		QuadParticleRenderState[] states = this.lodestar$runs;
		LodestarPool.forEach(runs, 1, LodestarPool.THREADS, r -> {
			QuadParticleRenderState into = states[r];
			into.clear();
			for (int i = r * LODESTAR$RUN, to = Math.min(n, i + LODESTAR$RUN); i < to; i++) {
				this.lodestar$extractOne(all[i], into, frustum, camera, partialTickTime);
			}
		});
		for (int r = 0; r < runs; r++) {
			for (Map.Entry<SingleQuadParticle.Layer, ?> entry : states[r].particles.entrySet()) {
				SingleQuadParticle.Layer layer = entry.getKey();
				((QuadParticleRenderState.Storage) entry.getValue()).forEachParticle(
					(x, y, z, xRot, yRot, zRot, wRot, scale, u0, u1, v0, v1, color, lightCoords) ->
						target.add(layer, x, y, z, xRot, yRot, zRot, wRot, scale, u0, u1, v0, v1, color, lightCoords)
				);
			}
		}
		java.util.Arrays.fill(all, 0, n, null);
		return target;
	}
}
