package com.dwurdy.lifepath.species;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A species change must leave nothing of the old species behind. */
class SpeciesServiceTest {
	private static final ResourceLocation ICEBORN = LifepathMod.id("iceborn");
	private static final ResourceLocation HUMAN = LifepathMod.id("human");
	private static final ResourceLocation TEMPERATURE = LifepathMod.id("temperature");
	private static final ResourceLocation MANA = ResourceLocation.parse("othermod:mana");
	private static final ResourceLocation FREEZE = LifepathMod.id("iceborn_flash_freeze");
	private static final ResourceLocation MARKER = LifepathMod.id("schedule/lifepath/x");

	private PlayerCharacterData data;

	@BeforeEach
	void setUp() throws Exception {
		LifepathContent.species().clear();
		for (ResourceLocation id : new ResourceLocation[] {ICEBORN, HUMAN}) {
			LifepathContent.species().register(id, SpeciesDefinition.fromFile(id,
					SpeciesDefinition.SpeciesDefinitionFile.CODEC.parse(JsonOps.INSTANCE,
							JsonParser.parseString(Files.readString(Path.of(
									"src/main/resources/data/lifepath/species/"
											+ id.getPath() + ".json"))))
							.result().orElseThrow()));
		}
		data = PlayerCharacterData.createDefault();
		data.setSpeciesId(ICEBORN);
		data.setResource(TEMPERATURE, new PlayerCharacterData.ResourceState(100, 0, 100));
		data.setResource(MANA, new PlayerCharacterData.ResourceState(7, 0, 10));
		data.setCooldown(FREEZE, Long.MAX_VALUE);
		data.setCooldown(MARKER, 5L);
		data.setMorph(new PlayerCharacterData.MorphState(LifepathMod.id("fox"), false, 0));
	}

	@AfterEach
	void tearDown() {
		LifepathContent.species().clear();
	}

	@Test
	void changeDropsTheOldMeterCooldownAndMorph() {
		SpeciesService.assign(data, HUMAN);
		assertEquals(HUMAN, data.speciesId());
		assertFalse(data.resources().containsKey(TEMPERATURE));
		assertFalse(data.cooldowns().containsKey(FREEZE));
		assertNull(data.morph());
	}

	@Test
	void changeKeepsForeignMetersAndEngineMarkers() {
		SpeciesService.assign(data, HUMAN);
		assertTrue(data.resources().containsKey(MANA));
		assertTrue(data.cooldowns().containsKey(MARKER));
	}

	@Test
	void ownMeterSurvivesTheCleanup() {
		SpeciesService.dropForeignResources(data);
		assertEquals(100, data.resources().get(TEMPERATURE).current());
	}
}
