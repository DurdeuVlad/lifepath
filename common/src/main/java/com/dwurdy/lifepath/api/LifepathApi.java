package com.dwurdy.lifepath.api;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.config.ContentToggles;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.content.SpecializationDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.event.ActivityEvent;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.skill.SkillService;
import com.dwurdy.lifepath.skill.SkillXpService;
import com.dwurdy.lifepath.specialization.SpecializationService;
import com.dwurdy.lifepath.species.SpeciesService;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * What other mods may ask of Lifepath and change through it. Signatures use
 * only Java and Minecraft types, and none of them changes or goes away in 1.x
 * (docs/API.md).
 *
 * <p>Call everything on the server thread. Content that the server switched
 * off counts as not there: it is in no list, and nobody has it.
 */
public final class LifepathApi {
	/** Rises with every addition, so a mod can tell which methods exist. */
	public static final int VERSION = 1;

	private static final ResourceLocation SOURCE = LifepathMod.id("api");

	private LifepathApi() {
	}

	/** Same as {@link #VERSION}, but read from the installed mod instead of compiled in. */
	public static int version() {
		return VERSION;
	}

	// ---- content ----

	/** Ids of all skills in effect, in alphabetical order. */
	public static List<ResourceLocation> skills() {
		return inEffect(LifepathContent.skills().all().keySet(), LifepathApi::hasSkill);
	}

	/** Ids of all species a character can have, in alphabetical order. */
	public static List<ResourceLocation> species() {
		return inEffect(LifepathContent.species().all().keySet(), id -> ContentToggles.speciesEnabled()
				&& !ContentToggles.disabled(ContentToggles.Kind.SPECIES, id));
	}

	/** Ids of all specializations a character can have, in alphabetical order. */
	public static List<ResourceLocation> specializations() {
		return inEffect(LifepathContent.specializations().all().keySet(),
				id -> ContentToggles.specializationsEnabled()
						&& !ContentToggles.disabled(ContentToggles.Kind.SPECIALIZATION, id));
	}

	/** Name for players; the id when nothing by that id is loaded. */
	public static Component skillName(ResourceLocation id) {
		SkillDefinition def = LifepathContent.skills().get(id);
		return name(id, def == null ? null : def.displayName());
	}

	/** Name for players; the id when nothing by that id is loaded. */
	public static Component speciesName(ResourceLocation id) {
		SpeciesDefinition def = LifepathContent.species().get(id);
		return name(id, def == null ? null : def.displayName());
	}

	/** Name for players; the id when nothing by that id is loaded. */
	public static Component specializationName(ResourceLocation id) {
		SpecializationDefinition def = LifepathContent.specializations().get(id);
		return name(id, def == null ? null : def.displayName());
	}

	/** The highest level of a skill; 0 when it is not in effect. */
	public static int maxLevel(ResourceLocation skill) {
		return hasSkill(skill) ? SkillService.maxLevel(skill) : 0;
	}

	// ---- a player's character ----

	/** The level of a player in a skill; 0 when they never used it or it is not in effect. */
	public static int level(ServerPlayer player, ResourceLocation skill) {
		return hasSkill(skill)
				? SkillXpService.getLevel(CharacterManager.getCharacter(player), skill) : 0;
	}

	/** All XP a player has in a skill, counted from level 0. */
	public static double xp(ServerPlayer player, ResourceLocation skill) {
		var progress = hasSkill(skill)
				? SkillXpService.getProgress(CharacterManager.getCharacter(player), skill) : null;
		return progress == null ? 0 : progress.xp();
	}

	/** The species of a player, or null when they have none or species are switched off. */
	public static @Nullable ResourceLocation species(ServerPlayer player) {
		var data = CharacterManager.getCharacter(player);
		return SpeciesService.active(data) == null ? null : data.speciesId();
	}

	/** The specialization of a player, or null when they have none or they are switched off. */
	public static @Nullable ResourceLocation specialization(ServerPlayer player) {
		ResourceLocation id = CharacterManager.getCharacter(player).specializationId();
		return SpecializationService.definition(id) == null ? null : id;
	}

	// ---- progress ----

	/**
	 * Gives a player XP in a skill. Levels, messages and perks follow as after
	 * XP from playing.
	 *
	 * @param multiplied whether the XP multipliers of the server and the
	 *                   character count. Without them the player gets exactly
	 *                   {@code amount}
	 * @return the XP they got; 0 when the skill is not in effect, at its
	 *         highest level, or the amount is not above 0
	 */
	public static double addXp(ServerPlayer player, ResourceLocation skill, double amount,
			boolean multiplied) {
		if (!hasSkill(skill) || level(player, skill) >= maxLevel(skill)) {
			return 0;
		}
		ActivityEvent event = ActivityEvent.admin(SOURCE);
		var result = multiplied ? SkillXpService.awardXp(player, skill, amount, event)
				: SkillXpService.addExactXp(player, skill, amount, event);
		return result.applied() ? result.xpAfter() - result.xpBefore() : 0;
	}

	/**
	 * Raises the level of a player in a skill, at most to the highest one. They
	 * keep the XP they already have towards the next level.
	 *
	 * @return the levels they gained
	 */
	public static int addLevels(ServerPlayer player, ResourceLocation skill, int levels) {
		return hasSkill(skill)
				? SkillXpService.addLevels(player, skill, levels, ActivityEvent.admin(SOURCE))
						.levelsGained() : 0;
	}

	// ---- helpers ----

	private static boolean hasSkill(ResourceLocation id) {
		return LifepathContent.skills().get(id) != null && !SkillService.disabled(id);
	}

	private static List<ResourceLocation> inEffect(Collection<ResourceLocation> ids,
			Predicate<ResourceLocation> test) {
		return ids.stream().filter(test).sorted().toList();
	}

	private static Component name(ResourceLocation id, @Nullable String displayName) {
		return Component.literal(displayName == null || displayName.isBlank()
				? id.toString() : displayName);
	}
}
