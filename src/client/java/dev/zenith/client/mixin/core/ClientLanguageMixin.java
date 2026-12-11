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
		"en_us", Map.of("key.zenith.zoom", "Zoom", "zenith.durability", "Durability: %s / %s"),
		"zh_tw", Map.of("key.zenith.zoom", "縮放視野", "zenith.durability", "耐久度：%s / %s"),
		"zh_hk", Map.of("key.zenith.zoom", "縮放視野", "zenith.durability", "耐久度：%s / %s"),
		"zh_cn", Map.of("key.zenith.zoom", "缩放视野", "zenith.durability", "耐久度：%s / %s")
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
