package com.dwurdy.lifepath.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.testsupport.TestSettings;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code /lifepath config} as an admin types it, from a source without a player. */
class ConfigCommandsTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@TempDir
	Path dir;
	private final List<String> answers = new ArrayList<>();
	private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();

	@BeforeEach
	void setUp() {
		TestSettings.load(dir);
		dispatcher.register(ConfigCommands.tree());
	}

	@AfterEach
	void tearDown() {
		LifepathConfig.resetForTests();
	}

	private CommandSourceStack source(int level) {
		CommandSource console = new CommandSource() {
			@Override
			public void sendSystemMessage(Component message) {
				answers.add(message.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		return new CommandSourceStack(console, Vec3.ZERO, Vec2.ZERO, null, level, "Console",
				Component.literal("Console"), null, null);
	}

	private String run(String command) {
		answers.clear();
		try {
			dispatcher.execute(command, source(LifepathPermissions.OPERATOR));
		} catch (CommandSyntaxException e) {
			throw new AssertionError(command, e);
		}
		return String.join("\n", answers);
	}

	@Test
	void setSavesAndSaysSo() {
		String answer = run("config set skills.mining_xp_multiplier 2.5");
		assertEquals("skills.mining_xp_multiplier is now 2.5 (was 1.0). It applies at once and is"
				+ " saved in config/lifepath/skills.toml.", answer);
		LifepathConfig.loadAll(dir);
		assertEquals(2.5, LifepathConfig.getDouble(LifepathSettings.SKILLS, "mining_xp_multiplier"));
		assertTrue(run("config list skills")
				.contains("skills.mining_xp_multiplier = 2.5 (default 1.0)"));
		assertTrue(run("config").contains("1 changed from the default"));
		run("config reset skills.mining_xp_multiplier");
		assertTrue(run("config").contains("0 changed from the default"));
	}

	@Test
	void listsGrowAndShrink() {
		run("config add selection.disabled_species lifepath:vampire");
		run("config add selection.disabled_species pack:*");
		assertEquals(List.of("lifepath:vampire", "pack:*"),
				LifepathConfig.get(LifepathSettings.SELECTION, "disabled_species"));
		assertTrue(run("config add selection.disabled_species pack:*").contains("already has"));
		run("config remove selection.disabled_species lifepath:vampire");
		assertEquals(List.of("pack:*"),
				LifepathConfig.get(LifepathSettings.SELECTION, "disabled_species"));
		run("config set selection.disabled_species none");
		assertEquals(List.of(), LifepathConfig.get(LifepathSettings.SELECTION, "disabled_species"));
		assertTrue(run("config add skills.global_xp_multiplier 3").contains("not a list"));
	}

	@Test
	void unknownIdsAreNamed() {
		assertTrue(run("config add selection.disabled_species vampyre")
				.contains("Nothing that is loaded matches: vampyre"));
		assertTrue(run("config set skills.minning_xp_multiplier 2")
				.contains("Nothing that is loaded matches: minning_xp_multiplier"));
	}

	@Test
	void wrongInputIsExplained() {
		assertTrue(run("config set skills.global_xp_multiplier lots").contains("allowed: 0 to 1000"));
		assertTrue(run("config set skills.global_xp_multiplier 5000").contains("allowed: 0 to 1000"));
		assertTrue(run("config set selection.species_change always")
				.contains("allowed: nobody, operators, everyone"));
		assertTrue(run("config set skills.nothing 1").contains("There is no setting skills.nothing"));
		assertTrue(run("config set general.profile_applied hardcore").contains("There is no setting"));
		assertTrue(run("config set client.hud_scale 2").contains("There is no setting"));
		assertTrue(run("config list nothing").contains("Files: general, character, selection"));
		assertTrue(run("config").contains("0 changed from the default"));
	}

	@Test
	void everySettingRoundTripsThroughTheCommand() {
		LifepathConfig.specs().forEach((file, spec) -> {
			if (file.equals(LifepathConfig.CLIENT)) {
				return;
			}
			spec.entries().stream().filter(entry -> !entry.internal()).forEach(entry -> {
				String name = file.getPath() + "." + entry.key();
				assertTrue(run("config get " + name).contains("Default: "), name);
				Object value = entry.defaultValue();
				String typed = value instanceof List<?> list ? list.isEmpty() ? "none"
						: String.join(",", list.stream().map(String::valueOf).toList())
						: String.valueOf(value);
				assertTrue(run("config set " + name + " " + typed).contains(name + " is now "), name);
			});
		});
		assertTrue(run("config").contains("0 changed from the default"));
	}

	@Test
	void completionOffersKeysAndValues() throws Exception {
		assertEquals(List.of("everyone", "nobody", "operators"),
				suggestions("config set selection.species_change "));
		assertTrue(suggestions("config set selection.species_ch").contains("selection.species_change"));
		assertTrue(suggestions("config add ").stream().allMatch(key -> key.contains("disabled_")
				|| key.startsWith("diets.") || key.equals("skills.vein_mining_sizes")));
	}

	private List<String> suggestions(String text) throws Exception {
		var parsed = dispatcher.parse(text, source(LifepathPermissions.OPERATOR));
		return dispatcher.getCompletionSuggestions(parsed).get().getList().stream()
				.map(suggestion -> suggestion.getText()).toList();
	}

	@Test
	void playersCannotUseIt() {
		assertFalse(dispatcher.getRoot().getChild("config").canUse(source(1)));
		assertTrue(dispatcher.getRoot().getChild("config").canUse(source(2)));
	}

	@Test
	void valuesAreReadStrictly() {
		assertNull(ConfigCommands.parse("yes", true));
		assertNull(ConfigCommands.parse("1.5", 1));
		assertEquals(List.of("a", "b"), ConfigCommands.parse("[\"a\", \"b\"]", List.of()));
	}
}
