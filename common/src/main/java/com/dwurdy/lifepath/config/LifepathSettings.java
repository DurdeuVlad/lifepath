package com.dwurdy.lifepath.config;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.encumbrance.EncumbranceService;
import com.dwurdy.lifepath.producer.VeinMiner;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.skill.DiminishingReturns;
import com.dwurdy.lifepath.skill.SkillDecayService;
import com.dwurdy.lifepath.skill.SkillGates;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Every setting Lifepath has: one {@link ConfigSpec} per file under
 * {@code config/lifepath/}. The files and {@code /lifepath config} are both
 * built from this list, so a key added here appears in both.
 * {@code docs/CONFIGURATION.md} must name it too (a test checks that).
 */
public final class LifepathSettings {
	public static final ResourceLocation CHARACTER = LifepathMod.id("character");
	public static final ResourceLocation SKILLS = LifepathMod.id("skills");
	public static final ResourceLocation ABILITIES = LifepathMod.id("abilities");
	public static final ResourceLocation RESOURCES = LifepathMod.id("resources");
	public static final ResourceLocation SELECTION = LifepathMod.id("selection");
	public static final ResourceLocation DIETS = LifepathMod.id("diets");

	/** {@code <skill>} + this is the key of one skill's XP multiplier. */
	public static final String XP_MULTIPLIER_SUFFIX = "_xp_multiplier";

	/** Skills the mod ships; skills of datapacks use the same key pattern. */
	private static final List<String> SHIPPED_SKILLS = List.of(
			"mining", "farming", "smithing", "fishing", "foraging", "engineering",
			"archery", "athletics", "brewing", "construction", "cooking", "defence",
			"diagnosis", "hunting", "husbandry", "music", "performance", "scholarship",
			"treatment", "woodcutting");

	private static final String CONTENT_ID = "ids such as \"lifepath:human\", with * as a"
			+ " wildcard; without a namespace, lifepath is meant";

	private static final String FOODS = "item ids such as \"minecraft:beef\", item tags such as"
			+ " \"#c:foods/raw_meat\", or ids with * as a wildcard such as \"alexsmobs:*\"";

	private LifepathSettings() {
	}

	/** Declares all files. Call once during mod init, before loading. */
	public static void define() {
		LifepathConfig.define(LifepathConfig.GENERAL, general());
		LifepathConfig.define(CHARACTER, ConfigSpec.builder()
				.defineRange("flush_interval_ticks",
						CharacterManager.DEFAULT_FLUSH_INTERVAL_TICKS, 200, Integer.MAX_VALUE,
						"Ticks between two saves of changed characters while the server"
								+ " runs. Characters are always saved on disconnect and when"
								+ " the server stops, so this only limits what a crash can lose.")
				.build());
		LifepathConfig.define(SELECTION, selection());
		LifepathConfig.define(SKILLS, skills());
		LifepathConfig.define(SkillGates.CONFIG, gates());
		LifepathConfig.define(SkillDecayService.DECAY_CONFIG, decay());
		LifepathConfig.define(ABILITIES, abilities());
		LifepathConfig.define(RESOURCES, ConfigSpec.builder()
				.defineRange("tick_interval_ticks", 20, 1, 1200,
						"Ticks between two updates of meters such as temperature.")
				.build());
		LifepathConfig.define(DIETS, diets());
		LifepathConfig.define(DiminishingReturns.CONFIG, diminishing());
		LifepathConfig.define(EncumbranceService.CONFIG, encumbrance());
		LifepathConfig.define(LifepathConfig.CLIENT, client());
	}

	private static ConfigSpec general() {
		return ConfigSpec.builder()
				.defineChoice(LifepathConfig.PROFILE, LifepathConfig.STANDARD,
						List.of(LifepathConfig.STANDARD, LifepathConfig.HARDCORE),
						"Rule set. standard only ever rewards skill and fits any modpack."
								+ " hardcore adds penalties for low skill: level gates on gear,"
								+ " ores and crafting, failed crafts, smaller yields, inventory"
								+ " weight and slower XP. Changing this rewrites every setting"
								+ " that differs between the two; edit single settings"
								+ " afterwards to mix them.")
				.defineInternal(LifepathConfig.PROFILE_APPLIED, LifepathConfig.STANDARD,
						"Written by the mod, do not edit: the profile the files match now.")
				.define("debug_logging", false,
						"Write details about abilities to the log. The LIFEPATH_DEBUG"
								+ " environment variable also turns this on.")
				.build();
	}

