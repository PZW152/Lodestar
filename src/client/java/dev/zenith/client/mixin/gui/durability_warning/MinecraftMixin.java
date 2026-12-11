package dev.zenith.client.mixin.gui.durability_warning;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A tool, weapon or piece of armour that is about to break says so once, above the hotbar, with a low note: when its
 * remaining durability drops to 5% (at least 10 uses) and again at 3 uses left. Only a drop on the same kind of item
 * in the same slot counts (the server sends a new stack object with every point of damage), so switching hotbar slots
 * or putting on worn armour stays quiet.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Unique private static final EquipmentSlot[] ZENITH$SLOTS = EquipmentSlot.values();
	@Unique private final Object[] zenith$keys = new Object[ZENITH$SLOTS.length];
	@Unique private final int[] zenith$left = new int[ZENITH$SLOTS.length];

	@Inject(method = "tick", at = @At("TAIL"))
	private void zenith$watch(CallbackInfo ci) {
		LocalPlayer player = ((Minecraft) (Object) this).player;
		if (player == null) return;
		for (int i = 0; i < ZENITH$SLOTS.length; i++) {
			ItemStack stack = player.getItemBySlot(ZENITH$SLOTS[i]);
			int left = stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : -1;
			Object key = ZENITH$SLOTS[i] == EquipmentSlot.MAINHAND
				? java.util.List.of(stack.getItem(), player.getInventory().getSelectedSlot())
				: stack.getItem();
			if (key.equals(this.zenith$keys[i]) && left >= 0 && left < this.zenith$left[i]) {
				int warn = Math.max(10, stack.getMaxDamage() / 20);
				int was = this.zenith$left[i];
				if (was > warn && left <= warn || was > 3 && left <= 3) {
					Minecraft mc = (Minecraft) (Object) this;
					mc.gui.hud.setOverlayMessage(Component.translatable("zenith.durability.low", stack.getHoverName(), left).withStyle(ChatFormatting.RED), false);
					mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.6F, 0.6F));
				}
			}
			this.zenith$keys[i] = key;
			this.zenith$left[i] = left;
		}
	}
}
