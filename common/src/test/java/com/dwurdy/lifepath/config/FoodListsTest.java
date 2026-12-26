package com.dwurdy.lifepath.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What an owner writes into diets.toml decides before the diet's own menu does. */
class FoodListsTest {
	private static final ResourceLocation VAMPIRE = LifepathMod.id("blood");
	private static final ResourceLocation UNDEAD = LifepathMod.id("necrophage");

	@TempDir
	Path dir;

	@BeforeEach
	void load() {
		LifepathConfig.resetForTests();
		LifepathSettings.define();
		LifepathConfig.loadAll(dir);
	}

	@AfterEach
	void reset() {
		LifepathConfig.resetForTests();
	}

	private static Boolean verdict(ResourceLocation diet, String item) {
		return FoodLists.verdict(diet, ResourceLocation.parse(item), null);
	}

	private static void set(String key, String... entries) {
		assertNull(LifepathConfig.update(LifepathSettings.DIETS, key, List.of(entries)));
	}

	@Test
	void emptyListsLeaveTheMenuAlone() {
		assertNull(verdict(VAMPIRE, "minecraft:beef"));
		assertNull(verdict(UNDEAD, "minecraft:bread"));
	}

	@Test
	void listsApplyAtOnceAndOnlyToTheirOwnDiet() {
		set("vampire_extra_foods", "bread", "alexsmobs:*");
		assertEquals(true, verdict(VAMPIRE, "minecraft:bread"));
		assertEquals(true, verdict(VAMPIRE, "alexsmobs:moose_ribs"));
		assertNull(verdict(VAMPIRE, "minecraft:apple"));
		assertNull(verdict(UNDEAD, "minecraft:bread"));
		assertNull(verdict(LifepathMod.id("herbivore"), "minecraft:bread"));
		set("vampire_extra_foods");
		assertNull(verdict(VAMPIRE, "minecraft:bread"));
	}

	@Test
	void forbiddenWinsOverExtra() {
		set("undead_extra_foods", "*");
		set("undead_forbidden_foods", "minecraft:beef");
		assertEquals(false, verdict(UNDEAD, "minecraft:beef"));
		assertEquals(true, verdict(UNDEAD, "minecraft:bread"));
	}

	/** 1.5.0 asked for c:foods/raw_meats only, a name that most mods don't fill. */
	@Test
	void shippedMenusReachTheCommonRawMeatTag() throws Exception {
		String data = "/data/lifepath/";
		assertTrue(text(data + "diet/blood.json").contains("\"#lifepath:vampire_foods\""));
		assertTrue(text(data + "tags/item/vampire_foods.json").contains("\"#lifepath:raw_meats\""));
		assertTrue(text(data + "tags/item/undead_foods.json").contains("\"#lifepath:raw_meats\""));
		assertTrue(text(data + "tags/item/raw_meats.json").contains("\"#c:foods/raw_meat\""));
	}

	private static String text(String resource) throws Exception {
		try (var in = FoodListsTest.class.getResourceAsStream(resource)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void entriesAreChecked() {
		assertTrue(FoodLists.isEntry("#c:foods/raw_meat"));
		assertTrue(FoodLists.isEntry("alexsmobs:*"));
		assertTrue(FoodLists.isEntry("*"));
		assertFalse(FoodLists.isEntry("#c:*"));
		assertFalse(FoodLists.isEntry("Raw Beef"));
		assertFalse(FoodLists.isEntry(""));
		assertNotNull(LifepathConfig.update(LifepathSettings.DIETS, "undead_extra_foods",
				List.of("Raw Beef")));
	}
}