	private static ConfigSpec selection() {
		List<String> who = List.of("nobody", "operators", "everyone");
		return ConfigSpec.builder()
				.define("species_enabled", true,
						"Species as a whole. false: nobody picks one, and species that"
								+ " players already have do nothing until this is true again.")
				.define("specializations_enabled", true,
						"Specializations as a whole. false: nobody picks one, and those"
								+ " that players already have give no bonuses until this is true"
								+ " again. Levels and aptitudes they already gave stay.")
				.defineIds("disabled_species",
						"Species nobody can pick. Players who already have one keep it."
								+ " List of " + CONTENT_ID + ".")
				.defineIds("disabled_specializations",
						"Specializations nobody can pick. Players who already have one keep"
								+ " it. List of " + CONTENT_ID + ".")
				.defineChoice("species_change", "operators", who,
						"Who may pick another species after the first one. operators also"
								+ " means the player in a single player world, and anybody with"
								+ " the permission lifepath.respec.")
				.defineChoice("specialization_change", "nobody", who,
						"Who may pick another specialization after the first one. The new"
								+ " one gives no starting levels, and takes back the aptitudes"
								+ " and protected floors of the old one.")
				.defineRange("change_cooldown_hours", 24.0, 0, 87600,
						"Real hours a player waits between two picks when a change is"
								+ " allowed to everyone. Species and specialization count apart."
								+ " Operators never wait.")
				.defineRange("change_cost_levels", 0, 0, 10000,
						"Vanilla experience levels a player pays for a change when it is"
								+ " allowed to everyone. The first pick and operators are free.")
				.build();
	}

	private static ConfigSpec diets() {
		ConfigSpec.Builder spec = ConfigSpec.builder();
		for (String who : List.of("vampire", "undead")) {
			String players = who.equals("vampire") ? "players with vampirism" : "the Undead species";
			spec.defineList(who + FoodLists.EXTRA, List.of(), FoodLists::isEntry, FOODS,
					"Foods that also feed " + players + ", on top of the item tag lifepath:"
							+ who + "_foods. * alone lets them eat everything.");
			spec.defineList(who + FoodLists.FORBIDDEN, List.of(), FoodLists::isEntry, FOODS,
					"Foods that " + players + " can't eat, even if the tag or "
							+ who + FoodLists.EXTRA + " has them.");
		}
		return spec.build();
	}

