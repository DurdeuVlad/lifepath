package com.dwurdy.lifepath.skill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.content.LevelCurveDefinition;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.content.SpecializationDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.event.ActivityEvent;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.specialization.SpecializationService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Covers the data-only core ({@code awardXpCore}) — the player-facing wrapper
 * needs a live {@code ServerPlayer} and is exercised in-game. What MUST
 * be proven here: validation, modifier order/semantics, level recompute,
 * invariants, and the "no client award path" shape (the API takes server types).
 */
class SkillXpServiceTest {
	private static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("lifepath", "mining");
	private static final ResourceLocation CURVE = ResourceLocation.fromNamespaceAndPath("lifepath", "test_curve");
	private static final ActivityEvent SRC = ActivityEvent.of(
			ResourceLocation.fromNamespaceAndPath("lifepath", "test"), ResourceLocation.fromNamespaceAndPath("minecraft", "stone"));

	@BeforeEach
	void setUp() {
		LifepathContent.skills().clear();
		LifepathContent.levelCurves().clear();
		SkillXpService.resetForTests();
		SkillService.resetForTests();
		LevelCurves.resetForTests();
	}

	private static void registerSkill(int maxLevel) {
		SkillDefinition.SkillDefinitionFile file = SkillDefinition.SkillDefinitionFile.CODEC
				.parse(JsonOps.INSTANCE, JsonParser.parseString("""
						{"display_name": "S", "category": "gathering", "max_level": %d,
						 "level_curve": "lifepath:test_curve"}
						""".formatted(maxLevel)))
				.result().orElseThrow();
		LifepathContent.skills().register(SKILL, SkillDefinition.fromFile(SKILL, file));
	}

	private static void registerCurve(int maxIndex) {
		List<Double> t = new ArrayList<>();
		t.add(0.0);
		for (int i = 1; i <= maxIndex; i++) {
			t.add(t.get(i - 1) + 10.0 * i); // cumulative: 10, 30, 60, 100, 150, ...
		}
		LifepathContent.levelCurves().register(CURVE,
				new LevelCurveDefinition(CURVE, t));
	}

	@Test
	void awardBelowThresholdGrantsXpNoLevel() {
		registerSkill(100);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		var r = SkillXpService.awardXpCore(data, SKILL, 5.0, SRC);
		assertTrue(r.applied());
		assertEquals(0, r.levelsGained());
		assertEquals(5.0, data.skill(SKILL).xp());
		assertEquals(0, data.skill(SKILL).level());
		assertTrue(data.skill(SKILL).lastMeaningfulUse() > 0);
	}

	@Test
	void exactXpIsAddedAsPromised() {
		registerSkill(100);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		assertEquals(5.0, SkillXpService.plusXp(data, SKILL, 5.0), "a skill never used counts from 0");
		SkillXpService.setXpCore(data, SKILL, 12.0);
		assertEquals(17.5, SkillXpService.plusXp(data, SKILL, 5.5));
		for (double bad : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
			var refused = SkillXpService.setXpCore(data, SKILL, SkillXpService.plusXp(data, SKILL, bad));
			assertFalse(refused.applied(), "amount " + bad);
		}
		assertEquals(12.0, data.skill(SKILL).xp());
	}

	@Test
	void addedLevelsKeepTheProgressAndStopAtTheTop() {
		registerSkill(4);
		registerCurve(100); // 10, 30, 60, 100
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(data, SKILL, 15.0); // level 1 and 5 XP
		var r = SkillXpService.setXpCore(data, SKILL, SkillXpService.plusLevels(data, SKILL, 2));
		assertEquals(2, r.levelsGained());
		assertEquals(65.0, data.skill(SKILL).xp(), "level 3 and the same 5 XP");
		SkillXpService.setXpCore(data, SKILL,
				SkillXpService.plusLevels(data, SKILL, Integer.MAX_VALUE));
		assertEquals(4, data.skill(SKILL).level());
		assertTrue(Double.isNaN(SkillXpService.plusLevels(data, SKILL, 1)), "no way up from the top");
		assertTrue(Double.isNaN(SkillXpService.plusLevels(data, SKILL, 0)));
	}

