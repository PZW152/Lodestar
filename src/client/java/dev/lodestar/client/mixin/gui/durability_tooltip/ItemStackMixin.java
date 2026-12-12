package dev.lodestar.client.mixin.gui.durability_tooltip;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Damaged tools and armour show "Durability: x / y" without turning on advanced tooltips (F3+H, which shows it too). */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "addDetailsToTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/TooltipFlag;isAdvanced()Z", ordinal = 0))
	private void lodestar$durability(Item.TooltipContext context, TooltipDisplay display, @Nullable Player player, TooltipFlag flag, Consumer<Component> builder, CallbackInfo ci) {
		ItemStack self = (ItemStack) (Object) this;
		if (!flag.isAdvanced() && self.isDamaged() && display.shows(DataComponents.DAMAGE)) {
			int left = self.getMaxDamage() - self.getDamageValue();
			ChatFormatting color = left * 10 <= self.getMaxDamage() ? ChatFormatting.RED : ChatFormatting.GRAY;
			builder.accept(Component.translatable("lodestar.durability", left, self.getMaxDamage()).withStyle(color));
		}
	}
}
