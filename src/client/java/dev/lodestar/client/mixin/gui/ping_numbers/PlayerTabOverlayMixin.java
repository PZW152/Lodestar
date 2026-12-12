package dev.lodestar.client.mixin.gui.ping_numbers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player list shows each player's ping in milliseconds, coloured like the vanilla signal bars. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	@Shadow @Final private Minecraft minecraft;

	/** Room for "999ms" instead of the 10-pixel icon. */
	@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 13))
	private int lodestar$widerPing(int original) {
		return 27;
	}

	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void lodestar$pingNumber(GuiGraphicsExtractor graphics, int slotWidth, int xo, int yo, PlayerInfo info, CallbackInfo ci) {
		int latency = info.getLatency();
		if (latency < 0) return;
		int color = latency < 150 ? 0xFF55FF55 : latency < 300 ? 0xFFFFFF55 : latency < 600 ? 0xFFFFAA00 : 0xFFFF5555;
		String text = Math.min(latency, 9999) + "ms";
		graphics.text(this.minecraft.font, text, xo + slotWidth - 1 - this.minecraft.font.width(text), yo, color, true);
		ci.cancel();
	}
}