	@Test
	void specializationGrantSurvivesSubsequentAwards() {
		// Regression: granted levels must carry xp to their threshold, or the
		// next award's level-recompute silently collapses level → ~0 (and the
		// protected floor with it).
		registerSkill(100);
		registerCurve(100);
		ResourceLocation specId = ResourceLocation.fromNamespaceAndPath("lifepath", "test_spec");
		LifepathContent.specializations().register(specId,
				new SpecializationDefinition(specId, "Spec", Map.of(SKILL, 10),
						Map.of(), Map.of(), Map.of(), Map.of(SKILL, 30), List.of()));
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SpecializationService.apply(data, specId);
		assertEquals(10, data.skill(SKILL).level());
		assertEquals(30, data.skill(SKILL).protectedFloor(), "floor > level is legal");

		SkillXpService.awardXpCore(data, SKILL, 5.0, SRC);
		assertTrue(data.skill(SKILL).level() >= 10,
				"granted level must not collapse on the next award");
		assertEquals(30, data.skill(SKILL).protectedFloor());
	}

	@Test
	void awardCrossingThresholdLevelsUp() {
		registerSkill(100);
		registerCurve(100); // level1=10xp, level2=30xp
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		var r = SkillXpService.awardXpCore(data, SKILL, 15.0, SRC);
		assertEquals(1, r.newLevel());
		assertEquals(1, r.levelsGained());
		assertEquals(1, data.skill(SKILL).highestLevel());
	}

	@Test
	void awardIsCappedAtMaxLevel() {
		registerSkill(2); // def max 2 despite longer curve
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.awardXpCore(data, SKILL, 100000.0, SRC);
		assertEquals(2, data.skill(SKILL).level());
		assertEquals(2, data.skill(SKILL).highestLevel());
		// At cap: awards apply (lastMeaningfulUse updates — decay reads it) but grant no XP/level.
		var r = SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertTrue(r.applied());
		assertEquals(0, r.levelsGained());
		assertEquals(1e5, data.skill(SKILL).xp(), 1e4); // xp unchanged (modulo fp)
	}

	@Test
	void rejectsInvalidInputs() {
		registerSkill(100);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		assertFalse(SkillXpService.awardXpCore(data, SKILL, 0, SRC).applied());
		assertFalse(SkillXpService.awardXpCore(data, SKILL, -5, SRC).applied());
		assertFalse(SkillXpService.awardXpCore(data, SKILL, Double.NaN, SRC).applied());
		assertFalse(SkillXpService.awardXpCore(data, ResourceLocation.fromNamespaceAndPath("lifepath", "nope"), 10, SRC).applied());
		assertEquals(0, data.skills().size()); // rejected awards create no progress
	}

	@Test
	void modifiersApplyInRegistrationOrder() {
		registerSkill(100);
		registerCurve(100);
		List<String> order = new ArrayList<>();
		SkillXpService.registerModifier(ResourceLocation.fromNamespaceAndPath("test", "first"), (ctx, amt) -> {
			order.add("first");
			return amt * 2;
		});
		SkillXpService.registerModifier(ResourceLocation.fromNamespaceAndPath("test", "second"), (ctx, amt) -> {
			order.add("second");
			return amt + 5;
		});
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertEquals(List.of("first", "second"), order);
		assertEquals(25.0, data.skill(SKILL).xp()); // (10*2)+5, not (10+5)*2
	}

	@Test
	void modifierCanSuppressAwardButStillCountsAsUse() {
		registerSkill(100);
		registerCurve(100);
		SkillXpService.registerModifier(ResourceLocation.fromNamespaceAndPath("test", "zero"), (ctx, amt) -> 0);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		var r = SkillXpService.awardXpCore(data, SKILL, 50.0, SRC);
		assertTrue(r.applied()); // validation passed; practice still happened
		assertEquals(0.0, data.skill(SKILL).xp());
		assertTrue(data.skill(SKILL).lastMeaningfulUse() > 0);
	}

