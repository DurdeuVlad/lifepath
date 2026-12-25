package com.dwurdy.lifepath.content;

import com.dwurdy.lifepath.util.StrictCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Data definition of a skill — something the character can actually practice
 * (GAMEDESIGN §8/§19). Level curve, XP sources and passive scaling are
 * references into registries owned by later milestones; this record only
 * carries the structure.
 */
public record SkillDefinition(
		ResourceLocation id,
		String displayName,
		String description,
		String improveHint,
		Category category,
		int maxLevel,
		Optional<ResourceLocation> levelCurve,
		List<Milestone> milestones,
		List<ResourceLocation> xpSources,
		Optional<ResourceLocation> passiveScaling,
		Optional<ResourceLocation> icon) {

	/** Back-compatible constructor for call sites predating {@code icon} (M12-1). */
	public SkillDefinition(ResourceLocation id, String displayName, String description,
			String improveHint, Category category, int maxLevel,
			Optional<ResourceLocation> levelCurve, List<Milestone> milestones,
			List<ResourceLocation> xpSources, Optional<ResourceLocation> passiveScaling) {
		this(id, displayName, description, improveHint, category, maxLevel,
				levelCurve, milestones, xpSources, passiveScaling, Optional.empty());
	}

	/** Back-compatible constructor for call sites that don't set UI strings. */
	public SkillDefinition(ResourceLocation id, String displayName, Category category,
			int maxLevel, Optional<ResourceLocation> levelCurve, List<Milestone> milestones,
			List<ResourceLocation> xpSources, Optional<ResourceLocation> passiveScaling) {
		this(id, displayName, "", "", category, maxLevel, levelCurve, milestones,
				xpSources, passiveScaling);
	}

	/** Broad grouping used for UI and balance bucketing. */
	public enum Category {
		GATHERING, CRAFTING, PHYSICAL, KNOWLEDGE;

		public static final Codec<Category> CODEC = Codec.STRING.xmap(
				name -> Category.valueOf(name.toUpperCase(Locale.ROOT)),
				category -> category.name().toLowerCase(Locale.ROOT));
	}

	/** A named level breakpoint: display-text key + references to effects (M4+). */
	public record Milestone(int level, String descriptionKey, List<ResourceLocation> effectRefs) {
		public static final Codec<Milestone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.intRange(1, 10000).fieldOf("level").forGetter(Milestone::level),
				StrictCodecs.optional(Codec.STRING, "description_key", "").forGetter(Milestone::descriptionKey),
				StrictCodecs.optional(ResourceLocation.CODEC.listOf(), "effects", List.of()).forGetter(Milestone::effectRefs)
		).apply(instance, Milestone::new));
	}

	public static SkillDefinition fromFile(ResourceLocation id, SkillDefinitionFile file) {
		return new SkillDefinition(id, file.displayName(), file.description(),
				file.improveHint(), file.category(), file.maxLevel(),
				file.levelCurve(), file.milestones(), file.xpSources(), file.passiveScaling(),
				file.icon().map(raw -> IconRef.resolve("skill", id, raw)));
	}

	/** JSON shape of {@code data/<ns>/skill/<name>.json} (id excluded). */
	public record SkillDefinitionFile(
			String displayName,
			String description,
			String improveHint,
			Category category,
			int maxLevel,
			Optional<ResourceLocation> levelCurve,
			List<Milestone> milestones,
			List<ResourceLocation> xpSources,
			Optional<ResourceLocation> passiveScaling,
			Optional<String> icon) {

		public static final Codec<SkillDefinitionFile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.fieldOf("display_name").forGetter(SkillDefinitionFile::displayName),
				StrictCodecs.optional(Codec.STRING, "description", "").forGetter(SkillDefinitionFile::description),
				StrictCodecs.optional(Codec.STRING, "improve_hint", "").forGetter(SkillDefinitionFile::improveHint),
				Category.CODEC.fieldOf("category").forGetter(SkillDefinitionFile::category),
				StrictCodecs.optional(Codec.intRange(1, 10000), "max_level", 100).forGetter(SkillDefinitionFile::maxLevel),
				StrictCodecs.optional(ResourceLocation.CODEC, "level_curve").forGetter(SkillDefinitionFile::levelCurve),
				StrictCodecs.optional(Milestone.CODEC.listOf(), "milestones", List.of()).forGetter(SkillDefinitionFile::milestones),
				StrictCodecs.optional(ResourceLocation.CODEC.listOf(), "xp_sources", List.of()).forGetter(SkillDefinitionFile::xpSources),
				StrictCodecs.optional(ResourceLocation.CODEC, "passive_scaling").forGetter(SkillDefinitionFile::passiveScaling),
				StrictCodecs.optional(Codec.STRING, "icon").forGetter(SkillDefinitionFile::icon)
		).apply(instance, SkillDefinitionFile::new));
	}
}
