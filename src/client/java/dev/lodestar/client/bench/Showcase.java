package dev.lodestar.client.bench;

import dev.lodestar.Lodestar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * -Dlodestar.clientBench.showcase=true: after chunks are ready, set up a night scene that exercises the visual
 * features (torch in hand, dropped glowstone, a blaze, hunger with bread in the off hand, riding a horse later),
 * take screenshots into screenshots/, and quit. Used to check features by eye.
 */
public final class Showcase {
	public static final boolean ENABLED = Boolean.getBoolean("lodestar.clientBench.showcase");
	private static int ticks;

	private Showcase() {
	}

	private static void command(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}

	/** @return true when finished */
	public static boolean tick(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		ticks++;
		if (ticks == 1) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				command(server, "time set midnight");
				command(server, "weather clear");
				command(server, "gamemode survival @a");
				command(server, "execute as @a at @s positioned over motion_blocking_no_leaves run tp @s ~ ~ ~");
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
				player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BREAD, 8));
				player.getFoodData().setFoodLevel(11);
				player.getFoodData().setSaturation(6.0F);
				String at = player.getBlockX() + " " + player.getBlockY() + " " + player.getBlockZ();
				command(server, "execute positioned " + at + " run summon blaze ^-4 ^ ^7 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
				command(server, "execute positioned " + at + " run summon item ^5 ^ ^6 {PickupDelay:32767,Item:{id:\"minecraft:glowstone\",count:1}}");
				command(server, "execute positioned " + at + " run summon zombie ^ ^ ^10 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Fire:32767s}");
			});
		}
		if (mc.player != null && ticks < 200) {
			mc.player.setYRot(0.0F);
			mc.player.setXRot(30.0F);
		}
		if (ticks == 160) shot(mc, "night: torch in hand, blaze, glowstone, burning zombie; hunger shows saturation and bread preview");
		if (ticks == 170) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
				player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.CLOCK));
				String at = player.getBlockX() + " " + player.getBlockY() + " " + player.getBlockZ();
				command(server, "execute positioned " + at + " run summon horse ~ ~ ~ {Tame:1b,SaddleItem:{id:\"minecraft:saddle\",count:1},Tags:[\"zr\"]}");
				command(server, "ride " + player.getScoreboardName() + " mount @e[type=horse,tag=zr,limit=1,sort=nearest]");
				command(server, "xp set @a 23 levels");
			});
		}
		if (ticks == 230) shot(mc, "riding: food and experience stay, mount hearts above food; compass and clock lines; torch light gone");
		if (ticks == 235) dev.lodestar.client.util.Zoom.KEY.setDown(true);
		if (ticks == 255) shot(mc, "zoom key held: 4x");
		if (ticks == 256) dev.lodestar.client.util.Zoom.KEY.setDown(false);
		if (ticks == 260) mc.player.sendOpenInventory();
		if (ticks == 275) shot(mc, "horse inventory: speed, jump, health");
		if (ticks == 280) {
			mc.gui.setScreen(null);
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				player.stopRiding();
				ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
				pick.setDamageValue(pick.getMaxDamage() - 80);
				player.setItemInHand(InteractionHand.MAIN_HAND, pick);
			});
		}
		if (ticks == 290) {
			server.execute(() -> {
				ItemStack pick = server.getPlayerList().getPlayers().get(0).getMainHandItem();
				pick.setDamageValue(pick.getMaxDamage() - 77);
			});
		}
		if (ticks == 300) shot(mc, "durability warning above the hotbar");
		if (ticks == 305) server.execute(() -> command(server, "kill @a"));
		if (ticks == 330) shot(mc, "death screen with the death position");
		if (ticks == 335) mc.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(null, mc.options));
		if (ticks == 345) shot(mc, "options screen with the Lodestar button");
		if (ticks == 350) mc.gui.setScreen(new dev.lodestar.client.gui.LodestarScreen(null));
		if (ticks == 360) shot(mc, "Lodestar settings screen");
		return ticks >= 370;
	}

	private static void shot(Minecraft mc, String what) {
		Screenshot.grab(mc.gameDirectory, mc.gameRenderer.mainRenderTarget(), message -> Lodestar.LOGGER.info("[SHOWCASE] {} -> {}", what, message.getString()));
	}
}