	private static ConfigSpec skills() {
		ConfigSpec.Builder spec = ConfigSpec.builder()
				.defineRange("band_untrained", 0, 0, 0, "First level of the Untrained rank: must stay 0.")
				.defineRange("band_novice", 1, 1, 100, "First level of the Novice rank.")
				.defineRange("band_apprentice", 20, 1, 100, "First level of the Apprentice rank.")
				.defineRange("band_skilled", 40, 1, 100, "First level of the Skilled rank.")
				.defineRange("band_expert", 60, 1, 100, "First level of the Expert rank.")
				.defineRange("band_master", 80, 1, 100, "First level of the Master rank.")
				.defineRange("band_legendary", 95, 1, 100, "First level of the Legendary rank.")
				.defineIds("disabled_skills",
						"Skills that are switched off: hidden, no XP, no perks, no level"
								+ " gates and no effect on results. Levels are kept for when the"
								+ " skill comes back. List of " + CONTENT_ID + ".")
				.defineProfiledRange("global_xp_multiplier", 5.0, 1.0, 0, 1000,
						"Multiplies the XP of every skill. 0 stops all XP.")
				.defineProfiledRange("early_level_boost", 4.0, 1.0, 1, 100,
						"XP multiplier at level 0. It fades out evenly until the level in"
								+ " early_level_boost_until, so the first levels of every skill"
								+ " come quickly. 1 turns it off.")
				.defineRange("early_level_boost_until", 20, 1, 100,
						"Level at which early_level_boost has faded out.");
		for (String skill : SHIPPED_SKILLS) {
			spec.defineRange(skill + XP_MULTIPLIER_SUFFIX, 1.0, 0, 1000,
					"Multiplies the XP of the " + skill + " skill. 0 stops it.");
		}
		return spec
				.defineFamily(XP_MULTIPLIER_SUFFIX, 1.0, 0, 1000,
						"Multiplies the XP of one skill that a datapack adds.")
				.defineRange("aptitude_d_xp_multiplier", 0.70, 0, 100, "XP multiplier for aptitude grade D.")
				.defineRange("aptitude_c_xp_multiplier", 0.90, 0, 100, "XP multiplier for aptitude grade C.")
				.defineRange("aptitude_b_xp_multiplier", 1.00, 0, 100, "XP multiplier for aptitude grade B.")
				.defineRange("aptitude_a_xp_multiplier", 1.25, 0, 100, "XP multiplier for aptitude grade A.")
				.defineRange("aptitude_s_xp_multiplier", 1.50, 0, 100, "XP multiplier for aptitude grade S.")
				.defineRange("aptitude_d_decay_multiplier", 1.25, 0, 100, "Skill decay multiplier for aptitude grade D.")
				.defineRange("aptitude_c_decay_multiplier", 1.10, 0, 100, "Skill decay multiplier for aptitude grade C.")
				.defineRange("aptitude_b_decay_multiplier", 1.00, 0, 100, "Skill decay multiplier for aptitude grade B.")
				.defineRange("aptitude_a_decay_multiplier", 0.80, 0, 100, "Skill decay multiplier for aptitude grade A.")
				.defineRange("aptitude_s_decay_multiplier", 0.60, 0, 100, "Skill decay multiplier for aptitude grade S.")
				.define("unmapped_sources_award_xp", true,
						"true: things without their own entry in an xp_source file give the"
								+ " base_xp of that file. false: only listed things give XP.")
				.define("outcome_scaling_enabled", true,
						"Skill changes results: amounts, quality, anvil cost. false: all"
								+ " results are vanilla.")
				.defineProfiled("outcome_penalties", false, true,
						"false: low skill never makes a result worse than vanilla: no failed"
								+ " crafts, no reduced yields, no extra anvil cost and no crude"
								+ " or poor quality. High-skill bonuses still apply.")
				.defineProfiledChoice("quality_stamps", "gear", "all", List.of("off", "gear", "all"),
						"Which items carry a quality and crafter line: off, gear (only"
								+ " items that don't stack) or all. With all, the same ore or"
								+ " food from two players no longer stacks together.")
				.define("vein_mining_enabled", true,
						"Skilled miners break connected ores together.")
				.defineChoice("vein_mining_when", "standing",
						List.of("standing", "sneaking", "always"),
						"When a break takes the whole vein: standing (sneaking mines a"
								+ " single block), sneaking (only while sneaking) or always.")
				.defineList("vein_mining_sizes", List.of("20:4", "40:8", "60:16", "80:32"),
						VeinMiner::isSize, "level:blocks, level 0 to 100, blocks 0 to 256",
						"Extra ores one break takes, by Mining level. \"20:4\" means up to 4"
								+ " more from level 20 on.")
				.defineRange("outcome_max_failure_chance", 0.5, 0, 1,
						"Highest chance of a failed craft, whatever a datapack asks for.")
				.defineRange("outcome_min_count_mult", 0.25, 0, 100,
						"Lowest multiplier for the amount of a result.")
				.defineRange("outcome_max_count_mult", 2.0, 0, 100,
						"Highest multiplier for the amount of a result.")
				.check(values -> ascending(values, 1, "band_untrained", "band_novice",
						"band_apprentice", "band_skilled", "band_expert", "band_master",
						"band_legendary"))
				.build();
	}

