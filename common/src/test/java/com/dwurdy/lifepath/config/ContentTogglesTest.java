package com.dwurdy.lifepath.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.ability.AbilityEngine;
import com.dwurdy.lifepath.character.IdentitySummary;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.condition.ConditionService;
import com.dwurdy.lifepath.condition.ConditionState;
import com.dwurdy.lifepath.config.ContentToggles.Kind;
import com.dwurdy.lifepath.content.ConditionDefinition;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.encumbrance.EncumbranceService;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.resource.ResourceService;
import com.dwurdy.lifepath.skill.Aptitude;
import com.dwurdy.lifepath.skill.SkillProgress;
import com.dwurdy.lifepath.skill.SkillSummary;
import com.dwurdy.lifepath.skill.SkillXpService;
import com.dwurdy.lifepath.testsupport.TestSettings;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Switched-off content does nothing, and comes back whole when switched on again. */
class ContentTogglesTest {
	private static final ResourceLocation MINING = LifepathMod.id("mining");
	private static final ResourceLocation COOKING = LifepathMod.id("cooking");
	private static final ResourceLocation MINING_PERK = LifepathMod.id("skill_mining_perk");
	private static final ResourceLocation SHARED_PERK = LifepathMod.id("skill_shared_perk");
	private static final ResourceLocation ELF = LifepathMod.id("elf");
	private static final ResourceLocation ELF_SIGHT = LifepathMod.id("elf_sight");
	private static final ResourceLocation CURSE = LifepathMod.id("curse");
	private static final ResourceLocation CURSE_BITE = LifepathMod.id("curse_bite");

	@TempDir
	Path dir;
	private PlayerCharacterData data;

	@BeforeEach
	void setUp() {
		TestSettings.load(dir);
		clearContent();
		skill(MINING, List.of(MINING_PERK, SHARED_PERK));
		skill(COOKING, List.of(SHARED_PERK));
		LifepathContent.species().register(ELF, new SpeciesDefinition(ELF, "Elf",
				Optional.empty(), SpeciesDefinition.Visibility.NORMAL,
				SpeciesDefinition.Selection.OPEN, List.of(ELF_SIGHT), List.of(),
				Map.of(MINING, Aptitude.S), List.of(), Optional.empty(), Optional.empty(), 1.0));
		data = PlayerCharacterData.createDefault();
		data.setSpeciesId(ELF);
		data.setSkillProgress(MINING, new SkillProgress(500, 40, 40, 0, Aptitude.B, 0));
		data.addId(PlayerCharacterData.ListKind.UNLOCKS, MINING_PERK);
		data.addId(PlayerCharacterData.ListKind.UNLOCKS, SHARED_PERK);
	}

	@AfterEach
	void tearDown() {
		LifepathConfig.resetForTests();
		ContentToggles.contentReloaded();
		clearContent();
	}

	private static void clearContent() {
		LifepathContent.skills().clear();
		LifepathContent.species().clear();
		LifepathContent.conditions().clear();
		LifepathContent.levelCurves().clear();
	}

	private static void skill(ResourceLocation id, List<ResourceLocation> perks) {
		LifepathContent.skills().register(id, new SkillDefinition(id, id.getPath(),
				SkillDefinition.Category.CRAFTING, 100, Optional.empty(),
				List.of(new SkillDefinition.Milestone(10, "", perks)), List.of(), Optional.empty()));
	}

	private static void disable(ResourceLocation file, String key, String... entries) {
		TestSettings.set(file, key, List.of(entries));
	}

	@Test
	void entriesMatchIdsAndWildcards() {
		ResourceLocation foreign = new ResourceLocation("pack", "elf");
		disable(LifepathSettings.SELECTION, "disabled_species", "elf");
		assertTrue(ContentToggles.disabled(Kind.SPECIES, ELF));
		assertFalse(ContentToggles.disabled(Kind.SPECIES, foreign));
		disable(LifepathSettings.SELECTION, "disabled_species", "pack:*");
		assertFalse(ContentToggles.disabled(Kind.SPECIES, ELF));
		assertTrue(ContentToggles.disabled(Kind.SPECIES, foreign));
		disable(LifepathSettings.SELECTION, "disabled_species", "*");
		assertTrue(ContentToggles.disabled(Kind.SPECIES, ELF));
		assertTrue(ContentToggles.disabled(Kind.SPECIES, foreign));
		disable(LifepathSettings.SELECTION, "disabled_species");
		assertFalse(ContentToggles.disabled(Kind.SPECIES, ELF));
	}

