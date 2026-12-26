package com.dwurdy.lifepath.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.testsupport.TestSettings;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The part of the API that needs no player; the rest is tried on a server. */
class LifepathApiTest {
	private static final ResourceLocation MINING = LifepathMod.id("mining");
	private static final ResourceLocation COOKING = LifepathMod.id("cooking");
	private static final ResourceLocation ELF = LifepathMod.id("elf");
	private static final ResourceLocation UNKNOWN = LifepathMod.id("nothing_like_this");

	@TempDir
	Path dir;

	@BeforeEach
	void setUp() {
		TestSettings.load(dir);
		clear();
		skill(MINING, "Mining", 100);
		skill(COOKING, "Cooking", 50);
		LifepathContent.species().register(ELF, new SpeciesDefinition(ELF, "Elf",
				Optional.empty(), SpeciesDefinition.Visibility.NORMAL,
				SpeciesDefinition.Selection.OPEN, List.of(), List.of(),
				Map.of(), List.of(), Optional.empty(), Optional.empty(), 1.0));
	}

	@AfterEach
	void tearDown() {
		LifepathConfig.resetForTests();
		clear();
	}

	private static void clear() {
		LifepathContent.skills().clear();
		LifepathContent.species().clear();
	}

	@Test
	void listsAreSortedAndNamesReadable() {
		assertEquals(List.of(COOKING, MINING), LifepathApi.skills());
		assertEquals(List.of(ELF), LifepathApi.species());
		assertEquals("Mining", LifepathApi.skillName(MINING).getString());
		assertEquals("Elf", LifepathApi.speciesName(ELF).getString());
		assertEquals(50, LifepathApi.maxLevel(COOKING));
	}

	@Test
	void unknownContentHasItsIdAsNameAndNoLevels() {
		assertEquals(UNKNOWN.toString(), LifepathApi.skillName(UNKNOWN).getString());
		assertEquals(UNKNOWN.toString(), LifepathApi.specializationName(UNKNOWN).getString());
		assertEquals(0, LifepathApi.maxLevel(UNKNOWN));
	}

	@Test
	void switchedOffContentIsNotThere() {
		TestSettings.set(LifepathSettings.SKILLS, "disabled_skills", List.of(MINING.toString()));
		assertEquals(List.of(COOKING), LifepathApi.skills());
		assertEquals(0, LifepathApi.maxLevel(MINING));
		TestSettings.set(LifepathSettings.SELECTION, "species_enabled", false);
		assertTrue(LifepathApi.species().isEmpty());
	}

	/** Another mod compiles against this class alone, without the rest of Lifepath. */
	@Test
	void signaturesUseNoTypeOfLifepath() {
		for (Method method : LifepathApi.class.getMethods()) {
			Stream.concat(Stream.of(method.getReturnType()), Arrays.stream(method.getParameterTypes()))
					.forEach(type -> assertTrue(!type.getName().startsWith("com.dwurdy"),
							method + " uses " + type));
		}
	}

	private static void skill(ResourceLocation id, String name, int maxLevel) {
		LifepathContent.skills().register(id, new SkillDefinition(id, name,
				SkillDefinition.Category.GATHERING, maxLevel, Optional.empty(), List.of(),
				List.of(), Optional.empty()));
	}
}
