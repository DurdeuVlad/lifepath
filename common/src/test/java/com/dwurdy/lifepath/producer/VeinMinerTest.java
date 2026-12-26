package com.dwurdy.lifepath.producer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.testsupport.TestSettings;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The {@code vein_mining_*} settings. */
class VeinMinerTest {
	@TempDir
	Path dir;

	@BeforeEach
	void setUp() {
		TestSettings.load(dir);
	}

	@AfterEach
	void tearDown() {
		LifepathConfig.resetForTests();
	}

	@Test
	void defaultSizesAreThoseOf132() {
		int[][] expected = {{0, 0}, {19, 0}, {20, 4}, {39, 4}, {40, 8}, {60, 16}, {79, 16}, {80, 32}, {100, 32}};
		for (int[] e : expected) {
			assertEquals(e[1], VeinMiner.capForLevel(e[0]), "level " + e[0]);
		}
	}

	@Test
	void ownSizesInAnyOrder() {
		TestSettings.set(LifepathSettings.SKILLS, "vein_mining_sizes", List.of("50:64", "0:2", "90:0"));
		assertEquals(2, VeinMiner.capForLevel(0));
		assertEquals(64, VeinMiner.capForLevel(89));
		assertEquals(0, VeinMiner.capForLevel(90));
		TestSettings.set(LifepathSettings.SKILLS, "vein_mining_sizes", List.of());
		assertEquals(0, VeinMiner.capForLevel(100));
	}

	@Test
	void sizeEntriesAreChecked() {
		assertTrue(VeinMiner.isSize("100:256"));
		for (String wrong : List.of("101:4", "20:257", "20", "20:", ":4", "a:b", "-1:4", "20:4 ")) {
			assertFalse(VeinMiner.isSize(wrong), wrong);
		}
	}

	@Test
	void poseDecidesWhenAVeinIsTaken() {
		assertTrue(VeinMiner.poseAllows(false));
		assertFalse(VeinMiner.poseAllows(true));
		TestSettings.set(LifepathSettings.SKILLS, "vein_mining_when", "sneaking");
		assertFalse(VeinMiner.poseAllows(false));
		assertTrue(VeinMiner.poseAllows(true));
		TestSettings.set(LifepathSettings.SKILLS, "vein_mining_when", "always");
		assertTrue(VeinMiner.poseAllows(false) && VeinMiner.poseAllows(true));
	}
}
