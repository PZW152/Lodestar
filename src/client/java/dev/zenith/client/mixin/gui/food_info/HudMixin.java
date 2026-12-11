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
 * Hunger bar details:
 * <ul>
 * <li>saturation (hidden in vanilla) turns the dark outline of the drumsticks it covers gold, one drumstick per two
 * points (a half outline for an odd point), so a glance shows how long until hunger starts dropping;</li>
 * <li>holding food shows the drumsticks it would restore, pulsing, and the saturation it would add as a pulsing gold
 * outline.</li>
 * </ul>
 * The outline is the ring of {@code hud/food_empty} outside {@code hud/food_full}, drawn pixel by pixel.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Unique private static final Identifier FULL = Identifier.withDefaultNamespace("hud/food_full");
	@Unique private static final Identifier HALF = Identifier.withDefaultNamespace("hud/food_half");
	/** Drumstick outline, one row per int, bit x = column x. */
	@Unique private static final int[] RING = {12, 18, 33, 65, 66, 68, 440, 320, 192};
	@Unique private static final int GOLD = 0xFFFFC21C;
	@Shadow @Final private Minecraft minecraft;
	@Shadow private int tickCount;

	@Unique
	private static void zenith$ring(GuiGraphicsExtractor graphics, int xo, int yo, boolean half, int color) {
		for (int y = 0; y < 9; y++) {
			int row = RING[y];
			for (int x = 0; x < 9; x++) {
				// the half outline is the meat end (left), matching which end vanilla's half drumstick keeps
				if ((row >> x & 1) != 0 && (!half || x < 5)) graphics.fill(xo + x, yo + y, xo + x + 1, yo + y + 1, color);
			}
		}
	}

	@Inject(method = "extractFood", at = @At("TAIL"))
	private void zenith$foodInfo(GuiGraphicsExtractor graphics, Player player, int yLineBase, int xRight, CallbackInfo ci) {
		FoodData data = player.getFoodData();
		int food = data.getFoodLevel();
		int saturation = Math.min(20, (int) Math.ceil(data.getSaturationLevel()));
		for (int i = 0; i < 10; i++) {
			int lo = i * 2 + 1;
			if (lo <= saturation) zenith$ring(graphics, xRight - i * 8 - 9, yLineBase, lo == saturation, GOLD);
		}

		ItemStack held = player.getMainHandItem();
		FoodProperties props = held.get(DataComponents.FOOD);
		if (props == null) {
			held = player.getOffhandItem();
			props = held.get(DataComponents.FOOD);
		}
		if (props == null || food >= 20 && !props.canAlwaysEat()) return;
		int after = Math.min(20, food + props.nutrition());
		// vanilla FoodData.add: saturation += nutrition * modifier * 2 (FoodProperties stores the product), capped at food
		int satAfter = Math.min(after, (int) Math.ceil(data.getSaturationLevel() + props.saturation()));
		float pulse = 0.35F + 0.35F * (float) Math.sin((this.tickCount + this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false)) * 0.3F);
		int alpha = (int) (Math.max(0.1F, pulse + 0.3F) * 255);
		int color = alpha << 24 | 0xFFFFFF;
		for (int i = 0; i < 10; i++) {
			int xo = xRight - i * 8 - 9;
			int lo = i * 2 + 1, hi = i * 2 + 2;
			if (hi > food && lo <= after) graphics.blitSprite(GuiPipeline.TEXTURED, hi <= after ? FULL : HALF, xo, yLineBase, 9, 9, color);
			if (lo > saturation && lo <= satAfter) zenith$ring(graphics, xo, yLineBase, lo == satAfter, alpha << 24 | (GOLD & 0xFFFFFF));
		}
	}
}
