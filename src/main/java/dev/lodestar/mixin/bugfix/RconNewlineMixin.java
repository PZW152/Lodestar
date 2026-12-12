package dev.lodestar.mixin.bugfix;

import net.minecraft.network.chat.Component;
import net.minecraft.server.rcon.RconConsoleSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MC-7569: RCON glues every output line of a command together with no separator. */
@Mixin(RconConsoleSource.class)
public abstract class RconNewlineMixin {
	@Shadow @Final private StringBuffer buffer;

	@Inject(method = "sendSystemMessage", at = @At("HEAD"))
	private void lodestar$separateLines(Component message, CallbackInfo ci) {
		if (!this.buffer.isEmpty()) this.buffer.append('\n');
	}
}
