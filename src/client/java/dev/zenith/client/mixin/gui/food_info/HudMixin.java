package dev.zenith.client.mixin.gui.food_info;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hunger bar details, drawn with the vanilla drumstick sprites:
 * <ul>
 * <li>saturation (hidden in vanilla) tints the drumsticks it covers gold, so you can see how long until hunger
 * starts dropping;</li>
 * <li>holding food shows the drumsticks it would restore, pulsing.</li>
 * </ul>
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Unique private static final Identifier FULL = Identifier.withDefaultNamespace("hud/food_full");
	@Unique private static final Identifier HALF = Identifier.withDefaultNamespace("hud/food_half");
	@Shadow @Final private Minecraft minecraft;
	@Shadow private int tickCount;

	@Inject(method = "extractFood", at = @At("TAIL"))
	private void zenith$foodInfo(GuiGraphicsExtractor graphics, Player player, int yLineBase, int xRight, CallbackInfo ci) {
		FoodData data = player.getFoodData();
		int food = data.getFoodLevel();
		int saturation = Math.min(food, (int) Math.ceil(data.getSaturationLevel()));
		for (int i = 0; i < 10; i++) {
			int xo = xRight - i * 8 - 9;
			if (i * 2 + 1 < saturation) graphics.blitSprite(GuiPipeline.TEXTURED, FULL, xo, yLineBase, 9, 9, 0xFFFFD84A);
			else if (i * 2 + 1 == saturation) graphics.blitSprite(GuiPipeline.TEXTURED, HALF, xo, yLineBase, 9, 9, 0xFFFFD84A);
		}

		ItemStack held = player.getMainHandItem();
		FoodProperties props = held.get(DataComponents.FOOD);
		if (props == null) {
			held = player.getOffhandItem();
			props = held.get(DataComponents.FOOD);
		}
		if (props == null || food >= 20 && !props.canAlwaysEat()) return;
		int after = Math.min(20, food + props.nutrition());
		float pulse = 0.35F + 0.35F * (float) Math.sin((this.tickCount + this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false)) * 0.3F);
		int color = ((int) (Math.max(0.1F, pulse + 0.3F) * 255) << 24) | 0xFFFFFF;
		for (int i = 0; i < 10; i++) {
			int xo = xRight - i * 8 - 9;
			int lo = i * 2 + 1, hi = i * 2 + 2;
			if (hi <= food || lo > after) continue;
			graphics.blitSprite(GuiPipeline.TEXTURED, hi <= after ? FULL : HALF, xo, yLineBase, 9, 9, color);
		}
	}
}
