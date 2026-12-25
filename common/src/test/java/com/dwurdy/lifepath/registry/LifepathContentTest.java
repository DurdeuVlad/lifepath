package com.dwurdy.lifepath.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.content.SpecializationDefinition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LifepathContentTest {

	@AfterEach
	void reset() {
		LifepathContent.species().clear();
		LifepathContent.specializations().clear();
		LifepathContent.skills().clear();
		LifepathContent.abilities().clear();
		LifepathContent.morphForms().clear();
		LifepathContent.validateAll();
	}

	@Test
	void registerAllLoadsGoodEntriesAndSkipsMalformed() {
		Map<ResourceLocation, com.google.gson.JsonElement> files = new LinkedHashMap<>();
		files.put(new ResourceLocation("lifepath", "a"), JsonParser.parseString("{\"display_name\": \"A\"}"));
		files.put(new ResourceLocation("lifepath", "bad"), JsonParser.parseString("{\"nope\": true}"));
		files.put(new ResourceLocation("lifepath", "bad_enum"),
				JsonParser.parseString("{\"display_name\": \"X\", \"visibility\": \"bogus\"}"));
		files.put(new ResourceLocation("lifepath", "b"), JsonParser.parseString("{\"display_name\": \"B\"}"));

		int loaded = LifepathContent.registerAll("species", files,
				SpeciesDefinition.SpeciesDefinitionFile.CODEC, SpeciesDefinition::fromFile,
				LifepathContent.species());

		assertEquals(2, loaded);
		assertTrue(LifepathContent.species().contains(new ResourceLocation("lifepath", "a")));
		assertTrue(LifepathContent.species().contains(new ResourceLocation("lifepath", "b")));
		assertFalse(LifepathContent.species().contains(new ResourceLocation("lifepath", "bad")));
		assertFalse(LifepathContent.species().contains(new ResourceLocation("lifepath", "bad_enum")));
	}

	@Test
	void entryIdMapsFilePathToContentId() {
		assertEquals(new ResourceLocation("lifepath", "human"),
				LifepathContent.entryId(new ResourceLocation("lifepath", "species/human.json"), "species"));
		assertEquals(new ResourceLocation("mypack", "deep/dir"),
				LifepathContent.entryId(new ResourceLocation("mypack", "skill/deep/dir.json"), "skill"));
	}

	@Test
	void existsAnswersRegisteredDomainsAndPermitsUnregistered() {
		LifepathContent.skills().register(new ResourceLocation("lifepath", "foraging"),
				new SkillDefinition(new ResourceLocation("lifepath", "foraging"), "Foraging",
						SkillDefinition.Category.GATHERING, 100,
						java.util.Optional.empty(), List.of(),
						List.of(), java.util.Optional.empty()));

		assertTrue(LifepathContent.exists("skill", new ResourceLocation("lifepath", "foraging")));
		assertFalse(LifepathContent.exists("skill", new ResourceLocation("lifepath", "gone")));
		assertFalse(LifepathContent.exists("species", new ResourceLocation("lifepath", "gone")));
		// Domains without a registry yet answer permissively (their milestone hasn't landed);
		// ability landed in M4-1 and now answers strictly.
		assertFalse(LifepathContent.exists("ability", new ResourceLocation("lifepath", "anything")));
		assertTrue(LifepathContent.exists("trait", new ResourceLocation("lifepath", "anything")));
	}

	@Test
	void validationRecordsOnlyTrulyUnresolvedRefs() {
		ResourceLocation skillId = new ResourceLocation("lifepath", "foraging");
		ResourceLocation missingSkill = new ResourceLocation("lifepath", "missing_skill");
		LifepathContent.skills().register(skillId,
				new SkillDefinition(skillId, "Foraging", SkillDefinition.Category.GATHERING, 100,
						java.util.Optional.empty(), List.of(),
						List.of(), java.util.Optional.empty()));
		ResourceLocation minAptSkill = new ResourceLocation("lifepath", "min_apt_skill");
		LifepathContent.species().register(new ResourceLocation("lifepath", "human"),
				new SpeciesDefinition(new ResourceLocation("lifepath", "human"), "Human",
						SpeciesDefinition.Visibility.NORMAL, SpeciesDefinition.Selection.OPEN,
						List.of(new ResourceLocation("lifepath", "fae_grace")), List.of(),
						Map.of(minAptSkill, com.dwurdy.lifepath.skill.Aptitude.B),
						List.of(new ResourceLocation("lifepath", "mana")),
						java.util.Optional.empty(), java.util.Optional.empty()));
		LifepathContent.specializations().register(new ResourceLocation("lifepath", "wanderer"),
				new SpecializationDefinition(new ResourceLocation("lifepath", "wanderer"), "Wanderer",
						Map.of(skillId, 2, missingSkill, 1), Map.of(), Map.of(), Map.of(), Map.of(),
						List.of()));

		LifepathContent.validateAll();

		var unresolved = LifepathContent.unresolvedReferences();
		// ability ref + resource ref + missing skill + missing min-aptitude skill = 4;
		// the resolved skill ref is absent.
		assertEquals(4, unresolved.size());
		assertTrue(unresolved.stream().noneMatch(u -> u.ref().equals(skillId)));
		assertTrue(unresolved.stream().anyMatch(u -> u.ref().equals(missingSkill)
				&& u.targetDomain().equals("skill")));
		assertTrue(unresolved.stream().anyMatch(u -> u.ref().equals(minAptSkill)
				&& u.targetDomain().equals("skill")));
		assertTrue(unresolved.stream().anyMatch(u -> u.targetDomain().equals("ability")));
		assertTrue(unresolved.stream().anyMatch(u -> u.targetDomain().equals("resource")));
	}

	// M12-1: icon field — optional, shorthand-normalized, lenient on
	// malformed values (warns into the validation report; file still loads).
	@Test
	void iconFieldLoadsNormalizedAndOptional() {
		Map<ResourceLocation, com.google.gson.JsonElement> files = new LinkedHashMap<>();
		files.put(new ResourceLocation("lifepath", "mining"), JsonParser.parseString(
				"{\"display_name\": \"Mining\", \"category\": \"gathering\", \"icon\": \"skill/mining\"}"));
		files.put(new ResourceLocation("lifepath", "foraging"), JsonParser.parseString(
				"{\"display_name\": \"Foraging\", \"category\": \"gathering\"}"));

		LifepathContent.registerAll("skill", files,
				SkillDefinition.SkillDefinitionFile.CODEC, SkillDefinition::fromFile,
				LifepathContent.skills());

		assertEquals(java.util.Optional.of(
						new ResourceLocation("lifepath", "textures/gui/skill/mining.png")),
				LifepathContent.skills().get(new ResourceLocation("lifepath", "mining")).icon());
		assertTrue(LifepathContent.skills().get(new ResourceLocation("lifepath", "foraging"))
				.icon().isEmpty());
	}

	@Test
	void malformedIconWarnsButFileLoads() {
		Map<ResourceLocation, com.google.gson.JsonElement> files = new LinkedHashMap<>();
		files.put(new ResourceLocation("lifepath", "mining"), JsonParser.parseString(
				"{\"display_name\": \"Mining\", \"category\": \"gathering\", \"icon\": \"bad icon!!\"}"));

		int loaded = LifepathContent.registerAll("skill", files,
				SkillDefinition.SkillDefinitionFile.CODEC, SkillDefinition::fromFile,
				LifepathContent.skills());

		assertEquals(1, loaded);
		assertTrue(LifepathContent.skills().get(new ResourceLocation("lifepath", "mining"))
				.icon().isEmpty());

		var report = LifepathContent.validateAll();
		assertTrue(report.issues().stream().anyMatch(i ->
				i.severity() == com.dwurdy.lifepath.registry.ValidationReport.Severity.WARN
						&& i.field().equals("icon")
						&& i.file().equals(new ResourceLocation("lifepath", "mining"))));
	}
}
