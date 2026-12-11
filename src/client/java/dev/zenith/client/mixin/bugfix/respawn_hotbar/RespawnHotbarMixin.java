package dev.zenith.client.mixin.bugfix.respawn_hotbar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC-143474: respawning (or changing dimension) always resets the selected hotbar slot to the first one. */
@Mixin(ClientPacketListener.class)
public abstract class RespawnHotbarMixin {
	@Unique private int zenith$slot = -1;

	@Inject(method = "handleRespawn", at = @At("HEAD"))
	private void zenith$remember(ClientboundRespawnPacket packet, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		this.zenith$slot = mc.isSameThread() && mc.player != null ? mc.player.getInventory().getSelectedSlot() : -1;
	}

	@Inject(method = "handleRespawn", at = @At("TAIL"))
	private void zenith$restore(ClientboundRespawnPacket packet, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (this.zenith$slot >= 0 && mc.isSameThread() && mc.player != null) mc.player.getInventory().setSelectedSlot(this.zenith$slot);
		this.zenith$slot = -1;
	}
}