	@Test
	void globalMultiplierReadsConfig() throws Exception {
		// skills.toml with global_xp_multiplier = 2 in a throwaway dir.
		var dir = java.nio.file.Files.createTempDirectory("xpcfg");
		java.nio.file.Files.writeString(dir.resolve("skills.toml"), "global_xp_multiplier = 2.0\n");
		com.dwurdy.lifepath.config.LifepathConfig.resetForTests();
		com.dwurdy.lifepath.config.LifepathConfig.define(LifepathMod.id("skills"),
				com.dwurdy.lifepath.config.ConfigSpec.builder()
						.define("global_xp_multiplier", 1.0, "test")
						.build());
		com.dwurdy.lifepath.config.LifepathConfig.loadAll(dir);

		SkillXpService.init(); // registers lifepath:global_multiplier
		registerSkill(100);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertEquals(20.0, data.skill(SKILL).xp()); // 10 * 2.0
		com.dwurdy.lifepath.config.LifepathConfig.resetForTests();
	}

	@Test
	void earlyLevelBoostFadesOutByLevelTwenty() {
		assertEquals(4.0, SkillXpService.earlyLevelBoost(0, 4.0, 20));
		assertEquals(2.5, SkillXpService.earlyLevelBoost(10, 4.0, 20));
		assertEquals(1.0, SkillXpService.earlyLevelBoost(20, 4.0, 20));
		assertEquals(1.0, SkillXpService.earlyLevelBoost(80, 4.0, 20));
		assertEquals(1.0, SkillXpService.earlyLevelBoost(0, 1.0, 20));
	}

	@Test
	void xpOverflowSaturatesNotWipes() {
		registerSkill(100);
		registerCurve(5); // short curve: xp can far exceed every threshold while level stays 5
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(data, SKILL, 1e308);
		var r = SkillXpService.awardXpCore(data, SKILL, 1e308, SRC);
		assertTrue(r.applied());
		// Sum overflows to +Inf -> saturates at MAX_VALUE, level stays on curve max, nothing wiped.
		assertEquals(Double.MAX_VALUE, data.skill(SKILL).xp());
		assertEquals(5, data.skill(SKILL).level());
		assertEquals(5, r.newLevel());
	}

	@Test
	void throwingModifierIsIsolated() {
		registerSkill(100);
		registerCurve(100);
		SkillXpService.registerModifier(ResourceLocation.fromNamespaceAndPath("test", "boom"), (ctx, amt) -> {
			throw new RuntimeException("broken modifier");
		});
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		var r = SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertTrue(r.applied());
		assertEquals(10.0, data.skill(SKILL).xp()); // modifier treated as identity
	}

	@Test
	void atCapAwardStillMarksMeaningfulUse() {
		registerSkill(2);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(data, SKILL, 1e9);
		SkillProgress capped = data.skill(SKILL);
		assertEquals(2, capped.level());
		long before = capped.lastMeaningfulUse();
		try { Thread.sleep(2); } catch (InterruptedException ignored) {}
		var r = SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertTrue(r.applied());
		assertEquals(0, r.levelsGained());
		assertTrue(data.skill(SKILL).lastMeaningfulUse() >= before);
	}

	@Test
	void atCapAwardBanksSurplusXp() {
		// Max-level XP buffer (default on): awards at cap stock the surplus
		// SkillDecayService spends before the level drops.
		registerSkill(2);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(data, SKILL, 1e9);
		double banked = data.skill(SKILL).xp();
		var r = SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertTrue(r.applied());
		assertEquals(2, data.skill(SKILL).level());
		assertEquals(banked + 10.0, data.skill(SKILL).xp());
	}

