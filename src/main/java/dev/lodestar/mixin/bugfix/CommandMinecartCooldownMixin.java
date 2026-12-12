package dev.lodestar.mixin.bugfix;

import net.minecraft.world.entity.vehicle.minecart.MinecartCommandBlock;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC-121903: a command block minecart's 4-tick execution cooldown is not saved, so it resets on every reload. */
@Mixin(MinecartCommandBlock.class)
public abstract class CommandMinecartCooldownMixin {
	@Shadow private int lastActivated;

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void lodestar$save(ValueOutput output, CallbackInfo ci) {
		int since = ((MinecartCommandBlock) (Object) this).tickCount - this.lastActivated;
		output.putInt("lodestar:TicksSinceExecution", Math.clamp(since, 0, 4));
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void lodestar$load(ValueInput input, CallbackInfo ci) {
		this.lastActivated = ((MinecartCommandBlock) (Object) this).tickCount - input.getIntOr("lodestar:TicksSinceExecution", input.getIntOr("zenith:TicksSinceExecution", 4)); // the mod was named Zenith before v0.20
	}
}
