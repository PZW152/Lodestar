package dev.lodestar.client.mixin.gui.mount_hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Riding a horse, camel, strider or pig no longer hides your hunger and experience:
 * <ul>
 * <li>the hunger bar stays, and the mount's hearts move up one row above it (and above the air bubbles when
 * those show);</li>
 * <li>the experience bar stays and gives way to the jump-strength bar only while you charge a jump (or during the
 * mount's jump cooldown).</li>
 * </ul>
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Shadow @Final private Minecraft minecraft;

	@Shadow
	private boolean willPrioritizeJumpInfo() {
		throw new AssertionError();
	}

	@Redirect(method = "extractPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;getVehicleMaxHearts(Lnet/minecraft/world/entity/LivingEntity;)I"))
	private int lodestar$keepFood(Hud hud, @Nullable LivingEntity vehicle) {
		return 0;
	}

	@Redirect(method = "extractVehicleHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiHeight()I"))
	private int lodestar$raiseMountHearts(GuiGraphicsExtractor graphics) {
		var player = this.minecraft.player;
		boolean air = player != null && (player.isUnderWater() || player.getAirSupply() < player.getMaxAirSupply());
		boolean survival = this.minecraft.gameMode != null && this.minecraft.gameMode.canHurtPlayer();
		return graphics.guiHeight() - (survival ? (air ? 20 : 10) : 0);
	}

	@Inject(method = "nextContextualInfoState", at = @At("HEAD"), cancellable = true)
	private void lodestar$experienceWhileRiding(CallbackInfoReturnable<Hud.ContextualInfo> cir) {
		var player = this.minecraft.player;
		if (player.jumpableVehicle() != null && this.minecraft.gameMode.hasExperience() && !this.willPrioritizeJumpInfo()
			&& !player.connection.getWaypointManager().hasWaypoints()) {
			cir.setReturnValue(Hud.ContextualInfo.EXPERIENCE);
		}
	}
}