	private static ConfigSpec gates() {
		return ConfigSpec.builder()
				.defineProfiled("enabled", false, true,
						"Level gates: gear, ores and crafts that need a skill level first."
								+ " The levels are datapack data (gate/*.json, and"
								+ " material_gates in outcome_rule/*.json).")
				.define("break", true, "Gate block breaking (slower mining, never a full stop).")
				.define("use", true, "Gate using and right-click-equipping items.")
				.define("attack", true, "Gate weapon damage.")
				.define("equip", true, "Gate armour slots.")
				.define("interact", true, "Gate interacting with some animals.")
				.define("craft", true, "Gate crafting and forging tiered gear.")
				.defineRange("level_multiplier", 1.0, 0, 2,
						"Scales every required level. 0.5 halves them.")
				.defineRange("low_level_mining_speed", 0.35, 0.01, 1,
						"Mining speed on a block whose level the player lacks, as a part of"
								+ " normal speed. 0.35 is about a third.")
				.defineRange("low_level_damage", 1.0, 0, 1000,
						"Most damage a hit does with a weapon whose level the player lacks.")
				.build();
	}

	private static ConfigSpec decay() {
		ConfigSpec.Builder spec = ConfigSpec.builder()
				.define("enabled", true, "Skills that are not used for a while lose levels.")
				.defineRange("grace_hours", 48.0, 0, 87600,
						"Real hours after the last use of a skill before it starts to decay.")
				.defineRange("maintenance_minutes", 60.0, 0, 14400,
						"Minutes between two decay checks of online players. 0: only when a"
								+ " player logs in or uses the skill.");
		int[] upper = {25, 50, 75, 90, 100};
		double[] rate = {0.0, 0.05, 0.10, 0.20, 0.35};
		for (int i = 0; i < upper.length; i++) {
			int band = i + 1;
			spec.defineRange("band_" + band + "_upper", upper[i], 0, 100,
					"Highest level of decay band " + band + ".");
			spec.defineRange("band_" + band + "_rate", rate[i], 0, 100,
					"Levels lost per real day inside decay band " + band + ".");
		}
		return spec
				.define("max_level_xp_buffer", true,
						"XP earned beyond the highest level is used up by decay before the"
								+ " level drops. It only delays the loss.")
				.define("max_level_xp_buffer_drain", 1.0, v -> v > 0 && v <= 100,
						"above 0, up to 100",
						"How fast decay uses up that extra XP. 2.0 is twice as fast.")
				.define("breadth_enabled", true,
						"Many trained skills decay faster: each skill at or above"
								+ " breadth_threshold speeds up the decay of your other skills."
								+ " Skills of your specialization don't count.")
				.defineRange("breadth_threshold", 25, 0, 100,
						"Skills at or above this level count for breadth_per_skill.")
				.defineRange("breadth_per_skill", 0.20, 0, 100,
						"Extra decay for each counted skill. 0.20 is 20 percent.")
				.defineRange("breadth_cap", 1.5, 0, 100,
						"Highest extra decay from the number of skills. 1.5 is 150 percent.")
				.define("breadth_generalist_discount", 0.5, v -> v >= 0 && v < 1,
						"0 up to, not including, 1",
						"Part of that extra decay which a specialization without skills of"
								+ " its own (Wanderer) is spared.")
				.check(values -> ascending(values, 0, "band_1_upper", "band_2_upper",
						"band_3_upper", "band_4_upper", "band_5_upper"))
				.build();
	}

	private static ConfigSpec abilities() {
		return ConfigSpec.builder()
				.define("enabled", true,
						"Abilities as a whole. false: no passives, no ability key, no"
								+ " damage changes.")
				.defineIds("disabled_abilities",
						"Abilities and skill perks that nobody has while they are listed."
								+ " \"lifepath:enderian_blink\" is one ability, \"skill_*\" is"
								+ " every skill perk. List of " + CONTENT_ID + ".")
				.defineIds("disabled_conditions",
						"Conditions such as lycanthropy that nobody can catch. For players"
								+ " who have one it does nothing while it is listed. List of "
								+ CONTENT_ID + ".")
				.defineIds("disabled_attunements",
						"Attunements that nobody can gain. For players who have one it does"
								+ " nothing while it is listed. List of " + CONTENT_ID + ".")
				.defineRange("passive_interval_ticks", 20, 1, 1200,
						"Ticks between two checks of passive abilities.")
				.defineRange("nearby_max_radius", 32, 1, 64,
						"Highest radius in blocks for abilities that look for nearby blocks"
								+ " or mobs, whatever a datapack asks for.")
				.defineRange("cooldown_multiplier", 1.0, 0, 100,
						"Multiplies every ability cooldown that starts from now on. 0: no"
								+ " cooldowns.")
				.defineRange("persist_min_seconds", 5.0, 0, 3600,
						"Cooldowns with no more than this many seconds left are gone after"
								+ " logging in again.")
				.build();
	}

