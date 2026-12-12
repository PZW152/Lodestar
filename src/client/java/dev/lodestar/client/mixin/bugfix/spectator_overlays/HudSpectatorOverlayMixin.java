package dev.lodestar.client.mixin.bugfix.spectator_overlays;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * MC-215531 / MC-217716: a spectator sees through walls and has no body, yet keeps the carved-pumpkin (and any
 * other equippable camera) overlay and the green nausea overlay covering the screen. Spectators skip both.
 */
@Mixin(Hud.class)
public abstract class HudSpectatorOverlayMixin {
	@Shadow @Final private Minecraft minecraft;

	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
	private Object lodestar$noCameraOverlayForSpectators(ItemStack stack, DataComponentType<?> type, Operation<Object> original) {
		if (this.minecraft.player != null && this.minecraft.player.isSpectator()) return null;
		return original.call(stack, type);
	}

	@WrapOperation(method = "extractCameraOverlays", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getEffectBlendFactor(Lnet/minecraft/core/Holder;F)F"))
	private float lodestar$noNauseaForSpectators(net.minecraft.client.player.LocalPlayer player, Holder<MobEffect> effect, float partialTicks, Operation<Float> original) {
		if (player.isSpectator()) return 0.0F;
		return original.call(player, effect, partialTicks);
	}
}
