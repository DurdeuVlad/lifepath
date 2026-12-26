package com.dwurdy.lifepath.config;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

/**
 * Declares the expected keys, defaults, validators and comments for one
 * TOML config file under {@code config/lifepath/}. Pure schema: it knows
 * nothing about file IO, which lives in {@link LifepathConfig}.
 *
 * <p>Engine rule: balance values live here, never as constants in engine code.
 */
public final class ConfigSpec {
	private static final Pattern ID_PATTERN = Pattern.compile("([a-z0-9_.*-]+:)?[a-z0-9_./*-]+");

	private final Map<String, Entry> entries;
	private final @Nullable Family family;
	private final Function<Map<String, Object>, String> check;

	private ConfigSpec(Map<String, Entry> entries, @Nullable Family family,
			Function<Map<String, Object>, String> check) {
		this.entries = Collections.unmodifiableMap(entries);
		this.family = family;
		this.check = check;
	}

	public static Builder builder() {
		return new Builder();
	}

	/**
	 * One declared config key. Validator runs on the coerced value.
	 * {@code hardcoreValue} is the key's value under the {@code hardcore}
	 * profile, or null when the key does not depend on the profile.
	 * {@code allowed} says in words what the validator accepts, and
	 * {@code options} lists the values when there are only a few.
	 */
	public record Entry(String key, Object defaultValue, Predicate<Object> validator, String comment,
			@Nullable Object hardcoreValue, String allowed, List<String> options, boolean internal) {
		public Entry {
			Objects.requireNonNull(key, "key");
			Objects.requireNonNull(defaultValue, "defaultValue");
			Objects.requireNonNull(validator, "validator");
		}

		/** Whether switching {@code general.toml profile} rewrites this key. */
		public boolean profiled() {
			return hardcoreValue != null;
		}

		/** The value a missing or invalid key gets under the active profile. */
		public Object defaultFor(boolean hardcore) {
			return hardcore && hardcoreValue != null ? hardcoreValue : defaultValue;
		}

		/** The comment written into the file: what it does, default, allowed values. */
		public String fileComment() {
			if (internal) {
				return " " + comment;
			}
			return " " + comment + "\n Default: " + show(defaultValue)
					+ (profiled() ? " (hardcore: " + show(hardcoreValue) + ")" : "")
					+ ". Allowed: " + allowed + ".";
		}
	}

	/** Keys that share a suffix and are not known in advance, such as one per skill. */
	private record Family(String suffix, Entry template) {
	}

	/** A value the way the file and the commands show it. */
	public static String show(Object value) {
		if (value instanceof List<?> list) {
			return list.isEmpty() ? "[]" : "[" + String.join(", ",
					list.stream().map(String::valueOf).toList()) + "]";
		}
		return String.valueOf(value);
	}

	public Collection<Entry> entries() {
		return entries.values();
	}

	public boolean contains(String key) {
		return entry(key) != null;
	}

	/** The declaration of {@code key}, also when only its suffix is declared. */
	public @Nullable Entry entry(String key) {
		Entry entry = entries.get(key);
		if (entry != null || !inFamily(key)) {
			return entry;
		}
		Entry t = family.template();
		return new Entry(key, t.defaultValue(), t.validator(), t.comment(), null,
				t.allowed(), t.options(), false);
	}

	/** Whether {@code key} is accepted only because of its suffix. */
	public boolean inFamily(String key) {
		return family != null && !entries.containsKey(key)
				&& key.length() > family.suffix().length() && key.endsWith(family.suffix());
	}

	/** What is wrong with these values taken together, or null. */
	public @Nullable String problem(Map<String, Object> values) {
		return check.apply(values);
	}

	public static final class Builder {
		private final Map<String, Entry> entries = new LinkedHashMap<>();
		private Family family;
		private Function<Map<String, Object>, String> check = values -> null;

		/** Declares a key that accepts any value of the default's type. */
		public <T> Builder define(String key, T defaultValue, String comment) {
			return define(key, defaultValue, value -> true, comment);
		}

		/**
		 * Declares a validated key. Values failing validation fall back to the default with a WARN.
		 * Keys may not contain '.', which TOML would parse as a nested-table path.
		 */
		public <T> Builder define(String key, T defaultValue, Predicate<? super T> validator, String comment) {
			return define(key, defaultValue, validator, typeName(defaultValue), comment);
		}

