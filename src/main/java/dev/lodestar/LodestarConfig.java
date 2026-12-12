package dev.lodestar;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Per-feature switches, stored in config/lodestar.properties.
 * Every mixin lives in package dev.lodestar.mixin.&lt;area&gt;.&lt;feature&gt; (or the client equivalent);
 * the key "&lt;area&gt;.&lt;feature&gt;" turns the whole package on or off.
 * Set -Dlodestar.allOff=true to load the mod with every optimization disabled (A/B testing).
 */
public final class LodestarConfig {
	private static final Properties PROPS = new Properties();
	private static final Map<String, Boolean> SEEN = new TreeMap<>();
	private static final boolean ALL_OFF = Boolean.getBoolean("lodestar.allOff");
	private static boolean loaded;
	private static boolean migrated;

	private LodestarConfig() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("lodestar.properties");
	}

	private static synchronized void load() {
		if (loaded) return;
		loaded = true;
		Path f = file();
		if (!Files.exists(f)) { // the mod was named Zenith before v0.20: keep the user's switches, save() writes them under the new name
			f = f.resolveSibling("zenith.properties");
			migrated = Files.exists(f);
		}
		if (Files.exists(f)) {
			try (InputStream in = Files.newInputStream(f)) {
				PROPS.load(in);
			} catch (IOException e) {
				System.err.println("[Lodestar] could not read " + f + ": " + e);
			}
		}
	}

	public static synchronized boolean isEnabled(String feature) {
		load();
		String v = PROPS.getProperty(feature);
		boolean on = v == null || Boolean.parseBoolean(v.trim());
		SEEN.put(feature, on);
		return on && !ALL_OFF;
	}

	public static boolean allOff() {
		return ALL_OFF;
	}

	/** Writes back every key the mixin plugin asked about, so users see the full list. */
	public static synchronized void save() {
		load();
		boolean changed = false;
		for (Map.Entry<String, Boolean> e : SEEN.entrySet()) {
			if (!PROPS.containsKey(e.getKey())) {
				PROPS.setProperty(e.getKey(), Boolean.toString(e.getValue()));
				changed = true;
			}
		}
		if (!changed && !migrated) return;
		migrated = false;
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			try (OutputStream out = Files.newOutputStream(f)) {
				Properties sorted = new Properties() {
					@Override
					public synchronized java.util.Enumeration<Object> keys() {
						return java.util.Collections.enumeration(new java.util.TreeSet<>(super.keySet()));
					}

					@Override
					public java.util.Set<Map.Entry<Object, Object>> entrySet() {
						java.util.Set<Map.Entry<Object, Object>> s = new java.util.TreeSet<>((a, b) -> a.getKey().toString().compareTo(b.getKey().toString()));
						s.addAll(super.entrySet());
						return s;
					}
				};
				sorted.putAll(PROPS);
				sorted.store(out, "Lodestar feature switches: set a key to false to disable that optimization (restart required)");
			}
		} catch (IOException e) {
			System.err.println("[Lodestar] could not write " + f + ": " + e);
		}
	}
}
