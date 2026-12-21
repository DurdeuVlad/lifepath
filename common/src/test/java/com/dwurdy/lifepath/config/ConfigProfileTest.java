package com.dwurdy.lifepath.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code general.toml profile} picks the rule set. The promise under test: a
 * new install gets {@code standard}, an update never changes a running world,
 * and switching rewrites only the keys that depend on the profile.
 */
class ConfigProfileTest {
	private static final ResourceLocation RULES = LifepathMod.id("rules");

	@TempDir
	Path dir;

	@BeforeEach
	void define() {
		LifepathConfig.resetForTests();
		LifepathConfig.define(LifepathConfig.GENERAL, ConfigSpec.builder()
				.define(LifepathConfig.PROFILE, LifepathConfig.STANDARD,
						LifepathConfig::isProfile, "rule set")
				.define(LifepathConfig.PROFILE_APPLIED, LifepathConfig.STANDARD,
						LifepathConfig::isProfile, "bookkeeping")
				.define("debug_logging", false, "toggle")
				.build());
		LifepathConfig.define(RULES, ConfigSpec.builder()
				.defineProfiled("gates", false, true, v -> true, "profiled")
				.define("size", 7, "same in both profiles")
				.build());
	}

	@AfterEach
	void reset() {
		LifepathConfig.resetForTests();
	}

	private void write(String file, String text) throws Exception {
		Files.writeString(dir.resolve(file), text);
	}

	private static String profile() {
		return LifepathConfig.getString(LifepathConfig.GENERAL, LifepathConfig.PROFILE);
	}

	@Test
	void newInstallIsStandard() {
		LifepathConfig.loadAll(dir);
		assertEquals("standard", profile());
		assertFalse(LifepathConfig.getBoolean(RULES, "gates"));
	}

	@Test
	void configFromBeforeProfilesKeepsItsRules() throws Exception {
		write("general.toml", "debug_logging = true\n");
		LifepathConfig.loadAll(dir);
		assertEquals("hardcore", profile());
		assertTrue(LifepathConfig.getBoolean(RULES, "gates"));
		assertTrue(LifepathConfig.getBoolean(LifepathConfig.GENERAL, "debug_logging"));

		// and stays that way on the next start, now that the key is written.
		LifepathConfig.loadAll(dir);
		assertEquals("hardcore", profile());
		assertTrue(LifepathConfig.getBoolean(RULES, "gates"));
	}

	@Test
	void switchingRewritesOnlyProfiledKeys() throws Exception {
		LifepathConfig.loadAll(dir);
		write("rules.toml", "gates = false\nsize = 99\n");
		write("general.toml", "profile = \"hardcore\"\nprofile_applied = \"standard\"\ndebug_logging = false\n");
		LifepathConfig.reload();
		assertTrue(LifepathConfig.getBoolean(RULES, "gates"));
		assertEquals(99, LifepathConfig.getInt(RULES, "size"));
		assertEquals("hardcore", LifepathConfig.getString(
				LifepathConfig.GENERAL, LifepathConfig.PROFILE_APPLIED));
	}

	@Test
	void handEditedKeySurvivesRestartsWithoutASwitch() throws Exception {
		LifepathConfig.loadAll(dir);
		write("rules.toml", "gates = true\nsize = 7\n");
		LifepathConfig.reload();
		LifepathConfig.reload();
		assertEquals("standard", profile());
		assertTrue(LifepathConfig.getBoolean(RULES, "gates"));
	}

	@Test
	void packThatShipsOnlyTheProfileGetsItsRules() throws Exception {
		write("general.toml", "profile = \"hardcore\"\n");
		LifepathConfig.loadAll(dir);
		assertEquals("hardcore", profile());
		assertTrue(LifepathConfig.getBoolean(RULES, "gates"));
	}

	@Test
	void unknownProfileKeepsTheOneInUse() throws Exception {
		write("general.toml", "profile = \"hardcor\"\nprofile_applied = \"hardcore\"\n");
		LifepathConfig.loadAll(dir);
		assertEquals("hardcore", profile());
		assertTrue(LifepathConfig.getBoolean(RULES, "gates"));
	}
}
