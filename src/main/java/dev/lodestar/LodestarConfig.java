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
	/**
	 * Features that are off unless the user turns them on. The .zr region format makes saves unreadable by vanilla
	 * until they are converted back, so a player who removes the mod without reading the warning would see their
	 * terrain regenerated: since 1.0 it is opt-in. Existing configs already list the key explicitly and keep their value.
	 */
	private static final java.util.Set<String> DEFAULT_OFF = java.util.Set.of("world.region_format");
	/**
	 * Features that rewrite the same vanilla code as another mod. When that mod is installed Lodestar steps aside for
	 * these (the other mod does the same job), so the two load together. Found by loading each mod with Lodestar
	 * (conflicts.sh / yield.sh) until no mixin fails.
	 */
	private static final Map<String, java.util.Set<String>> YIELD = Map.of(
		"lithium", java.util.Set.of("world.random_tick", "world.entity_lookup", "ai.brain", "ai.gate_behavior", "ai.pathtype"));
	private static final Map<String, String> YIELDED = new TreeMap<>();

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
		boolean on = v == null ? defaultOf(feature) : Boolean.parseBoolean(v.trim());
		SEEN.put(feature, on);
		if (on && !ALL_OFF) {
			String other = yieldTarget(feature);
			if (other != null) {
				YIELDED.put(feature, other);
				return false;
			}
		}
		return on && !ALL_OFF;
	}

	public static boolean allOff() {
		return ALL_OFF;
	}

	private static String yieldTarget(String feature) {
		for (Map.Entry<String, java.util.Set<String>> e : YIELD.entrySet()) {
			if (e.getValue().contains(feature) && FabricLoader.getInstance().isModLoaded(e.getKey())) {
				return FabricLoader.getInstance().getModContainer(e.getKey()).map(c -> c.getMetadata().getName()).orElse(e.getKey());
			}
		}
		return null;
	}

	/** The name of the installed mod this feature stepped aside for, or null. */
	public static synchronized String yieldedTo(String feature) {
		return YIELDED.get(feature);
	}

	public static boolean defaultOf(String feature) {
		return !DEFAULT_OFF.contains(feature);
	}

	/** Every feature key the mixin plugin asked about, with the value it was loaded with (true = enabled). */
	public static synchronized Map<String, Boolean> features() {
		return new TreeMap<>(SEEN);
	}

	/** The value currently stored for a feature (what the next launch will use). */
	public static synchronized boolean stored(String feature) {
		load();
		String v = PROPS.getProperty(feature);
		return v == null ? defaultOf(feature) : Boolean.parseBoolean(v.trim());
	}

	/** Stores a new value; mixins are applied at startup, so it takes effect on the next launch. */
	public static synchronized void set(String feature, boolean on) {
		load();
		PROPS.setProperty(feature, Boolean.toString(on));
		migrated = true; // forces save() to write
		save();
	}

	/** Comma-separated disabled features, for crash reports. */
	public static synchronized String describeDisabled() {
		if (ALL_OFF) return "ALL (lodestar.allOff)";
		StringBuilder b = new StringBuilder();
		for (Map.Entry<String, Boolean> e : SEEN.entrySet()) {
			if (!e.getValue()) b.append(b.isEmpty() ? "" : ", ").append(e.getKey());
		}
		for (Map.Entry<String, String> e : YIELDED.entrySet()) {
			b.append(b.isEmpty() ? "" : ", ").append(e.getKey()).append(" (yields to ").append(e.getValue()).append(')');
		}
		return b.isEmpty() ? "none" : b.toString();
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
