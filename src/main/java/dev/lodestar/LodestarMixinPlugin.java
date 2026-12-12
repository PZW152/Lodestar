package dev.lodestar;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Applies a mixin only when its feature package is enabled in {@link LodestarConfig}. */
public class LodestarMixinPlugin implements IMixinConfigPlugin {
	private String root;

	@Override
	public void onLoad(String mixinPackage) {
		this.root = mixinPackage + ".";
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	/** dev.lodestar.mixin.entity.collisions.FooMixin -> "entity.collisions" */
	public static String featureOf(String root, String mixinClassName) {
		String rel = mixinClassName.substring(root.length());
		int last = rel.lastIndexOf('.');
		return last < 0 ? rel : rel.substring(0, last);
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		String feature = featureOf(this.root, mixinClassName);
		if (this.root.contains(".client.")) {
			if (feature.equals("core") || feature.startsWith("core.")) return true;
			feature = "client." + feature;
		}
		if (feature.equals("core") || feature.startsWith("core.")) return true; // harness/bookkeeping, always on
		return LodestarConfig.isEnabled(feature);
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
