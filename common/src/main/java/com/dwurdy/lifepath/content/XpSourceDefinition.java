package com.dwurdy.lifepath.content;

import com.dwurdy.lifepath.util.StrictCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * Data-defined mapping from an {@code ActivityEvent} to an XP award
 * (TIMELINE §5, M2-3). The XP service never sees raw gameplay — source files
 * turn normalized events into awards:
 *
 * <pre>{@code
 * {
 *   "activity": "lifepath:mining",
 *   "skill": "lifepath:mining",
 *   "player_caused_only": true,
 *   "base_xp": 0.5,
 *   "per_subject": { "minecraft:diamond_ore": 4.0 },
 *   "required_tags": [],
 *   "excluded_subjects": []
 * }
 * }</pre>
 *
 * <p>Matching: event {@code type} must equal {@code activity}; when
 * {@code playerCausedOnly} the event's cause must be {@code PLAYER};
 * {@code requiredTags} must all be present on the event; an
 * {@code excludedSubjects} hit vetoes the award. Amount = per-subject
 * override else {@code baseXp}; {@code <= 0} means no award.
 */
public record XpSourceDefinition(
		ResourceLocation id,
		ResourceLocation activity,
		ResourceLocation skill,
		boolean playerCausedOnly,
		double baseXp,
		Map<ResourceLocation, Double> perSubject,
		Map<ResourceLocation, Double> perTag,
		Map<ResourceLocation, Double> subjectMultipliers,
		Set<ResourceLocation> requiredTags,
		Set<ResourceLocation> excludedSubjects,
		List<ConditionalBonus> conditionalBonuses) {

	public static XpSourceDefinition fromFile(ResourceLocation id, XpSourceFile file) {
		return new XpSourceDefinition(id, file.activity(), file.skill(),
				file.playerCausedOnly(), file.baseXp(),
				Map.copyOf(file.perSubject()), new java.util.LinkedHashMap<>(file.perTag()),
				Map.copyOf(file.subjectMultipliers()),
				Set.copyOf(file.requiredTags()), Set.copyOf(file.excludedSubjects()),
				List.copyOf(file.conditionalBonuses()));
	}

	/** Whether this source matches the event (type, cause, tags, exclusions). */
	public boolean matches(com.dwurdy.lifepath.event.ActivityEvent event) {
		if (!activity.equals(event.type())) {
			return false;
		}
		if (playerCausedOnly && event.cause() != com.dwurdy.lifepath.event.ActivityEvent.Cause.PLAYER) {
			return false;
		}
		if (excludedSubjects.contains(event.sourceId())) {
			return false;
		}
		return event.tags().containsAll(requiredTags);
	}

	/**
	 * Award resolution: exact {@code per_subject} override first, then the
	 * first {@code per_tag} entry (file order) matching an event tag, then
	 * {@code baseXp}. {@code specific} is false when only the base applied —
	 * the {@code unmapped_sources_award_xp} config gate keys off that. The
	 * last two are multiplied by the {@code subject_multipliers} entry of the
	 * subject, so what a splash potion holds and that it is one both count.
	 */
	public record Resolved(double amount, boolean specific) {
	}

	public Resolved resolve(ResourceLocation sourceId, java.util.Set<ResourceLocation> eventTags) {
		Double exact = perSubject.get(sourceId);
		if (exact != null) {
			return new Resolved(exact, true);
		}
		Double multiplier = subjectMultipliers.get(sourceId);
		double factor = multiplier == null ? 1.0 : multiplier;
		for (Map.Entry<ResourceLocation, Double> e : perTag.entrySet()) {
			if (eventTags.contains(e.getKey())) {
				return new Resolved(e.getValue() * factor, true);
			}
		}
		return new Resolved(baseXp * factor, multiplier != null);
	}

	/** The unmodified XP amount for {@code sourceId} with no tag context (kept for simple callers/tests). */
	public double amountFor(ResourceLocation sourceId) {
		return perSubject.getOrDefault(sourceId, baseXp);
	}

	/**
	 * A player-state-gated XP multiplier applied to the resolved amount when
	 * the event carries {@code tag} and {@code when} (an ability condition
	 * node — {@code player_faction}, {@code has_condition}, …) holds. First
	 * matching bonus wins; a throwing/unknown condition fails closed.
	 * Datapack authors get species/faction-scoped material bonuses (e.g.
	 * vampires forge steel better) without Java.
	 */
	public record ConditionalBonus(ResourceLocation tag,
			AbilityDefinition.SpecNode when, double multiplier) {
		public static final Codec<ConditionalBonus> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ResourceLocation.CODEC.fieldOf("tag").forGetter(ConditionalBonus::tag),
				AbilityDefinition.SpecNode.CODEC.fieldOf("when").forGetter(ConditionalBonus::when),
				StrictCodecs.optional(Codec.doubleRange(0.0, 1e15), "multiplier", 1.0)
						.forGetter(ConditionalBonus::multiplier)
		).apply(instance, ConditionalBonus::new));
	}

	public record XpSourceFile(
			ResourceLocation activity,
			ResourceLocation skill,
			boolean playerCausedOnly,
			double baseXp,
			Map<ResourceLocation, Double> perSubject,
			Map<ResourceLocation, Double> perTag,
			Map<ResourceLocation, Double> subjectMultipliers,
			List<ResourceLocation> requiredTags,
			List<ResourceLocation> excludedSubjects,
			List<ConditionalBonus> conditionalBonuses) {

		public static final Codec<XpSourceFile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ResourceLocation.CODEC.fieldOf("activity").forGetter(XpSourceFile::activity),
				ResourceLocation.CODEC.fieldOf("skill").forGetter(XpSourceFile::skill),
				StrictCodecs.optional(Codec.BOOL, "player_caused_only", false).forGetter(XpSourceFile::playerCausedOnly),
				StrictCodecs.optional(Codec.doubleRange(0.0, 1e15), "base_xp", 0.0).forGetter(XpSourceFile::baseXp),
				StrictCodecs.optional(Codec.unboundedMap(ResourceLocation.CODEC, Codec.doubleRange(0.0, 1e15)), "per_subject", Map.of()).forGetter(XpSourceFile::perSubject),
				StrictCodecs.optional(Codec.unboundedMap(ResourceLocation.CODEC, Codec.doubleRange(0.0, 1e15)), "per_tag", Map.of()).forGetter(XpSourceFile::perTag),
				StrictCodecs.optional(Codec.unboundedMap(ResourceLocation.CODEC, Codec.doubleRange(0.0, 1e15)), "subject_multipliers", Map.of())
						.forGetter(XpSourceFile::subjectMultipliers),
				StrictCodecs.optional(ResourceLocation.CODEC.listOf(), "required_tags", List.of())
						.forGetter(XpSourceFile::requiredTags),
				StrictCodecs.optional(ResourceLocation.CODEC.listOf(), "excluded_subjects", List.of())
						.forGetter(XpSourceFile::excludedSubjects),
				StrictCodecs.optional(ConditionalBonus.CODEC.listOf(), "conditional_bonuses", List.of())
						.forGetter(XpSourceFile::conditionalBonuses)
		).apply(instance, XpSourceFile::new));
	}
}
