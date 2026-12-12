package dev.lodestar.client.mixin.gui.food_info;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Food tooltips say what eating it restores: "Restores 3 hunger, 3.6 saturation". */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "addDetailsToTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/TooltipFlag;isAdvanced()Z", ordinal = 0))
	private void lodestar$food(Item.TooltipContext context, TooltipDisplay display, @Nullable Player player, TooltipFlag flag, Consumer<Component> builder, CallbackInfo ci) {
		FoodProperties food = ((ItemStack) (Object) this).get(DataComponents.FOOD);
		if (food != null && food.nutrition() > 0) {
			String sat = food.saturation() == Math.rint(food.saturation()) ? Integer.toString((int) food.saturation()) : String.format(java.util.Locale.ROOT, "%.1f", food.saturation());
			builder.accept(Component.translatable("lodestar.food.tooltip", food.nutrition(), sat).withStyle(ChatFormatting.GOLD));
		}
	}
}