	@Test
	void disabledSkillEarnsNothingAndKeepsItsLevel() {
		disable(LifepathSettings.SKILLS, "disabled_skills", "mining");
		assertFalse(SkillXpService.awardXp(data, MINING, 100, null).applied());
		assertEquals(40, data.skill(MINING).level());
		assertEquals(List.of("lifepath:cooking"), SkillSummary.build(data, 0).skills().stream()
				.map(card -> card.id()).toList());

		disable(LifepathSettings.SKILLS, "disabled_skills");
		assertTrue(SkillXpService.awardXp(data, MINING, 100, null).applied());
		assertEquals(2, SkillSummary.build(data, 0).skills().size());
	}

	@Test
	void disabledSkillTakesOnlyItsOwnPerksAlong() {
		disable(LifepathSettings.SKILLS, "disabled_skills", "mining");
		assertEquals(Set.of(ELF_SIGHT, SHARED_PERK), AbilityEngine.ownedAbilities(data));
		disable(LifepathSettings.SKILLS, "disabled_skills");
		assertEquals(Set.of(ELF_SIGHT, MINING_PERK, SHARED_PERK), AbilityEngine.ownedAbilities(data));
	}

	@Test
	void disabledAbilityIsNotOwned() {
		disable(LifepathSettings.ABILITIES, "disabled_abilities", "skill_*");
		assertEquals(Set.of(ELF_SIGHT), AbilityEngine.ownedAbilities(data));
	}

	@Test
	void speciesSwitchHidesTheSpeciesButKeepsIt() {
		TestSettings.set(LifepathSettings.SELECTION, "species_enabled", false);
		assertFalse(AbilityEngine.ownedAbilities(data).contains(ELF_SIGHT));
		assertEquals("", IdentitySummary.build(data).identity().speciesId());
		assertEquals(ELF, data.speciesId());

		TestSettings.set(LifepathSettings.SELECTION, "species_enabled", true);
		assertTrue(AbilityEngine.ownedAbilities(data).contains(ELF_SIGHT));
		assertEquals(ELF.toString(), IdentitySummary.build(data).identity().speciesId());
	}

	@Test
	void disabledSpeciesStaysWithItsPlayers() {
		disable(LifepathSettings.SELECTION, "disabled_species", "elf");
		assertTrue(AbilityEngine.ownedAbilities(data).contains(ELF_SIGHT));
	}

	@Test
	void disabledConditionCannotBeCaughtAndRests() {
		LifepathContent.conditions().register(CURSE, new ConditionDefinition(CURSE, "Curse",
				Optional.empty(), List.of(CURSE_BITE), Optional.empty(), List.of(),
				List.of(new ConditionDefinition.Stage("only", List.of(), List.of(), 1,
						Optional.empty())), List.of(), List.of()));
		disable(LifepathSettings.ABILITIES, "disabled_conditions", "curse");
		assertFalse(ConditionService.acquire(data, null, CURSE, 0));

		data.putCondition(CURSE, ConditionState.fresh(0));
		assertFalse(AbilityEngine.ownedAbilities(data).contains(CURSE_BITE));
		disable(LifepathSettings.ABILITIES, "disabled_conditions");
		assertTrue(AbilityEngine.ownedAbilities(data).contains(CURSE_BITE));
		assertNotNull(data.conditionState(CURSE));
	}

	@Test
	void weightMeterRestsWhileEncumbranceIsOff() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		TestSettings.set(LifepathMod.id("encumbrance"), "enabled", true);
		assertFalse(ResourceService.dormant(data).contains(EncumbranceService.LOAD));
		TestSettings.set(LifepathMod.id("encumbrance"), "enabled", false);
		assertTrue(ResourceService.dormant(data).contains(EncumbranceService.LOAD));
	}
}