	private static ConfigSpec diminishing() {
		return ConfigSpec.builder()
				.define("enabled", true, "Repeating the same action over and over gives less XP.")
				.defineRange("window_hours", 4.0, 0.0167, 720,
						"Real hours in which repeats of the same action are counted.")
				.defineRange("tier_1_count", 64, 1, 4096,
						"Up to this many repeats get tier_1_multiplier.")
				.defineRange("tier_1_multiplier", 1.0, 0, 10, "XP multiplier up to tier_1_count repeats.")
				.defineRange("tier_2_count", 256, 1, 4096,
						"Up to this many repeats get tier_2_multiplier.")
				.defineRange("tier_2_multiplier", 0.5, 0, 10, "XP multiplier up to tier_2_count repeats.")
				.defineRange("tier_3_multiplier", 0.1, 0, 10, "XP multiplier above tier_2_count repeats.")
				.defineRange("signature_cap", 4096, 64, 4096,
						"Most repeats remembered per action and player.")
				.build();
	}

	private static ConfigSpec encumbrance() {
		return ConfigSpec.builder()
				.defineProfiled("enabled", false, true, "A heavy inventory slows the player down.")
				.define("capacity", 400.0, v -> v > 0 && v <= 1.0e6, "above 0, up to 1000000",
						"Weight a player can carry, before the multipliers of species and"
								+ " specialization.")
				.defineRange("default_item_weight", 1.0, 0, 10000,
						"Weight of one item without an entry in an item_weight file.")
				.defineRange("container_contents_factor", 0.75, 0, 1,
						"Part of its contents' weight that a bundle or shulker box still has.")
				.defineRange("scan_interval_ticks", 40, 10, 1200,
						"Ticks between two weight checks. Lower reacts faster and costs more.")
				.build();
	}

	private static ConfigSpec client() {
		return ConfigSpec.builder()
				.define("hud_enabled", true, "Show the Lifepath HUD (meters, cooldowns, conditions).")
				.defineChoice("hud_position", "top_left",
						List.of("top_left", "top_right", "bottom_left", "bottom_right"),
						"Screen corner of the HUD.")
				.defineRange("hud_scale", 1.0, 0.5, 2.0, "Size of the HUD.")
				.defineRange("hud_margin_x", 8, 0, 400,
						"Distance of the HUD from the left or right edge, to make room for"
								+ " other mods.")
				.defineRange("hud_margin_y", 8, 0, 400,
						"Distance of the HUD from the top or bottom edge.")
				.defineChoice("skill_messages", "chat", List.of("chat", "action_bar", "off"),
						"Where messages about level-ups, new perks and lost levels show.")
				.define("onboarding_auto_open", true,
						"Open the species picker on join while no species is picked. The"
								+ " Choose button of the character screen works either way.")
				.build();
	}

	/** Whether {@code key} multiplies the XP of a skill that is not loaded. */
	public static boolean isUnknownSkill(String key) {
		ConfigSpec spec = LifepathConfig.specs().get(SKILLS);
		if (spec == null || !spec.inFamily(key)) {
			return false;
		}
		String skill = key.substring(0, key.length() - XP_MULTIPLIER_SUFFIX.length());
		return LifepathContent.skills().all().keySet().stream()
				.noneMatch(id -> id.getPath().equals(skill));
	}

	/** Names the first key that is not at least {@code step} above the one before it. */
	private static @Nullable String ascending(Map<String, Object> values, int step, String... keys) {
		for (int i = 1; i < keys.length; i++) {
			int before = ((Number) values.get(keys[i - 1])).intValue();
			int now = ((Number) values.get(keys[i])).intValue();
			if (now < before + step) {
				return keys[i] + " (" + now + ") must be " + (step > 0 ? "above " : "at least ")
						+ keys[i - 1] + " (" + before + ")";
			}
		}
		return null;
	}
}
