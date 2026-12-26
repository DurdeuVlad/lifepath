package com.dwurdy.lifepath.config;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Content the config switches off by id. A definition that is switched off
 * stays loaded: character files drop ids that no longer exist, so removing the
 * definition would erase what players earned. Every place that uses content
 * asks here instead.
 */
public final class ContentToggles {
	/** One kind of content and the list that switches it off. */
	public enum Kind {
		SPECIES(LifepathSettings.SELECTION, "disabled_species",
				() -> LifepathContent.species().all().keySet()),
		SPECIALIZATION(LifepathSettings.SELECTION, "disabled_specializations",
				() -> LifepathContent.specializations().all().keySet()),
		SKILL(LifepathSettings.SKILLS, "disabled_skills",
				() -> LifepathContent.skills().all().keySet()),
		ABILITY(LifepathSettings.ABILITIES, "disabled_abilities",
				() -> LifepathContent.abilities().all().keySet()),
		CONDITION(LifepathSettings.ABILITIES, "disabled_conditions",
				() -> LifepathContent.conditions().all().keySet()),
		ATTUNEMENT(LifepathSettings.ABILITIES, "disabled_attunements",
				() -> LifepathContent.attunements().all().keySet());

		private final ResourceLocation file;
		private final String key;
		private final Supplier<Collection<ResourceLocation>> loaded;

		Kind(ResourceLocation file, String key, Supplier<Collection<ResourceLocation>> loaded) {
			this.file = file;
			this.key = key;
			this.loaded = loaded;
		}

		/** All loaded ids of this kind. */
		public Collection<ResourceLocation> loaded() {
			return loaded.get();
		}

		public ResourceLocation file() {
			return file;
		}

		public String key() {
			return key;
		}

		/** The list as the config has it. */
		public List<?> entries() {
			return LifepathConfig.<List<?>>getOrDefault(file, key, List.of());
		}

		/** The loaded ids that {@code entry} switches off. */
		public List<ResourceLocation> matching(String entry) {
			Pattern pattern = pattern(entry);
			return loaded().stream().filter(id -> pattern.matcher(id.toString()).matches()).toList();
		}

		/** The kind that the list {@code key} in {@code file} is about, or null. */
		public static @Nullable Kind of(ResourceLocation file, String key) {
			for (Kind kind : values()) {
				if (kind.file.equals(file) && kind.key.equals(key)) {
					return kind;
				}
			}
			return null;
		}
	}

	/** Parsed lists plus remembered answers, for one state of the config. */
	private static final class Snapshot {
		private final int generation = LifepathConfig.generation();
		private final Map<Kind, List<Pattern>> patterns = new EnumMap<>(Kind.class);
		private final Map<Kind, Map<ResourceLocation, Boolean>> answers = new EnumMap<>(Kind.class);
		private final Set<ResourceLocation> perksOfDisabledSkills = new HashSet<>();

		private Snapshot() {
			for (Kind kind : Kind.values()) {
				patterns.put(kind, kind.entries().stream()
						.map(entry -> pattern(String.valueOf(entry))).toList());
				answers.put(kind, new ConcurrentHashMap<>());
			}
			if (patterns.get(Kind.SKILL).isEmpty()) {
				return;
			}
			Set<ResourceLocation> stillGranted = new HashSet<>();
			for (SkillDefinition skill : LifepathContent.skills().all().values()) {
				Set<ResourceLocation> target = matches(Kind.SKILL, skill.id())
						? perksOfDisabledSkills : stillGranted;
				skill.milestones().forEach(milestone -> target.addAll(milestone.effectRefs()));
			}
			perksOfDisabledSkills.removeAll(stillGranted);
		}

		private boolean matches(Kind kind, ResourceLocation id) {
			String text = id.toString();
			return patterns.get(kind).stream().anyMatch(p -> p.matcher(text).matches());
		}

		private boolean disabled(Kind kind, ResourceLocation id) {
			if (patterns.get(kind).isEmpty()) {
				return kind == Kind.ABILITY && perksOfDisabledSkills.contains(id);
			}
			return answers.get(kind).computeIfAbsent(id, i -> matches(kind, i)
					|| kind == Kind.ABILITY && perksOfDisabledSkills.contains(i));
		}
	}

	private static volatile @Nullable Snapshot snapshot;

	private ContentToggles() {
	}

	public static boolean disabled(Kind kind, ResourceLocation id) {
		Snapshot now = snapshot;
		if (now == null || now.generation != LifepathConfig.generation()) {
			now = new Snapshot();
			snapshot = now;
		}
		return now.disabled(kind, id);
	}

	/** Forgets remembered answers; call after content was loaded again. */
	public static void contentReloaded() {
		snapshot = null;
	}

	private static Pattern pattern(String entry) {
		String full = entry.equals("*") ? "*:*"
				: entry.contains(":") ? entry : LifepathMod.MOD_ID + ":" + entry;
		return wildcard(full);
	}

	/** An id in which {@code *} stands for anything. */
	static Pattern wildcard(String full) {
		StringBuilder regex = new StringBuilder();
		for (String part : full.split("\\*", -1)) {
			regex.append(regex.isEmpty() ? "" : ".*").append(Pattern.quote(part));
		}
		return Pattern.compile(regex.toString());
	}

	public static boolean speciesEnabled() {
		return LifepathConfig.getOrDefault(LifepathSettings.SELECTION, "species_enabled", true);
	}

	public static boolean specializationsEnabled() {
		return LifepathConfig.getOrDefault(LifepathSettings.SELECTION, "specializations_enabled", true);
	}
}
