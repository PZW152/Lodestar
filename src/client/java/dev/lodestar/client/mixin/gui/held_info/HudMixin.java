package dev.lodestar.client.mixin.gui.held_info;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What the item in your hand would tell you, written out (like Bedrock's "show coordinates"): a compass shows your
 * position, a clock the day and time (spinning "--:--" where clocks spin, as in the Nether), a recovery compass where
 * you last died and how far it is. Top left, hidden with F1 or while the debug screen is open.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Shadow @Final private Minecraft minecraft;
	@Shadow @Final private DebugScreenOverlay debugOverlay;
	@Shadow private boolean isHidden;

	@Unique
	private boolean lodestar$holding(Player player, Item item) {
		return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
	}

	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractEffects(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
	private void lodestar$heldInfo(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		Player player = this.minecraft.player;
		if (player == null || this.isHidden || this.debugOverlay.showDebugScreen() || this.minecraft.level == null) return;
		List<Component> lines = new ArrayList<>(3);
		if (this.lodestar$holding(player, Items.COMPASS)) {
			BlockPos p = player.blockPosition();
			lines.add(Component.translatable("lodestar.hud.position", p.getX(), p.getY(), p.getZ()));
		}
		if (this.lodestar$holding(player, Items.CLOCK)) {
			if (this.minecraft.level.dimensionType().hasFixedTime()) {
				lines.add(Component.translatable("lodestar.hud.time", "?", "--:--"));
			} else {
				long t = this.minecraft.level.getOverworldClockTime();
				long dayTime = Math.floorMod(t, 24000L);
				int hours = (int) ((dayTime / 1000 + 6) % 24);
				int minutes = (int) (dayTime % 1000 * 60 / 1000);
				lines.add(Component.translatable("lodestar.hud.time", Math.floorDiv(t, 24000L) + 1, String.format("%02d:%02d", hours, minutes)));
			}
		}
		if (this.lodestar$holding(player, Items.RECOVERY_COMPASS)) {
			Optional<GlobalPos> death = player.getLastDeathLocation();
			if (death.isEmpty()) {
				lines.add(Component.translatable("lodestar.hud.death_none"));
			} else if (!death.get().dimension().equals(this.minecraft.level.dimension())) {
				lines.add(Component.translatable("lodestar.hud.death_other"));
			} else {
				BlockPos d = death.get().pos();
				int dist = (int) Math.round(Math.sqrt(d.distToCenterSqr(player.position())));
				lines.add(Component.translatable("lodestar.hud.death", d.getX(), d.getY(), d.getZ(), dist));
			}
		}
		int y = 2;
		for (Component line : lines) {
			graphics.text(this.minecraft.font, line, 2, y, 0xFFFFFFFF, true);
			y += 10;
		}
	}
}
