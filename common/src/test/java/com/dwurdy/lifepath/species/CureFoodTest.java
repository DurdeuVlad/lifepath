package com.dwurdy.lifepath.species;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.condition.ConditionService;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.content.ConditionDefinition;
import com.dwurdy.lifepath.content.DietDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The shipped cures reach every diet: until 1.5.1 a vampire was refused its own cure. */
class CureFoodTest {
	private static final Path DATA = Path.of("src/main/resources/data/lifepath");
	private static final ResourceLocation VAMPIRISM = LifepathMod.id("vampirism");
	private static final ResourceLocation LYCANTHROPY = LifepathMod.id("lycanthropy");

	@TempDir
	Path dir;

	private PlayerCharacterData data;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@BeforeEach
	void load() throws Exception {
		clear();
		LifepathSettings.define();
		LifepathConfig.loadAll(dir);
		data = PlayerCharacterData.createDefault();
		for (ResourceLocation id : List.of(VAMPIRISM, LYCANTHROPY)) {
			LifepathContent.conditions().register(id, ConditionDefinition.fromFile(id,
					decode("condition", id, ConditionDefinition.ConditionFile.CODEC)));
		}
		for (String diet : List.of("blood", "necrophage", "ferrovore", "herbivore")) {
			ResourceLocation id = LifepathMod.id(diet);
			LifepathContent.diets().register(id, DietDefinition.fromFile(id,
					decode("diet", id, DietDefinition.DietFile.CODEC)));
		}
		for (String species : List.of("undead", "automaton", "anima")) {
			ResourceLocation id = LifepathMod.id(species);
			LifepathContent.species().register(id, SpeciesDefinition.fromFile(id,
					decode("species", id, SpeciesDefinition.SpeciesDefinitionFile.CODEC)));
		}
	}

	@AfterEach
	void clear() {
		LifepathConfig.resetForTests();
		LifepathContent.conditions().clear();
		LifepathContent.diets().clear();
		LifepathContent.species().clear();
	}

	private static <T> T decode(String domain, ResourceLocation id, Codec<T> codec) throws Exception {
		return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(
				DATA.resolve(domain).resolve(id.getPath() + ".json")))).result().orElseThrow();
	}

	private boolean allows(Item item) {
		return DietService.allows(data, new ItemStack(item));
	}

	@Test
	void vampiresMayEatTheirCureAndStillNoBread() {
		assertTrue(ConditionService.acquire(data, null, VAMPIRISM, 0L));
		assertTrue(allows(Items.GOLDEN_APPLE));
		assertFalse(allows(Items.ENCHANTED_GOLDEN_APPLE));
		assertFalse(allows(Items.BREAD));
	}

	@Test
	void everyDietLetsTheLycanthropyCureThrough() {
		for (String species : List.of("undead", "automaton", "anima")) {
			data = PlayerCharacterData.createDefault();
			data.setSpeciesId(LifepathMod.id(species));
			assertEquals(species.equals("anima"), allows(Items.ENCHANTED_GOLDEN_APPLE), species);
			assertTrue(ConditionService.acquire(data, null, LYCANTHROPY, 0L));
			assertTrue(allows(Items.ENCHANTED_GOLDEN_APPLE), species);
		}
		// Both illnesses at once: the vampire's menu replaces that of the species.
		assertTrue(ConditionService.acquire(data, null, VAMPIRISM, 0L));
		assertTrue(allows(Items.ENCHANTED_GOLDEN_APPLE));
		assertTrue(allows(Items.GOLDEN_APPLE));
	}

	@Test
	void aCureIsRefusedAgainOnceTheIllnessIsGone() {
		data.setSpeciesId(LifepathMod.id("undead"));
		ConditionService.acquire(data, null, LYCANTHROPY, 0L);
		ConditionService.cure(data, null, LYCANTHROPY);
		assertFalse(allows(Items.ENCHANTED_GOLDEN_APPLE));
	}

	@Test
	void anOwnerCanForbidTheCure() {
		ConditionService.acquire(data, null, VAMPIRISM, 0L);
		assertNull(LifepathConfig.update(LifepathSettings.DIETS, "vampire_forbidden_foods",
				List.of("minecraft:golden_apple")));
		assertFalse(allows(Items.GOLDEN_APPLE));
	}
}
