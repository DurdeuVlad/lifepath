package com.dwurdy.lifepath.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.toml.TomlParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The real settings, not a sample: an update keeps every value a server had,
 * and the handbook names every key with its true default and limits.
 */
class LifepathSettingsTest {
	private static final Path HANDBOOK = Path.of("..", "docs", "CONFIGURATION.md");

	private static final int VALUES_IN_132 = 88;

	@TempDir
	Path dir;

	@BeforeEach
	void define() {
		LifepathConfig.resetForTests();
		LifepathSettings.define();
	}

	@AfterEach
	void reset() {
		LifepathConfig.resetForTests();
	}

	@Test
	void standardDefaultsAreThoseOf132() throws Exception {
		LifepathConfig.loadAll(dir);
		assertSameValues("defaults-1.3.2-standard.toml");
	}

	@Test
	void hardcoreDefaultsAreThoseOf132() throws Exception {
		Files.writeString(dir.resolve("general.toml"), "profile = \"hardcore\"\n");
		LifepathConfig.loadAll(dir);
		assertSameValues("defaults-1.3.2-hardcore.toml");
	}

	/** The files hold what a 1.3.2 server wrote, one table per config file. */
	private void assertSameValues(String resource) throws Exception {
		try (var in = new InputStreamReader(
				getClass().getResourceAsStream("/config/" + resource), StandardCharsets.UTF_8)) {
			var old = new TomlParser().parse(in);
			int checked = 0;
			for (var file : LifepathConfig.specs().keySet()) {
				com.electronwill.nightconfig.core.Config table = old.get(file.getPath());
				if (table == null) {
					assertTrue(List.of("selection", "diets").contains(file.getPath()),
							file.getPath() + " missing in " + resource);
					continue;
				}
				for (var line : table.entrySet()) {
					assertEquals(String.valueOf((Object) line.getValue()),
							String.valueOf(LifepathConfig.values(file).get(line.getKey())),
							file.getPath() + "." + line.getKey());
					checked++;
				}
			}
			assertEquals(VALUES_IN_132, checked);
		}
	}

	@Test
	void everyDefaultIsAllowed() {
		for (var spec : LifepathConfig.specs().values()) {
			for (ConfigSpec.Entry entry : spec.entries()) {
				assertTrue(entry.validator().test(entry.defaultValue()), entry.key());
				assertTrue(entry.hardcoreValue() == null
						|| entry.validator().test(entry.hardcoreValue()), entry.key());
				assertTrue(entry.internal() || !entry.allowed().isEmpty(), entry.key());
			}
		}
	}

	@Test
	void handbookDescribesEverySetting() throws Exception {
		String handbook = Files.readString(HANDBOOK);
		List<String> missing = new ArrayList<>();
		LifepathConfig.specs().forEach((file, spec) -> {
			missing.add("## `" + file.getPath() + ".toml`");
			spec.entries().forEach(entry -> missing.add(row(entry)));
		});
		missing.removeIf(handbook::contains);
		assertEquals("", String.join("\n", missing), "docs/CONFIGURATION.md lacks these lines");
	}

	private static String row(ConfigSpec.Entry entry) {
		return "| `" + entry.key() + "` | `" + ConfigSpec.show(entry.defaultValue()) + "`"
				+ (entry.profiled() ? " (hardcore `" + ConfigSpec.show(entry.hardcoreValue()) + "`)" : "")
				+ " | " + (entry.internal() ? "written by the mod" : entry.allowed())
				+ " | " + entry.comment() + " |";
	}

	@Test
	void changedValueIsSavedAndSurvivesARestart() throws Exception {
		LifepathConfig.loadAll(dir);
		assertNull(LifepathConfig.update(LifepathSettings.SKILLS, "mining_xp_multiplier", 2.5));
		assertNull(LifepathConfig.update(LifepathSettings.SELECTION, "disabled_species",
				List.of("vampire")));
		LifepathConfig.loadAll(dir);
		assertEquals(2.5, LifepathConfig.getDouble(LifepathSettings.SKILLS, "mining_xp_multiplier"));
		assertEquals(List.of("vampire"),
				LifepathConfig.get(LifepathSettings.SELECTION, "disabled_species"));
		String text = Files.readString(dir.resolve("skills.toml"));
		assertTrue(text.contains("Multiplies the XP of the mining skill"), "comments are kept");

		assertNull(LifepathConfig.update(LifepathSettings.SKILLS, "mining_xp_multiplier", null));
		assertEquals(1.0, LifepathConfig.getDouble(LifepathSettings.SKILLS, "mining_xp_multiplier"));
	}

	@Test
	void refusedValueChangesNothing() throws Exception {
		LifepathConfig.loadAll(dir);
		String before = Files.readString(dir.resolve("skills.toml"));
		assertEquals("allowed: 0 to 1000",
				LifepathConfig.update(LifepathSettings.SKILLS, "global_xp_multiplier", -1.0));
		assertEquals("allowed: a list of level:blocks, level 0 to 100, blocks 0 to 256",
				LifepathConfig.update(LifepathSettings.SKILLS, "vein_mining_sizes", List.of("20-4")));
		assertEquals("band_expert (60) must be above band_skilled (90)",
				LifepathConfig.update(LifepathSettings.SKILLS, "band_skilled", 90));
		assertTrue(LifepathConfig.update(LifepathConfig.GENERAL, "profile_applied", "hardcore")
				.startsWith("unknown setting"));
		assertEquals(before, Files.readString(dir.resolve("skills.toml")));
	}

	@Test
	void datapackSkillsGetTheirOwnMultiplier() throws Exception {
		LifepathConfig.loadAll(dir);
		assertNull(LifepathConfig.update(LifepathSettings.SKILLS, "alchemy_xp_multiplier", 3));
		LifepathConfig.loadAll(dir);
		assertEquals(3.0, LifepathConfig.getDouble(LifepathSettings.SKILLS, "alchemy_xp_multiplier"));
		assertNull(LifepathConfig.update(LifepathSettings.SKILLS, "alchemy_xp_multiplier", null));
		assertTrue(!Files.readString(dir.resolve("skills.toml")).contains("alchemy"));
	}

	@Test
	void profileCommandRewritesTheRules() {
		LifepathConfig.loadAll(dir);
		assertNull(LifepathConfig.update(LifepathConfig.GENERAL, "profile", "hardcore"));
		assertTrue(LifepathConfig.getBoolean(com.dwurdy.lifepath.skill.SkillGates.CONFIG, "enabled"));
		assertEquals(1.0, LifepathConfig.getDouble(LifepathSettings.SKILLS, "global_xp_multiplier"));
	}
}
