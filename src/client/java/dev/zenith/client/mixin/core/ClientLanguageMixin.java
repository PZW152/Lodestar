package dev.zenith.client.mixin.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Zenith's few strings (there is no Fabric API to load mod language files), added under the vanilla ones. */
@Mixin(ClientLanguage.class)
public abstract class ClientLanguageMixin {
	@Unique
	private static final Map<String, Map<String, String>> ZENITH_STRINGS = Map.of(
		"en_us", Map.ofEntries(
			Map.entry("key.zenith.zoom", "Zoom"),
			Map.entry("zenith.durability", "Durability: %s / %s"),
			Map.entry("zenith.food.tooltip", "Restores %s hunger, %s saturation"),
			Map.entry("zenith.hud.position", "Position: %s, %s, %s"),
			Map.entry("zenith.hud.time", "Day %s, %s"),
			Map.entry("zenith.hud.death", "Last death: %s, %s, %s (%s blocks)"),
			Map.entry("zenith.hud.death_other", "Last death: another dimension"),
			Map.entry("zenith.hud.death_none", "No death recorded"),
			Map.entry("zenith.death.location", "You died at %s, %s, %s (%s)"),
			Map.entry("zenith.mount.speed", "Speed: %s blocks/s"),
			Map.entry("zenith.mount.jump", "Jump: %s blocks"),
			Map.entry("zenith.mount.health", "Health: %s ❤"),
			Map.entry("zenith.durability.low", "%s is about to break (%s left)")),
		"zh_tw", Map.ofEntries(
			Map.entry("key.zenith.zoom", "縮放視野"),
			Map.entry("zenith.durability", "耐久度：%s / %s"),
			Map.entry("zenith.food.tooltip", "回復 %s 飢餓值、%s 飽和度"),
			Map.entry("zenith.hud.position", "位置：%s, %s, %s"),
			Map.entry("zenith.hud.time", "第 %s 天 %s"),
			Map.entry("zenith.hud.death", "上次死亡：%s, %s, %s（%s 格）"),
			Map.entry("zenith.hud.death_other", "上次死亡：在其他維度"),
			Map.entry("zenith.hud.death_none", "沒有死亡紀錄"),
			Map.entry("zenith.death.location", "死亡位置：%s, %s, %s（%s）"),
			Map.entry("zenith.mount.speed", "速度：%s 格/秒"),
			Map.entry("zenith.mount.jump", "跳躍：%s 格"),
			Map.entry("zenith.mount.health", "生命值：%s ❤"),
			Map.entry("zenith.durability.low", "%s 快壞了（剩 %s）")),
		"zh_hk", Map.ofEntries(
			Map.entry("key.zenith.zoom", "縮放視野"),
			Map.entry("zenith.durability", "耐久度：%s / %s"),
			Map.entry("zenith.food.tooltip", "回復 %s 飢餓值、%s 飽和度"),
			Map.entry("zenith.hud.position", "位置：%s, %s, %s"),
			Map.entry("zenith.hud.time", "第 %s 天 %s"),
			Map.entry("zenith.hud.death", "上次死亡：%s, %s, %s（%s 格）"),
			Map.entry("zenith.hud.death_other", "上次死亡：在其他維度"),
			Map.entry("zenith.hud.death_none", "沒有死亡紀錄"),
			Map.entry("zenith.death.location", "死亡位置：%s, %s, %s（%s）"),
			Map.entry("zenith.mount.speed", "速度：%s 格/秒"),
			Map.entry("zenith.mount.jump", "跳躍：%s 格"),
			Map.entry("zenith.mount.health", "生命值：%s ❤"),
			Map.entry("zenith.durability.low", "%s 快壞了（剩 %s）")),
		"zh_cn", Map.ofEntries(
			Map.entry("key.zenith.zoom", "缩放视野"),
			Map.entry("zenith.durability", "耐久度：%s / %s"),
			Map.entry("zenith.food.tooltip", "恢复 %s 饥饿值、%s 饱和度"),
			Map.entry("zenith.hud.position", "位置：%s, %s, %s"),
			Map.entry("zenith.hud.time", "第 %s 天 %s"),
			Map.entry("zenith.hud.death", "上次死亡：%s, %s, %s（%s 格）"),
			Map.entry("zenith.hud.death_other", "上次死亡：在其他维度"),
			Map.entry("zenith.hud.death_none", "没有死亡记录"),
			Map.entry("zenith.death.location", "死亡位置：%s, %s, %s（%s）"),
			Map.entry("zenith.mount.speed", "速度：%s 格/秒"),
			Map.entry("zenith.mount.jump", "跳跃：%s 格"),
			Map.entry("zenith.mount.health", "生命值：%s ❤"),
			Map.entry("zenith.durability.low", "%s 快坏了（剩 %s）"))
	);

	@Redirect(method = "loadFrom", at = @At(value = "INVOKE", target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
	private static Map<String, String> zenith$addStrings(Map<String, String> translations, ResourceManager resourceManager, List<String> languageStack, boolean defaultRightToLeft) {
		Map<String, String> all = new HashMap<>(ZENITH_STRINGS.get("en_us"));
		for (String code : languageStack) {
			Map<String, String> strings = ZENITH_STRINGS.get(code);
			if (strings != null) all.putAll(strings);
		}
		all.putAll(translations);
		return Map.copyOf(all);
	}
}
