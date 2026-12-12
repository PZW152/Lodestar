package dev.lodestar.client.mixin.gui.chat_history;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Chat keeps the last 1,000 messages instead of 100, so scrolling back after a busy minute still works. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100), require = 2)
	private int lodestar$longerHistory(int original) {
		return 1000;
	}
}
