package com.dwurdy.lifepath.skill;

import com.dwurdy.lifepath.util.StrictCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-skill progression state owned by a character (GAMEDESIGN §18). An
 * immutable snapshot record — progression INVARIANTS (level within
 * [0, maxLevel], {@code highestLevel} monotone non-decreasing,
 * {@code protectedFloor} within [0, level]) are enforced by
 * {@link SkillService}, which produces clamped copies; the record itself is
 * pure data.
 */
public record SkillProgress(
		double xp,
		int level,
		int highestLevel,
		int protectedFloor,
		Aptitude aptitude,
		long lastMeaningfulUse,
		long lastDecayCheckpoint) {

	public static final Codec<SkillProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			StrictCodecs.optional(Codec.DOUBLE, "xp", 0.0).forGetter(SkillProgress::xp),
			StrictCodecs.optional(Codec.INT, "level", 0).forGetter(SkillProgress::level),
			StrictCodecs.optional(Codec.INT, "highest_level", 0).forGetter(SkillProgress::highestLevel),
			StrictCodecs.optional(Codec.INT, "protected_floor", 0).forGetter(SkillProgress::protectedFloor),
			StrictCodecs.optional(Aptitude.CODEC, "aptitude", Aptitude.B).forGetter(SkillProgress::aptitude),
			StrictCodecs.optional(Codec.LONG, "last_meaningful_use", 0L).forGetter(SkillProgress::lastMeaningfulUse),
			StrictCodecs.optional(Codec.LONG, "last_decay_checkpoint", 0L).forGetter(SkillProgress::lastDecayCheckpoint)
	).apply(instance, SkillProgress::new));

	/**
	 * Back-compatible form: when no checkpoint exists yet, decay is measured
	 * from {@code lastMeaningfulUse} (the lazy-decay window anchors on
	 * {@code max(use, checkpoint)}).
	 */
	public SkillProgress(double xp, int level, int highestLevel, int protectedFloor,
			Aptitude aptitude, long lastMeaningfulUse) {
		this(xp, level, highestLevel, protectedFloor, aptitude, lastMeaningfulUse, lastMeaningfulUse);
	}

	/** Zero-progress record for a skill the character has never practiced. */
	public static SkillProgress fresh(Aptitude aptitude) {
		return new SkillProgress(0.0, 0, 0, 0, aptitude, 0L);
	}
}
