package dev.lodestar.client.mixin.bugfix.mining;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MC-176559: picking up XP with a Mending tool changes its durability, which the client counts as "a different tool"
 * and restarts breaking the block from zero. Durability alone no longer counts as a different tool.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MendingKeepsMiningMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow private BlockPos destroyBlockPos;
	@Shadow private ItemStack destroyingItem;

	@Inject(method = "sameDestroyTarget", at = @At("RETURN"), cancellable = true)
	private void lodestar$ignoreDurability(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() || !pos.equals(this.destroyBlockPos)) return;
		ItemStack selected = this.minecraft.player.getMainHandItem();
		if (!selected.isDamageableItem() || !ItemStack.isSameItem(selected, this.destroyingItem)) return;
		ItemStack probe = selected.copy();
		probe.setDamageValue(this.destroyingItem.getDamageValue());
		if (ItemStack.isSameItemSameComponents(probe, this.destroyingItem)) {
			this.destroyingItem = selected.copy();
			cir.setReturnValue(true);
		}
	}
}
