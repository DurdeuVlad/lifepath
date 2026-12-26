package com.dwurdy.lifepath.specialization;

import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.config.ContentToggles;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.content.SpecializationDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.skill.Aptitude;
import com.dwurdy.lifepath.skill.LevelCurves;
import com.dwurdy.lifepath.skill.SkillProgress;
import com.dwurdy.lifepath.skill.SkillService;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Specialization application + effective-value lookups (M3-2).
 *
 * <p>{@link #apply} writes the selection onto the character model:
 * <ul>
 *   <li>{@code specializationId} set;</li>
 *   <li>{@code starting_skills} levels applied only RAISED — re-selection or
 *       admin {@code /lifepath specialization set} on a progressed character
 *       never lowers an existing level;</li>
 *   <li>{@code aptitudes} override the recorded grade on the skill record;</li>
 *   <li>{@code protected_floors} set the per-skill protected floor.</li>
 * </ul>
 * XP/decay effects are READ at use time — {@code xpModifierFor} feeds the XP
 * modifier pipeline; {@code decayResistanceFor} is the M3-3 seam. Both are
 * pure lookups keyed off the model's specialization id, so a reload-time
 * definition change or removal degrades gracefully.
 */
public final class SpecializationService {
	private SpecializationService() {
	}

	public enum ApplyResult { APPLIED, UNKNOWN_SPEC }

	/** The definition of a specialization in effect: null for none, unknown or switched off. */
	public static @Nullable SpecializationDefinition definition(@Nullable ResourceLocation specId) {
		return specId == null || !ContentToggles.specializationsEnabled() ? null
				: LifepathContent.specializations().get(specId);
	}

	/** Applies the specialization onto {@code data}. Never lowers levels. */
	public static ApplyResult apply(PlayerCharacterData data, ResourceLocation specId) {
		SpecializationDefinition def = LifepathContent.specializations().get(specId);
		if (def == null) {
			return ApplyResult.UNKNOWN_SPEC;
		}
		data.setSpecializationId(specId);

		long now = System.currentTimeMillis();
		for (Map.Entry<ResourceLocation, Integer> e : def.startingSkills().entrySet()) {
			SkillProgress cur = SkillService.ensureProgress(data, e.getKey());
			if (cur == null) {
				continue;
			}
			int target = Math.min(e.getValue(), SkillService.maxLevel(e.getKey()));
			if (cur.level() < target) {
				// Grant LEVELS + the xp backing them: without xp snapped to the
				// threshold, the next award recomputes level from xp and the
				// grant silently evaporates (caught by review).
				double xp = Math.max(cur.xp(),
						LevelCurves.xpForLevel(
								SkillService.definition(e.getKey())
										.flatMap(SkillDefinition::levelCurve)
										.orElse(LevelCurves.DEFAULT_ID),
								target));
				data.setSkillProgress(e.getKey(), SkillService.clamped(e.getKey(),
						new SkillProgress(xp, target,
								Math.max(cur.highestLevel(), target), cur.protectedFloor(),
								cur.aptitude(), now, Math.max(now, cur.lastDecayCheckpoint()))));
			}
		}
		raiseGrades(data, def);
		return ApplyResult.APPLIED;
	}

	/**
	 * A player's own change from one specialization to another. Unlike
	 * {@link #apply} it gives no starting levels, and first takes back the
	 * aptitudes and floors of the old one, so changing back and forth never
	 * collects the gifts of every specialization.
	 */
	public static ApplyResult change(PlayerCharacterData data, ResourceLocation specId) {
		SpecializationDefinition next = LifepathContent.specializations().get(specId);
		if (next == null) {
			return ApplyResult.UNKNOWN_SPEC;
		}
		SpecializationDefinition old = data.specializationId() == null ? null
				: LifepathContent.specializations().get(data.specializationId());
		if (old != null) {
			for (ResourceLocation skill : List.copyOf(data.skills().keySet())) {
				SkillProgress cur = data.skill(skill);
				boolean oldGrade = cur.aptitude() == old.aptitudes().get(skill);
				boolean oldFloor = old.protectedFloors().containsKey(skill)
						&& cur.protectedFloor() == old.protectedFloors().get(skill);
				if (oldGrade || oldFloor) {
					data.setSkillProgress(skill, new SkillProgress(cur.xp(), cur.level(),
							cur.highestLevel(), oldFloor ? 0 : cur.protectedFloor(),
							oldGrade ? Aptitude.B : cur.aptitude(),
							cur.lastMeaningfulUse(), cur.lastDecayCheckpoint()));
				}
			}
		}
		data.setSpecializationId(specId);
		raiseGrades(data, next);
		return ApplyResult.APPLIED;
	}

	private static void raiseGrades(PlayerCharacterData data, SpecializationDefinition def) {
		// Aptitude overrides are raise-only like levels — spec switches never
		// downgrade a recorded grade.
		for (Map.Entry<ResourceLocation, Aptitude> e : def.aptitudes().entrySet()) {
			SkillProgress cur = SkillService.ensureProgress(data, e.getKey());
			if (cur != null && e.getValue().ordinal() > cur.aptitude().ordinal()) {
				data.setSkillProgress(e.getKey(), new SkillProgress(cur.xp(), cur.level(),
						cur.highestLevel(), cur.protectedFloor(), e.getValue(),
						cur.lastMeaningfulUse(), cur.lastDecayCheckpoint()));
			}
		}
		// Protected floors are stored verbatim (raise-only): a floor above the
		// granted level is a valid decay floor — it simply cannot be undercut.
		for (Map.Entry<ResourceLocation, Integer> e : def.protectedFloors().entrySet()) {
			SkillProgress cur = SkillService.ensureProgress(data, e.getKey());
			if (cur != null && e.getValue() > cur.protectedFloor()) {
				data.setSkillProgress(e.getKey(), new SkillProgress(cur.xp(), cur.level(),
						cur.highestLevel(), e.getValue(), cur.aptitude(),
						cur.lastMeaningfulUse(), cur.lastDecayCheckpoint()));
			}
		}
	}

	/**
	 * XP multiplier contributed by the character's specialization
	 * ({@code xp_modifiers[skillId]}), or 1.0 when unset/absent/unknown.
	 */
	public static double xpModifierFor(@Nullable ResourceLocation specId, ResourceLocation skillId) {
		SpecializationDefinition def = definition(specId);
		if (def == null) {
			return 1.0;
		}
		return def.xpModifiers().getOrDefault(skillId, 1.0);
	}

	/**
	 * Decay resistance fraction [0,1] contributed by the specialization
	 * ({@code decay_modifiers[skillId]}, e.g. 0.30 = 30% less decay).
	 * Consumed by M3-3; exposed now per the issue spec.
	 */
	public static double decayResistanceFor(@Nullable ResourceLocation specId, ResourceLocation skillId) {
		SpecializationDefinition def = definition(specId);
		if (def == null) {
			return 0.0;
		}
		return Math.max(0.0, def.decayModifiers().getOrDefault(skillId, 0.0));
	}

	/**
	 * True when {@code skillId} belongs to the specialization — appears in
	 * any of its skill-keyed tables (starting skills, aptitudes, xp/decay
	 * modifiers, protected floors). Spec skills are exempt from the decay
	 * breadth tax; a {@code null}/unknown spec means nothing is exempt.
	 */
	public static boolean isSpecializationSkill(@Nullable ResourceLocation specId, ResourceLocation skillId) {
		SpecializationDefinition def = definition(specId);
		if (def == null) {
			return false;
		}
		return def.startingSkills().containsKey(skillId)
				|| def.aptitudes().containsKey(skillId)
				|| def.xpModifiers().containsKey(skillId)
				|| def.decayModifiers().containsKey(skillId)
				|| def.protectedFloors().containsKey(skillId);
	}

	/**
	 * True when the specialization claims NO skill-specific tables — a
	 * generalist spec (wanderer) for which every skill is effectively "in
	 * spec". Generalists are exempt from the decay breadth tax: breadth is
	 * their specialization.
	 */
	public static boolean isGeneralist(@Nullable ResourceLocation specId) {
		SpecializationDefinition def = definition(specId);
		return def != null
				&& def.startingSkills().isEmpty() && def.aptitudes().isEmpty()
				&& def.xpModifiers().isEmpty() && def.decayModifiers().isEmpty()
				&& def.protectedFloors().isEmpty();
	}
}
