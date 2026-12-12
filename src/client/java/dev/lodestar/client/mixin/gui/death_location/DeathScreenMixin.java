package dev.lodestar.client.mixin.gui.death_location;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The death screen says where you died, and the same line goes to chat so it is still there after respawning. */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen {
	@Shadow @Final private LocalPlayer player;
	@Unique private Component lodestar$where;

	protected DeathScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void lodestar$remember(@Nullable Component causeOfDeath, boolean hardcore, LocalPlayer player, CallbackInfo ci) {
		BlockPos p = player.blockPosition();
		String dim = player.level().dimension().identifier().getPath().replace('_', ' ');
		this.lodestar$where = Component.translatable("lodestar.death.location", p.getX(), p.getY(), p.getZ(), dim);
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(this.lodestar$where.copy().withStyle(ChatFormatting.GRAY));
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void lodestar$show(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (this.lodestar$where != null) graphics.centeredText(this.font, this.lodestar$where, this.width / 2, 112, 0xFFFFFFFF);
	}
}
