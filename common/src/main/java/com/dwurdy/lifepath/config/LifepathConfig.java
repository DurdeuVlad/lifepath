package com.dwurdy.lifepath.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.ParsingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.dwurdy.lifepath.LifepathMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import com.dwurdy.lifepath.platform.Platform;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Loads and validates the TOML balance/config files under {@code config/lifepath/}.
 *
 * <p>Mechanism: NightConfig {@code TomlParser}/{@code TomlWriter} (a small, dependency-free
 * TOML implementation bundled into the mod jar). One {@link ConfigSpec} is
 * registered per file via {@link #define(ResourceLocation, ConfigSpec)}; the file name
 * is the identifier path plus {@code .toml}.
 *
 * <p>Behaviour contract:
 * <ul>
 *   <li>Missing files/keys are created with spec defaults.</li>
 *   <li>Type mismatches are coerced where lossless (e.g. TOML long to int);
 *       lossy coercions (overflow, truncation, NaN/inf) are rejected.</li>
 *   <li>Values failing validation reset to the default and log a WARN — never fatal.</li>
 *   <li>A fundamentally unparseable file is renamed to {@code <name>.toml.invalid}
 *       and regenerated from defaults; startup continues. A file that fails for
 *       any other reason falls back to spec defaults with an ERROR — one broken
 *       file never aborts {@link #loadAll(Path)}.</li>
 *   <li>{@link #reload()} re-reads every file without a restart. Reads are served
 *       from an immutable snapshot swapped in atomically at the end of a load,
 *       so a failed reload never leaves half-applied values and readers never
 *       observe a torn map.</li>
 * </ul>
 */
public final class LifepathConfig {
	/** The always-present base config file ({@code config/lifepath/general.toml}). */
	public static final ResourceLocation GENERAL = LifepathMod.id("general");
	/** Client-side presentation options (HUD etc.) — generated client.toml. */
	public static final ResourceLocation CLIENT = LifepathMod.id("client");

	private static final Map<ResourceLocation, ConfigSpec> SPECS = new LinkedHashMap<>();
	private static volatile Map<ResourceLocation, Map<String, Object>> VALUES = Map.of();
	private static Path configDir;
	private static volatile boolean hardcore;
	private static volatile int generation;

	/** {@code general.toml} key choosing the rule set; see {@link #resolveProfile}. */
	public static final String PROFILE = "profile";
	/** Bookkeeping key: the profile the files on disk were last written for. */
	static final String PROFILE_APPLIED = "profile_applied";
	public static final String STANDARD = "standard";
	public static final String HARDCORE = "hardcore";

	/** The active profile, and whether its keys must overwrite what is on disk. */
	private record ProfileState(String name, boolean rewrite) {
		boolean hardcore() {
			return HARDCORE.equals(name);
		}
	}

	private LifepathConfig() {
	}

	/** Registers the spec for {@code config/lifepath/<id.path()>.toml}. Call during mod init. */
	public static void define(ResourceLocation fileId, ConfigSpec spec) {
		if (SPECS.put(fileId, spec) != null) {
			throw new IllegalArgumentException("duplicate config file spec: " + fileId);
		}
	}

	/** Loads all defined files from the loader config directory. */
	public static void loadAll() {
		loadAll(defaultDir());
	}

	/** Loads all defined files from {@code dir}. Exposed for tests and the reload lifecycle. */
	public static synchronized void loadAll(Path dir) {
		configDir = dir;
		ProfileState profile = resolveProfile(dir);
		Map<ResourceLocation, Map<String, Object>> snapshot = new HashMap<>();
		for (Map.Entry<ResourceLocation, ConfigSpec> file : SPECS.entrySet()) {
			try {
				snapshot.put(file.getKey(), Map.copyOf(loadFile(dir, file.getKey(), file.getValue(), profile)));
			} catch (Exception e) {
				LifepathMod.LOGGER.error("config file {} failed to load; using defaults", file.getKey(), e);
				snapshot.put(file.getKey(), Map.copyOf(defaultsOf(file.getValue(), profile)));
			}
		}
		VALUES = Map.copyOf(snapshot);
		hardcore = profile.hardcore();
		generation++;
		warnAboutUnknownFiles(dir);
	}

	/** Re-reads all config files from the directory last used by {@link #loadAll}. */
	public static void reload() {
		loadAll(configDir != null ? configDir : defaultDir());
	}

	/** Counts loads: a different number means the values may have changed. */
	public static int generation() {
		return generation;
	}

	/** Every declared file, in declaration order. */
	public static Map<ResourceLocation, ConfigSpec> specs() {
		return Collections.unmodifiableMap(SPECS);
	}

	/** The value {@code key} has when nobody changed it, under the active profile. */
	public static Object defaultOf(ConfigSpec.Entry entry) {
		return entry.defaultFor(hardcore);
	}

	/** The loaded values of one file, including keys only its suffix declares. */
	public static Map<String, Object> values(ResourceLocation fileId) {
		return VALUES.getOrDefault(fileId, Map.of());
	}

	/**
	 * Changes one value in its file, keeping comments and all other lines, and
	 * loads the files again.
	 *
	 * @param value the new value, or null for the default
	 * @return what stopped the change, or null when it is saved
	 */
	public static synchronized @Nullable String update(ResourceLocation fileId, String key,
			@Nullable Object value) {
		ConfigSpec spec = SPECS.get(fileId);
		ConfigSpec.Entry entry = spec == null ? null : spec.entry(key);
		if (entry == null || entry.internal() || configDir == null) {
			return "unknown setting " + fileId.getPath() + "." + key;
		}
		Object wanted = value == null ? defaultOf(entry) : coerce(value, entry.defaultValue());
		if (!isValid(wanted, entry)) {
			return "allowed: " + entry.allowed();
		}
		Map<String, Object> together = new HashMap<>(values(fileId));
		together.put(key, wanted);
		String problem = spec.problem(together);
		if (problem != null) {
			return problem;
		}
		Path path = configDir.resolve(fileId.getPath() + ".toml");
		CommentedConfig cfg = emptyConfig();
		if (Files.exists(path)) {
			try {
				cfg = read(path);
			} catch (ParsingException | IOException e) {
				return path.getFileName() + " can't be read, fix it first: " + e.getMessage();
			}
		}
		if (value == null && spec.inFamily(key)) {
			cfg.remove(key);
		} else {
			cfg.set(key, wanted);
		}
		try {
			write(cfg, path);
		} catch (Exception e) {
			LifepathMod.LOGGER.error("failed to write config {}", path, e);
			return path.getFileName() + " can't be written: " + e.getMessage();
		}
		reload();
		return null;
	}

	/** Keeps lines in the order they were added; NightConfig's default shuffles them. */
	private static CommentedConfig emptyConfig() {
		return CommentedConfig.of(LinkedHashMap::new, TomlFormat.instance());
	}

	private static CommentedConfig read(Path path) throws IOException {
		CommentedConfig cfg = emptyConfig();
		try (var reader = Files.newBufferedReader(path)) {
			new TomlParser().parse(reader, cfg, ParsingMode.REPLACE);
		}
		return cfg;
	}

	/** Through a second file, so a full disk or a crash never leaves half a config. */
	private static void write(CommentedConfig cfg, Path path) throws IOException {
		Path part = path.resolveSibling(path.getFileName() + ".part");
		try (var writer = Files.newBufferedWriter(part)) {
			new TomlWriter().write(cfg, writer);
		}
		Files.move(part, path, StandardCopyOption.REPLACE_EXISTING);
	}

	public static boolean isLoaded(ResourceLocation fileId) {
		return VALUES.containsKey(fileId);
	}

	/**
	 * Returns the validated value for {@code key} in {@code file}.
	 *
	 * @throws IllegalStateException    if the file's spec was never loaded
	 * @throws IllegalArgumentException if the key is not in the file's spec
	 */
	@SuppressWarnings("unchecked")
	public static <T> T get(ResourceLocation fileId, String key) {
		Map<String, Object> file = VALUES.get(fileId);
		if (file == null) {
			throw new IllegalStateException("config file not loaded: " + fileId);
		}
		if (!file.containsKey(key)) {
			throw new IllegalArgumentException("unknown config key '" + key + "' in " + fileId);
		}
		return (T) file.get(key);
	}

	/**
	 * {@link #get} that never throws: returns {@code fallback} when the file
	 * isn't loaded or the key is absent. For optional/best-effort reads where a
	 * missing key must degrade gracefully rather than crash the caller.
	 */
	@SuppressWarnings("unchecked")
	public static <T> T getOrDefault(ResourceLocation fileId, String key, T fallback) {
		Map<String, Object> file = VALUES.get(fileId);
		if (file == null || !file.containsKey(key)) {
			return fallback;
		}
		Object value = file.get(key);
		// Erased casts can't throw here — narrow explicitly so a wrong-typed
		// stored value really does fall back instead of CCE-ing at the caller.
		// Lists come in many classes, the numbers and texts in one each.
		return fallback == null || fallback.getClass().isInstance(value)
				|| fallback instanceof List && value instanceof List
				? (T) value : fallback;
	}

	public static boolean getBoolean(ResourceLocation fileId, String key) {
		return get(fileId, key);
	}

	public static int getInt(ResourceLocation fileId, String key) {
		return ((Number) get(fileId, key)).intValue();
	}

	public static double getDouble(ResourceLocation fileId, String key) {
		return ((Number) get(fileId, key)).doubleValue();
	}

	public static String getString(ResourceLocation fileId, String key) {
		return get(fileId, key);
	}

	/**
	 * Decides which rule set the files are for.
	 * <ul>
	 *   <li>No {@code general.toml}: a new install, so {@code standard}.</li>
	 *   <li>{@code general.toml} without a {@code profile} key: written by a
	 *       version before profiles existed (1.1.x). Those rules are today's
	 *       {@code hardcore}, so an update never changes a running world.</li>
	 *   <li>{@code profile} differs from {@code profile_applied}: the owner
	 *       switched it, so every profile-dependent key is rewritten.</li>
	 * </ul>
	 */
	private static ProfileState resolveProfile(Path dir) {
		ConfigSpec general = SPECS.get(GENERAL);
		Path path = dir.resolve(GENERAL.getPath() + ".toml");
		if (general == null || !general.contains(PROFILE) || !Files.exists(path)) {
			return new ProfileState(STANDARD, false);
		}
		CommentedConfig cfg;
		try {
			cfg = read(path);
		} catch (ParsingException | IOException e) {
			// loadFile quarantines and reports it; the other files keep their values.
			return new ProfileState(STANDARD, false);
		}
		Object wanted = cfg.get(PROFILE);
		Object applied = cfg.get(PROFILE_APPLIED);
		if (wanted == null) {
			LifepathMod.LOGGER.info("config from an older version found; keeping its rules as"
					+ " profile = \"{}\". Set profile = \"{}\" in {} for the pack-friendly rules.",
					HARDCORE, STANDARD, path.getFileName());
			return new ProfileState(HARDCORE, false);
		}
		if (!isProfile(wanted)) {
			String kept = isProfile(applied) ? (String) applied : STANDARD;
			LifepathMod.LOGGER.warn("config {}: unknown profile '{}', keeping '{}'",
					path.getFileName(), wanted, kept);
			return new ProfileState(kept, false);
		}
		return new ProfileState((String) wanted, isProfile(applied) && !wanted.equals(applied));
	}

	public static boolean isProfile(Object value) {
		return STANDARD.equals(value) || HARDCORE.equals(value);
	}

	private static Map<String, Object> loadFile(Path dir, ResourceLocation fileId, ConfigSpec spec,
			ProfileState profile) {
		Path path = dir.resolve(fileId.getPath() + ".toml");
		try {
			Files.createDirectories(path.getParent());
		} catch (IOException e) {
			LifepathMod.LOGGER.error("cannot create config dir {}", path.getParent(), e);
			return defaultsOf(spec, profile);
		}

		CommentedConfig cfg = emptyConfig();
		if (Files.exists(path)) {
			try {
				cfg = read(path);
			} catch (ParsingException | IOException e) {
				LifepathMod.LOGGER.warn("config {} is malformed ({}); moving it aside and regenerating defaults",
						path.getFileName(), e.getMessage());
				quarantine(path);
				cfg = emptyConfig();
			}
		}

		Map<String, Object> values = new HashMap<>();
		boolean dirty = false;
		for (ConfigSpec.Entry entry : spec.entries()) {
			Object fallback = entry.defaultFor(profile.hardcore());
			boolean forced = profile.rewrite() && entry.profiled();
			if (fileId.equals(GENERAL) && (entry.key().equals(PROFILE)
					|| entry.key().equals(PROFILE_APPLIED))) {
				fallback = profile.name();
				forced = true;
			}
			Object raw = cfg.get(entry.key());
			Object value;
			if (raw == null || forced && !fallback.equals(raw)) {
				value = fallback;
				cfg.set(entry.key(), value);
				dirty = true;
			} else {
				value = coerce(raw, entry.defaultValue());
				if (!isValid(value, entry)) {
					LifepathMod.LOGGER.warn("config {}: key '{}' has invalid value {}, resetting to {}",
							path.getFileName(), entry.key(), raw, fallback);
					value = fallback;
					cfg.set(entry.key(), value);
					dirty = true;
				}
			}
			if (entry.comment() != null && cfg.getComment(entry.key()) == null) {
				cfg.setComment(entry.key(), entry.fileComment());
				dirty = true;
			}
			values.put(entry.key(), value);
		}
		for (var line : cfg.entrySet()) {
			if (!spec.inFamily(line.getKey())) {
				continue;
			}
			ConfigSpec.Entry entry = spec.entry(line.getKey());
			Object value = coerce(line.getValue(), entry.defaultValue());
			if (isValid(value, entry)) {
				values.put(line.getKey(), value);
			} else {
				LifepathMod.LOGGER.warn("config {}: ignoring '{}', value {} is not allowed ({})",
						path.getFileName(), line.getKey(), (Object) line.getValue(), entry.allowed());
			}
		}
		String problem = spec.problem(values);
		if (problem != null) {
			LifepathMod.LOGGER.warn("config {}: {}", path.getFileName(), problem);
		}
		for (String unknown : unknownKeys(cfg, spec)) {
			LifepathMod.LOGGER.warn("config {}: ignoring unknown key '{}'", path.getFileName(), unknown);
		}
		if (dirty) {
			try {
				write(cfg, path);
			} catch (Exception e) {
				LifepathMod.LOGGER.error("failed to write config {}", path, e);
			}
		}
		return values;
	}

	private static boolean isValid(Object coerced, ConfigSpec.Entry entry) {
		return coerced != null && typeMatches(coerced, entry.defaultValue())
				&& entry.validator().test(coerced);
	}

	/**
	 * Category-level type check: NightConfig returns implementation types
	 * (ArrayList, Config), so spec defaults match by interface, not concrete class.
	 */
	private static boolean typeMatches(Object value, Object defaultValue) {
		if (defaultValue.getClass().isInstance(value)) {
			return true;
		}
		if (defaultValue instanceof Number && value instanceof Number) return true;
		if (defaultValue instanceof List && value instanceof List) return true;
		return defaultValue instanceof Map && value instanceof Map;
	}

	/**
	 * NightConfig types differ from authored defaults (TOML ints arrive as Long,
	 * floats as Double). Coercion is only allowed when lossless — overflow,
	 * truncation and NaN/inf yield {@code null}, which fails validation and
	 * falls back to the default with a WARN.
	 */
	private static Object coerce(Object raw, Object defaultValue) {
		if (defaultValue.getClass().isInstance(raw)) {
			return raw;
		}
		if (!(raw instanceof Number number)) {
			return raw;
		}
		if (number instanceof Double d && !Double.isFinite(d)) return null;
		if (number instanceof Float f && !Float.isFinite(f)) return null;
		double asDouble = number.doubleValue();
		if (defaultValue instanceof Integer) {
			return isWholeWithin(asDouble, Integer.MIN_VALUE, Integer.MAX_VALUE) ? number.intValue() : null;
		}
		if (defaultValue instanceof Long) {
			return asDouble == Math.rint(asDouble) ? number.longValue() : null;
		}
		if (defaultValue instanceof Double) return asDouble;
		if (defaultValue instanceof Float) return number.floatValue();
		if (defaultValue instanceof Short) {
			return isWholeWithin(asDouble, Short.MIN_VALUE, Short.MAX_VALUE) ? number.shortValue() : null;
		}
		if (defaultValue instanceof Byte) {
			return isWholeWithin(asDouble, Byte.MIN_VALUE, Byte.MAX_VALUE) ? number.byteValue() : null;
		}
		return raw;
	}

	private static boolean isWholeWithin(double value, double min, double max) {
		return value == Math.rint(value) && value >= min && value <= max;
	}

	private static List<String> unknownKeys(CommentedConfig cfg, ConfigSpec spec) {
		List<String> unknown = new ArrayList<>();
		for (var entry : cfg.entrySet()) {
			if (!spec.contains(entry.getKey())) {
				unknown.add(entry.getKey());
			}
		}
		return unknown;
	}

	/** WARNs about {@code .toml} files that have no registered spec — usually a typo'd filename. */
	private static void warnAboutUnknownFiles(Path dir) {
		try (Stream<Path> files = Files.list(dir)) {
			files.filter(Files::isRegularFile)
					.map(f -> f.getFileName().toString())
					.filter(name -> name.endsWith(".toml"))
					.filter(name -> SPECS.keySet().stream()
							.noneMatch(id -> (id.getPath() + ".toml").equals(name)))
					.forEach(name -> LifepathMod.LOGGER.warn(
							"config file {} has no registered spec; it is ignored", name));
		} catch (IOException ignored) {
			// Listing is best-effort diagnostics only.
		}
	}

	private static Map<String, Object> defaultsOf(ConfigSpec spec, ProfileState profile) {
		Map<String, Object> values = new HashMap<>();
		for (ConfigSpec.Entry entry : spec.entries()) {
			values.put(entry.key(), entry.defaultFor(profile.hardcore()));
		}
		return values;
	}

	private static void quarantine(Path path) {
		try {
			Files.move(path, path.resolveSibling(path.getFileName() + ".invalid"),
					StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LifepathMod.LOGGER.error("failed to quarantine malformed config {}", path, e);
		}
	}

	private static Path defaultDir() {
		return Platform.get().configDir().resolve(LifepathMod.MOD_ID);
	}

	/** Test hook: clears all specs and loaded values. Not for production use. */
	public static void resetForTests() {
		SPECS.clear();
		VALUES = Map.of();
		configDir = null;
		hardcore = false;
	}
}
