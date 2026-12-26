package com.dwurdy.lifepath.skill;

import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.testsupport.TestSettings;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.config.ConfigSpec;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.content.GateDefinition;
import com.dwurdy.lifepath.network.s2c.GateSyncPayload;
import com.dwurdy.lifepath.registry.LifepathContent;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code gates.toml} must reach both the server's checks and the client preview. */
class GateConfigTest {
	private static final ResourceLocation ORES = LifepathMod.id("ores");
	private static final ResourceLocation PICKS = LifepathMod.id("picks");

	@TempDir
	Path dir;

	@BeforeEach
	void setUp() {
		LifepathConfig.resetForTests();
		LifepathContent.gates().clear();
		LifepathContent.gates().register(LifepathMod.id("mining"), gate());
	}

	@AfterEach
	void tearDown() {
		LifepathConfig.resetForTests();
		LifepathContent.gates().clear();
	}

	private static GateDefinition gate() {
		return new GateDefinition(LifepathMod.id("mining"), LifepathMod.id("mining"),
				Map.of(ORES, 30), Map.of(PICKS, 60), Map.of(), Map.of(), Map.of());
	}

	private void load(String toml) throws Exception {
		LifepathConfig.define(SkillGates.CONFIG, ConfigSpec.builder()
				.define("enabled", true, "").define("break", true, "")
				.define("use", true, "").define("level_multiplier", 1.0, "").build());
		Files.writeString(dir.resolve("gates.toml"), toml);
		LifepathConfig.loadAll(dir);
	}

	@Test
	void masterSwitchRemovesEveryGate() throws Exception {
		load("enabled = false\n");
		assertTrue(SkillGates.effectiveGates().isEmpty());
		assertFalse(SkillGates.enabled("break"));
	}

	@Test
	void perActionSwitchAndLevelScale() throws Exception {
		load("enabled = true\nbreak = false\nuse = true\nlevel_multiplier = 0.5\n");
		GateDefinition effective = SkillGates.effectiveGates().get(0);
		assertTrue(effective.breakGates().isEmpty());
		assertEquals(Map.of(PICKS, 30), effective.useGates());
	}

	@Test
	void scaledLevelStaysReachable() throws Exception {
		load("level_multiplier = 2.0\n");
		assertEquals(100, SkillGates.scaledLevel(70));
	}

	@Test
	void ownMiningSpeedReachesTheClientAsAGateItCanIgnore() {
		TestSettings.load(dir);
		TestSettings.set(SkillGates.CONFIG, "enabled", true);
		assertEquals(1, SkillGates.effectiveGates().size(), "the default needs no extra entry");
		TestSettings.set(SkillGates.CONFIG, "low_level_mining_speed", 0.5);
		List<GateDefinition> sent = SkillGates.effectiveGates();
		assertEquals(2, sent.size());
		assertEquals(Map.of(LifepathMod.id("engine/mining_speed"), 500), sent.get(1).breakGates());
	}

	@Test
	void disabledSkillHasNoGates() {
		TestSettings.load(dir);
		TestSettings.set(SkillGates.CONFIG, "enabled", true);
		TestSettings.set(LifepathSettings.SKILLS, "disabled_skills", List.of("mining"));
		assertTrue(SkillGates.effectiveGates().isEmpty());
	}

	@Test
	void payloadRoundTrips() {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
				Unpooled.buffer(), RegistryAccess.EMPTY);
		GateSyncPayload sent = new GateSyncPayload(List.of(gate()));
		GateSyncPayload.PACKET_CODEC.encode(buf, sent);
		assertEquals(sent, GateSyncPayload.PACKET_CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	/**
	 * A skill whose only training tool needs that same skill can never leave
	 * level 0. These three are the only vanilla way to train theirs.
	 */
	@Test
	void trainingToolsAreNeverGated() throws Exception {
		try (Stream<Path> tags = Files.walk(
				Path.of("src/main/resources/data/lifepath/tags/item"))) {
			for (Path tag : tags.filter(p -> p.toString().contains("_tier_")).toList()) {
				String json = Files.readString(tag);
				for (String tool : List.of("fishing_rod", "bow", "brewing_stand")) {
					assertFalse(json.contains("\"minecraft:" + tool + "\""),
							tag + " gates minecraft:" + tool);
				}
			}
		}
	}
}
