package dev.lodestar.client.mixin.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lodestar's few strings (there is no Fabric API to load mod language files), added under the vanilla ones. */
@Mixin(ClientLanguage.class)
public abstract class ClientLanguageMixin {
	@Unique
	private static final Map<String, Map<String, String>> LODESTAR_STRINGS = Map.of(
		"en_us", Map.ofEntries(
			Map.entry("key.lodestar.zoom", "Zoom"),
			Map.entry("lodestar.durability", "Durability: %s / %s"),
			Map.entry("lodestar.food.tooltip", "Restores %s hunger, %s saturation"),
			Map.entry("lodestar.hud.position", "Position: %s, %s, %s"),
			Map.entry("lodestar.hud.time", "Day %s, %s"),
			Map.entry("lodestar.hud.death", "Last death: %s, %s, %s (%s blocks)"),
			Map.entry("lodestar.hud.death_other", "Last death: another dimension"),
			Map.entry("lodestar.hud.death_none", "No death recorded"),
			Map.entry("lodestar.death.location", "You died at %s, %s, %s (%s)"),
			Map.entry("lodestar.mount.speed", "Speed: %s blocks/s"),
			Map.entry("lodestar.mount.jump", "Jump: %s blocks"),
			Map.entry("lodestar.mount.health", "Health: %s ❤"),
			Map.entry("lodestar.durability.low", "%s is about to break (%s left)")),
		"zh_tw", Map.ofEntries(
			Map.entry("key.lodestar.zoom", "縮放視野"),
			Map.entry("lodestar.durability", "耐久度：%s / %s"),
			Map.entry("lodestar.food.tooltip", "回復 %s 飢餓值、%s 飽和度"),
			Map.entry("lodestar.hud.position", "位置：%s, %s, %s"),
			Map.entry("lodestar.hud.time", "第 %s 天 %s"),
			Map.entry("lodestar.hud.death", "上次死亡：%s, %s, %s（%s 格）"),
			Map.entry("lodestar.hud.death_other", "上次死亡：在其他維度"),
			Map.entry("lodestar.hud.death_none", "沒有死亡紀錄"),
			Map.entry("lodestar.death.location", "死亡位置：%s, %s, %s（%s）"),
			Map.entry("lodestar.mount.speed", "速度：%s 格/秒"),
			Map.entry("lodestar.mount.jump", "跳躍：%s 格"),
			Map.entry("lodestar.mount.health", "生命值：%s ❤"),
			Map.entry("lodestar.durability.low", "%s 快壞了（剩 %s）")),
		"zh_hk", Map.ofEntries(
			Map.entry("key.lodestar.zoom", "縮放視野"),
			Map.entry("lodestar.durability", "耐久度：%s / %s"),
			Map.entry("lodestar.food.tooltip", "回復 %s 飢餓值、%s 飽和度"),
			Map.entry("lodestar.hud.position", "位置：%s, %s, %s"),
			Map.entry("lodestar.hud.time", "第 %s 天 %s"),
			Map.entry("lodestar.hud.death", "上次死亡：%s, %s, %s（%s 格）"),
			Map.entry("lodestar.hud.death_other", "上次死亡：在其他維度"),
			Map.entry("lodestar.hud.death_none", "沒有死亡紀錄"),
			Map.entry("lodestar.death.location", "死亡位置：%s, %s, %s（%s）"),
			Map.entry("lodestar.mount.speed", "速度：%s 格/秒"),
			Map.entry("lodestar.mount.jump", "跳躍：%s 格"),
			Map.entry("lodestar.mount.health", "生命值：%s ❤"),
			Map.entry("lodestar.durability.low", "%s 快壞了（剩 %s）")),
		"zh_cn", Map.ofEntries(
			Map.entry("key.lodestar.zoom", "缩放视野"),
			Map.entry("lodestar.durability", "耐久度：%s / %s"),
			Map.entry("lodestar.food.tooltip", "恢复 %s 饥饿值、%s 饱和度"),
			Map.entry("lodestar.hud.position", "位置：%s, %s, %s"),
			Map.entry("lodestar.hud.time", "第 %s 天 %s"),
			Map.entry("lodestar.hud.death", "上次死亡：%s, %s, %s（%s 格）"),
			Map.entry("lodestar.hud.death_other", "上次死亡：在其他维度"),
			Map.entry("lodestar.hud.death_none", "没有死亡记录"),
			Map.entry("lodestar.death.location", "死亡位置：%s, %s, %s（%s）"),
			Map.entry("lodestar.mount.speed", "速度：%s 格/秒"),
			Map.entry("lodestar.mount.jump", "跳跃：%s 格"),
			Map.entry("lodestar.mount.health", "生命值：%s ❤"),
			Map.entry("lodestar.durability.low", "%s 快坏了（剩 %s）"))
	);

	@Redirect(method = "loadFrom", at = @At(value = "INVOKE", target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
	private static Map<String, String> lodestar$addStrings(Map<String, String> translations, ResourceManager resourceManager, List<String> languageStack, boolean defaultRightToLeft) {
		Map<String, String> all = new HashMap<>(LODESTAR_STRINGS.get("en_us"));
		for (String code : languageStack) {
			Map<String, String> strings = LODESTAR_STRINGS.get(code);
			if (strings != null) all.putAll(strings);
		}
		all.putAll(translations);
		return Map.copyOf(all);
	}
}