		/** {@link #define(String, Object, Predicate, String)} with the rule in words. */
		public <T> Builder define(String key, T defaultValue, Predicate<? super T> validator,
				String allowed, String comment) {
			return add(key, defaultValue, null, validator, allowed, List.of(), comment, false);
		}

		/** Declares a number from {@code min} to {@code max}, both included. */
		public <T extends Number> Builder defineRange(String key, T defaultValue,
				double min, double max, String comment) {
			return add(key, defaultValue, null, within(min, max),
					range(defaultValue, min, max), List.of(), comment, false);
		}

		/** Declares a word out of {@code options}. */
		public Builder defineChoice(String key, String defaultValue, List<String> options,
				String comment) {
			return add(key, defaultValue, null, options::contains,
					String.join(", ", options), options, comment, false);
		}

		/** Declares a list of texts. {@code entryRule} is the rule for one entry in words. */
		public Builder defineList(String key, List<String> defaultValue,
				Predicate<String> entryValid, String entryRule, String comment) {
			return add(key, defaultValue, null, value -> value.stream().allMatch(
					entry -> ((Object) entry) instanceof String text && entryValid.test(text)),
					"a list of " + entryRule, List.of(), comment, false);
		}

		/** Declares a list of content ids with {@code *} as a wildcard, empty by default. */
		public Builder defineIds(String key, String comment) {
			return defineList(key, List.of(), text -> ID_PATTERN.matcher(text).matches(),
					"ids", comment);
		}

		/** Declares bookkeeping that commands neither show nor change. */
		public <T> Builder defineInternal(String key, T defaultValue, String comment) {
			return add(key, defaultValue, null, value -> true, "", List.of(), comment, true);
		}

		/** Declares a key whose default depends on {@code general.toml profile}. */
		public <T> Builder defineProfiled(String key, T standard, T hardcore, String comment) {
			Objects.requireNonNull(hardcore, "hardcore");
			return add(key, standard, hardcore, value -> true, typeName(standard), List.of(),
					comment, false);
		}

		/** {@link #defineRange} with a default that depends on the profile. */
		public <T extends Number> Builder defineProfiledRange(String key, T standard, T hardcore,
				double min, double max, String comment) {
			return add(key, standard, hardcore, within(min, max), range(standard, min, max),
					List.of(), comment, false);
		}

		/** {@link #defineChoice} with a default that depends on the profile. */
		public Builder defineProfiledChoice(String key, String standard, String hardcore,
				List<String> options, String comment) {
			return add(key, standard, hardcore, options::contains, String.join(", ", options),
					options, comment, false);
		}

		/** Also accepts any number key that ends in {@code suffix}. One family per file. */
		public Builder defineFamily(String suffix, double defaultValue, double min, double max,
				String comment) {
			family = new Family(suffix, new Entry(suffix, defaultValue,
					value -> within(min, max).test((Number) value), comment, null,
					range(defaultValue, min, max), List.of(), false));
			return this;
		}

		/** A rule over several keys: returns what is wrong, or null. */
		public Builder check(Function<Map<String, Object>, String> rule) {
			check = rule;
			return this;
		}

		private static Predicate<Number> within(double min, double max) {
			return value -> value.doubleValue() >= min && value.doubleValue() <= max;
		}

		private static String range(Number defaultValue, double min, double max) {
			String kind = defaultValue instanceof Integer ? "whole number " : "";
			return kind + (max == Integer.MAX_VALUE ? number(min) + " or more"
					: min == max ? "only " + number(min) : number(min) + " to " + number(max));
		}

		private static String number(double value) {
			return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
		}

		private static String typeName(Object value) {
			return value instanceof Boolean ? "true, false"
					: value instanceof Number ? "a number" : "text";
		}

		@SuppressWarnings("unchecked")
		private <T> Builder add(String key, T defaultValue, @Nullable T hardcoreValue,
				Predicate<? super T> validator, String allowed, List<String> options,
				String comment, boolean internal) {
			Objects.requireNonNull(defaultValue, "defaultValue");
			if (key.contains(".")) {
				throw new IllegalArgumentException("config key must not contain '.': " + key);
			}
			List<String> values = defaultValue instanceof Boolean ? List.of("true", "false") : options;
			if (entries.put(key, new Entry(key, defaultValue, value -> validator.test((T) value), comment,
					hardcoreValue, allowed, values, internal)) != null) {
				throw new IllegalArgumentException("duplicate config key: " + key);
			}
			return this;
		}

		public ConfigSpec build() {
			return new ConfigSpec(new LinkedHashMap<>(entries), family, check);
		}
	}
}
