package dev.zenith.client.mixin.gui.mount_stats;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractMountInventoryMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * A horse's inventory shows what breeders otherwise measure by hand: top speed in blocks per second, jump height in
 * blocks and maximum health, beside the window. Values come from the same attributes the game moves the horse with.
 */
@Mixin(AbstractMountInventoryScreen.class)
public abstract class AbstractMountInventoryScreenMixin<T extends AbstractMountInventoryMenu> extends AbstractContainerScreen<T> {
	@Shadow @Final protected LivingEntity mount;

	protected AbstractMountInventoryScreenMixin(T menu, Inventory inventory, Component title, int w, int h) {
		super(menu, inventory, title, w, h);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		if (!(this.mount instanceof AbstractHorse horse)) return;
		// blocks per second: attribute is blocks per tick before friction; 42.16 is the measured ground conversion
		double speed = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
		double j = horse.getAttributeValue(Attributes.JUMP_STRENGTH);
		double jump = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
		int x = this.leftPos + this.imageWidth + 4, y = this.topPos + 4;
		graphics.text(this.font, Component.translatable("zenith.mount.speed", String.format(Locale.ROOT, "%.2f", speed)), x, y, 0xFFFFFFFF, true);
		graphics.text(this.font, Component.translatable("zenith.mount.jump", String.format(Locale.ROOT, "%.2f", jump)), x, y + 11, 0xFFFFFFFF, true);
		graphics.text(this.font, Component.translatable("zenith.mount.health", String.format(Locale.ROOT, "%.0f", horse.getMaxHealth() / 2.0F)), x, y + 22, 0xFFFFFFFF, true);
	}
}
