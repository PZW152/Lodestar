package dev.lodestar.client.mixin.core;

import com.llamalad7.mixinextras.sugar.Local;
import dev.lodestar.client.gui.LodestarScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A full-width "Lodestar..." button under the vanilla option buttons opens the feature switches. */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin extends Screen {
	protected OptionsScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addToContents(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"))
	private void lodestar$addButton(CallbackInfo ci, @Local GridLayout.RowHelper helper) {
		helper.addChild(Button.builder(Component.translatable("lodestar.options"),
			b -> this.minecraft.gui.setScreen(new LodestarScreen(this))).width(310).build(), 2);
	}
}