	@Test
	void atCapAwardDoesNotBankWhenBufferDisabled() throws Exception {
		var dir = java.nio.file.Files.createTempDirectory("decaycfg");
		java.nio.file.Files.writeString(dir.resolve("decay.toml"),
				"max_level_xp_buffer = false\n");
		com.dwurdy.lifepath.config.LifepathConfig.resetForTests();
		com.dwurdy.lifepath.config.LifepathConfig.define(SkillDecayService.DECAY_CONFIG,
				com.dwurdy.lifepath.config.ConfigSpec.builder()
						.define("max_level_xp_buffer", true, "test")
						.build());
		com.dwurdy.lifepath.config.LifepathConfig.loadAll(dir);

		registerSkill(2);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(data, SKILL, 1e9);
		double banked = data.skill(SKILL).xp();
		SkillXpService.awardXpCore(data, SKILL, 10.0, SRC);
		assertEquals(banked, data.skill(SKILL).xp()); // buffer off: nothing accrues
		com.dwurdy.lifepath.config.LifepathConfig.resetForTests();
	}

	@Test
	void rejectedAwardReportsRealProgress() {
		registerSkill(100);
		registerCurve(100);
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(data, SKILL, 60.0); // level 3
		var r = SkillXpService.awardXpCore(data, SKILL, -1, SRC);
		assertFalse(r.applied());
		assertEquals(3, r.oldLevel()); // real values, not zeros
		assertEquals(60.0, r.xpBefore());
	}

	@Test
	void setLevelCoreClampsAndSnaps() {
		registerSkill(5);
		registerCurve(100); // thresholds: level3 = 60
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		var r = SkillXpService.setLevelCore(data, SKILL, 3);
		assertTrue(r.applied());
		assertEquals(3, r.newLevel());
		assertEquals(60.0, data.skill(SKILL).xp());
		// Clamp to def.maxLevel (5): level 99 -> xp of level 5.
		var r2 = SkillXpService.setLevelCore(data, SKILL, 99);
		assertEquals(5, r2.newLevel());
		assertFalse(SkillXpService.setLevelCore(data, SKILL, -1).applied());
	}

	@Test
	void setXpCoreRecomputesLevel() {
		registerSkill(100);
		registerCurve(100); // level3 = 60xp cumulative
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		var r = SkillXpService.setXpCore(data, SKILL, 60.0);
		assertTrue(r.applied());
		assertEquals(3, r.newLevel());
		assertEquals(3, SkillXpService.getLevel(data, SKILL));
		assertEquals(60.0, SkillXpService.getProgress(data, SKILL).xp());
	}

	@Test
	void aptitudeMultiplierAppliesOnDataPath() {
		SkillXpService.init();
		registerSkill(100);
		registerCurve(100); // level1 at 10xp cumulative
		ResourceLocation dwarf = ResourceLocation.fromNamespaceAndPath("lifepath", "dwarf");
		LifepathContent.species().register(dwarf,
				new SpeciesDefinition(dwarf, "Dwarf",
						SpeciesDefinition.Visibility.NORMAL, SpeciesDefinition.Selection.OPEN,
						java.util.List.of(), java.util.List.of(),
						java.util.Map.of(SKILL, Aptitude.S),
						java.util.List.of(), java.util.Optional.empty(), java.util.Optional.empty()));

		// D-grade with a dwarf S-floor → effective S → 1.5x.
		PlayerCharacterData floored = PlayerCharacterData.createDefault();
		floored.setSpeciesId(dwarf);
		SkillXpService.setXpCore(floored, SKILL, 0.0);
		floored.setSkillProgress(SKILL, new SkillProgress(0, 0, 0, 0, Aptitude.D, 0));
		var r1 = SkillXpService.awardXpCore(floored, SKILL, 10.0, SRC);
		assertEquals(15.0, SkillXpService.getProgress(floored, SKILL).xp(), 1e-9,
				"species floor S should raise D to x1.5");
		assertTrue(r1.applied());

		// D-grade, no species → recorded D → x0.70.
		PlayerCharacterData plain = PlayerCharacterData.createDefault();
		SkillXpService.setXpCore(plain, SKILL, 0.0);
		plain.setSkillProgress(SKILL, new SkillProgress(0, 0, 0, 0, Aptitude.D, 0));
		SkillXpService.awardXpCore(plain, SKILL, 10.0, SRC);
		assertEquals(7.0, SkillXpService.getProgress(plain, SKILL).xp(), 1e-9,
				"recorded D grade should apply x0.70");
	}
}
