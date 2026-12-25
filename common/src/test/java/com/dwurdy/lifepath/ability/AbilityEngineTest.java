package com.dwurdy.lifepath.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.ability.AbilityEngine.Outcome;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.content.AbilityDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * M4-1 engine contract: all three trigger kinds execute end-to-end on
 * data-defined abilities, active activation is fully server-validated, and a
 * new species mechanic is expressible as pure composition — no Java per
 * ability. Vocabulary primitives here are test-registered stand-ins; the real
 * condition/action vocabularies land in M4-2/M4-3.
 */
class AbilityEngineTest {
	private static final ResourceLocation SPECIES = LifepathMod.id("test_species");
	private static final ResourceLocation ABILITY = LifepathMod.id("test_ability");
	private static final ResourceLocation EVENT_TYPE = LifepathMod.id("mine_block");

	private AtomicInteger fired;

	@BeforeEach
	void setUp() {
		LifepathContent.abilities().clear();
		LifepathContent.species().clear();
		LifepathContent.specializations().clear();
		AbilityVocabulary.resetForTests();
		fired = new AtomicInteger();
		// Test vocabulary: a flag-flipping action + a param-controlled condition.
		AbilityVocabulary.registerAction(LifepathMod.id("test_fire"),
				(target, ctx, params) -> fired.incrementAndGet());
		AbilityVocabulary.registerTarget(LifepathMod.id("self"), (ctx, params) ->
				List.of(new AbilityVocabulary.TargetContext(null, ctx.data())));
		AbilityVocabulary.registerCondition(LifepathMod.id("test_flag"), (ctx, params) ->
				params.has("value") && params.get("value").getAsBoolean());
		AbilityVocabulary.init(); // built-ins: always / has_resource / self / grant_xp / ...
	}

	private static void registerAbility(String json) {
		AbilityDefinition.AbilityFile file = AbilityDefinition.AbilityFile.CODEC
				.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
				.result().orElseThrow();
		LifepathContent.abilities().clear(); // re-registration inside one test
		LifepathContent.abilities().register(ABILITY,
				AbilityDefinition.fromFile(ABILITY, file));
	}

	private static void speciesWith(List<ResourceLocation> passive, List<ResourceLocation> active) {
		LifepathContent.species().register(SPECIES, new SpeciesDefinition(
				SPECIES, "Test", SpeciesDefinition.Visibility.NORMAL,
				SpeciesDefinition.Selection.OPEN, passive, active,
				java.util.Map.of(), List.of(),
				java.util.Optional.empty(), java.util.Optional.empty()));
	}

	private static PlayerCharacterData characterOfSpecies() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(SPECIES);
		return data;
	}

	private static final String PASSIVE_JSON = """
			{"display_name": "Passive", "trigger": {"type": "passive", "interval_ticks": 20},
			 "target": {"type": "lifepath:self"},
			 "actions": [{"type": "lifepath:test_fire"}]}
			""";

	@Test
	void passiveSweepExecutesAndIntervalGates() {
		registerAbility(PASSIVE_JSON);
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();

		AbilityEngine.runPassiveSweep(data, null, 1_000L);
		assertEquals(1, fired.get());

		// Interval gate: within interval_ticks the marker suppresses re-eval.
		AbilityEngine.runPassiveSweep(data, null, 1_500L);
		assertEquals(1, fired.get());

		// Past interval (20 ticks = 1000ms): re-evaluates.
		AbilityEngine.runPassiveSweep(data, null, 2_100L);
		assertEquals(2, fired.get());
	}

	@Test
	void activeActivationExecutesForOwner() {
		registerAbility("""
				{"display_name": "Active", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
	}

	@Test
	void forgedPacketForNonOwnedAbilityDoesNothing() {
		registerAbility("""
				{"display_name": "Active", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		PlayerCharacterData data = PlayerCharacterData.createDefault(); // no species

		assertEquals(Outcome.NOT_OWNED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(0, fired.get());
	}

	@Test
	void activationRejectsPassiveAndUnknown() {
		registerAbility(PASSIVE_JSON);
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.WRONG_TRIGGER,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(Outcome.NOT_OWNED,
				AbilityEngine.tryActivate(data, null, LifepathMod.id("absent"), 1_000L));
	}

	@Test
	void autoActivationResolvesFirstOwnedActive() {
		// Owned order puts the species passive first — AUTO must skip it and
		// land on the active (WRONG_TRIGGER would prove it didn't).
		registerAbility(PASSIVE_JSON);
		ResourceLocation active = LifepathMod.id("auto_pick");
		AbilityDefinition.AbilityFile file = AbilityDefinition.AbilityFile.CODEC
				.parse(JsonOps.INSTANCE, JsonParser.parseString("""
						{"display_name": "Active", "trigger": {"type": "active"},
						 "target": {"type": "lifepath:self"},
						 "actions": [{"type": "lifepath:test_fire"}]}
						""")).result().orElseThrow();
		LifepathContent.abilities().register(active,
				AbilityDefinition.fromFile(active, file));
		speciesWith(List.of(ABILITY), List.of(active));
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.EXECUTED, AbilityEngine.tryActivate(data, null,
				com.dwurdy.lifepath.network.c2s
						.ActivateAbilityPayload.AUTO, 1_000L));
		assertEquals(1, fired.get());
	}

	@Test
	void autoActivationRejectsWhenNothingActive() {
		registerAbility(PASSIVE_JSON);
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.NOT_OWNED, AbilityEngine.tryActivate(data, null,
				com.dwurdy.lifepath.network.c2s
						.ActivateAbilityPayload.AUTO, 1_000L));
		assertEquals(0, fired.get());
	}

	@Test
	void eventAbilityFiresOnlyOnListedEventTypes() {
		registerAbility("""
				{"display_name": "Event", "trigger": {"type": "event",
				 "events": ["lifepath:mine_block"]},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();

		AbilityEngine.handleEvent(data, null, LifepathMod.id("unrelated"), 1_000L);
		assertEquals(0, fired.get());

		AbilityEngine.handleEvent(data, null, EVENT_TYPE, 1_000L);
		assertEquals(1, fired.get());
	}

	@Test
	void allOfConditionsMustAllPass() {
		registerAbility("""
				{"display_name": "AllOf", "trigger": {"type": "active"},
				 "conditions": {"all": [
				   {"type": "lifepath:test_flag", "value": true},
				   {"type": "lifepath:test_flag", "value": false}]},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.CONDITIONS_FAILED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(0, fired.get());
	}

	@Test
	void anyOfConditionsNeedOnePass() {
		registerAbility("""
				{"display_name": "AnyOf", "trigger": {"type": "active"},
				 "conditions": {"any": [
				   {"type": "lifepath:test_flag", "value": false},
				   {"type": "lifepath:test_flag", "value": true}]},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
	}

	@Test
	void unknownConditionFailsClosedAndUnknownActionIsNoOp() {
		registerAbility("""
				{"display_name": "Unknowns", "trigger": {"type": "active"},
				 "conditions": {"all": [{"type": "lifepath:no_such_condition"}]},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();
		assertEquals(Outcome.CONDITIONS_FAILED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));

		// Unknown action: executes, logs, does not crash.
		LifepathContent.abilities().clear();
		LifepathContent.abilities().register(ABILITY, AbilityDefinition.fromFile(ABILITY,
				AbilityDefinition.AbilityFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
						{"display_name": "NoOp", "trigger": {"type": "active"},
						 "target": {"type": "lifepath:self"},
						 "actions": [{"type": "lifepath:no_such_action"}]}
						""")).result().orElseThrow()));
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(0, fired.get());
	}

	@Test
	void costGateSpendsOnSuccessAndBlocksWhenShort() {
		ResourceLocation stamina = LifepathMod.id("stamina");
		registerAbility("""
				{"display_name": "Costly", "trigger": {"type": "active"},
				 "cost": {"resource": "lifepath:stamina", "amount": 5.0},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();
		data.setResource(stamina, new PlayerCharacterData.ResourceState(3.0, 0, 100));
		assertEquals(Outcome.COST_UNMET,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(0, fired.get());

		data.setResource(stamina, new PlayerCharacterData.ResourceState(10.0, 0, 100));
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
		assertEquals(5.0, data.resources().get(stamina).current());
	}

	@Test
	void cooldownBlocksImmediateReactivation() {
		registerAbility("""
				{"display_name": "Cooled", "trigger": {"type": "active"},
				 "cooldown": {"seconds": 30.0},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();

		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(Outcome.ON_COOLDOWN,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_500L));
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 32_000L));
		assertEquals(2, fired.get());
	}

	@Test
	void missingAndStaleReferencesSkipGracefully() {
		// Species points at an ability file that was deleted — engine skips.
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();
		AbilityEngine.runPassiveSweep(data, null, 1_000L); // no def: no throw, no fire
		assertEquals(0, fired.get());
		assertEquals(Outcome.NOT_OWNED,
				AbilityEngine.tryActivate(data, null, LifepathMod.id("gone"), 1_000L));
	}

	@Test
	void specializationSignatureRefsGrantOwnership() {
		registerAbility("""
				{"display_name": "Signature", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		var specId = LifepathMod.id("test_spec");
		LifepathContent.specializations().register(specId,
				new com.dwurdy.lifepath.content.SpecializationDefinition(
						specId, "Spec", java.util.Map.of(), java.util.Map.of(),
						java.util.Map.of(), java.util.Map.of(), java.util.Map.of(),
						List.of(ABILITY)));
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpecializationId(specId);

		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
	}

	/**
	 * Engine health test: a hypothetical new species mechanic ("adrenaline
	 * surge" — on sprint-start, gain stamina) expressed ENTIRELY as data +
	 * existing vocabulary primitives. No Java was touched to support it.
	 */
	@Test
	void hypotheticalSpeciesMechanicIsPureData() {
		ResourceLocation surge = LifepathMod.id("adrenaline_surge");
		AbilityDefinition.AbilityFile file = AbilityDefinition.AbilityFile.CODEC
				.parse(JsonOps.INSTANCE, JsonParser.parseString("""
						{"display_name": "Adrenaline Surge",
						 "trigger": {"type": "event", "events": ["lifepath:sprint_start"]},
						 "conditions": {"all": [{"type": "lifepath:always"}]},
						 "target": {"type": "lifepath:self"},
						 "actions": [{"type": "lifepath:resource_delta",
						              "resource": "lifepath:stamina", "amount": 10.0}]}
						""")).result().orElseThrow();
		LifepathContent.abilities().register(surge, AbilityDefinition.fromFile(surge, file));
		speciesWith(List.of(surge), List.of());
		PlayerCharacterData data = characterOfSpecies();
		ResourceLocation stamina = LifepathMod.id("stamina");
		data.setResource(stamina, new PlayerCharacterData.ResourceState(50.0, 0, 100));

		AbilityEngine.handleEvent(data, null, LifepathMod.id("sprint_start"), 1_000L);
		assertEquals(60.0, data.resources().get(stamina).current());
	}

	@Test
	void targetResolverMayYieldMultipleTargets() {
		// AoE shape: the action loop runs once per resolved target — the
		// resolver decides "who", the engine just iterates.
		AbilityVocabulary.registerTarget(LifepathMod.id("test_area"), (ctx, params) ->
				java.util.stream.IntStream.range(0, 3)
						.mapToObj(i -> new AbilityVocabulary.TargetContext(null, ctx.data()))
						.toList());
		registerAbility("""
				{"display_name": "Area", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:test_area", "radius": 4},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(characterOfSpecies(), null, ABILITY, 1_000L));
		assertEquals(3, fired.get());
	}

	@Test
	void castActionsRunOnceHoweverManyTargets() {
		AbilityVocabulary.registerTarget(LifepathMod.id("test_area"), (ctx, params) ->
				List.of(new AbilityVocabulary.TargetContext(null, ctx.data()),
						new AbilityVocabulary.TargetContext(null, ctx.data())));
		registerAbility("""
				{"display_name": "Breath", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:test_area"},
				 "cast_actions": [{"type": "lifepath:test_fire"}], "actions": []}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(characterOfSpecies(), null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
	}

	@Test
	void castActionsNeedATargetUnlessTheAbilityOptsOut() {
		AbilityVocabulary.registerTarget(LifepathMod.id("test_none"), (ctx, params) -> List.of());
		speciesWith(List.of(), List.of(ABILITY));
		String json = """
				{"display_name": "Cast", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:test_none"}, "needs_target": %s,
				 "cast_actions": [{"type": "lifepath:test_fire"}]}
				""";
		registerAbility(json.formatted("true"));
		assertEquals(Outcome.NO_TARGETS,
				AbilityEngine.tryActivate(characterOfSpecies(), null, ABILITY, 1_000L));
		assertEquals(0, fired.get());
		registerAbility(json.formatted("false"));
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(characterOfSpecies(), null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
	}

	@Test
	void noTargetsResolvedSkipsExecution() {
		AbilityVocabulary.registerTarget(LifepathMod.id("test_none"), (ctx, params) -> List.of());
		registerAbility("""
				{"display_name": "Empty", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:test_none"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		assertEquals(Outcome.NO_TARGETS,
				AbilityEngine.tryActivate(characterOfSpecies(), null, ABILITY, 1_000L));
		assertEquals(0, fired.get());
	}

	@Test
	void resourceInteractionsClampAndAccumulate() {
		ResourceLocation stamina = LifepathMod.id("stamina");
		registerAbility("""
				{"display_name": "Regen", "trigger": {"type": "passive", "interval_ticks": 20},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}],
				 "resource_interactions": [{"resource": "lifepath:stamina", "per_second": 10.0}]}
				""");
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();
		data.setResource(stamina, new PlayerCharacterData.ResourceState(99.0, 0, 100));

		// 20 ticks = 1s → +10, clamped to max 100.
		AbilityEngine.runPassiveSweep(data, null, 1_000L);
		assertEquals(100.0, data.resources().get(stamina).current());
	}

	@Test
	void throwingEvaluatorsFailClosedAndNeverPropagate() {
		// A buggy datapack node can never take the tick down: conditions fail
		// closed, resolvers yield no targets, actions log + skip.
		AbilityVocabulary.registerCondition(LifepathMod.id("boom_condition"),
				(ctx, params) -> { throw new IllegalStateException("bad params"); });
		AbilityVocabulary.registerTarget(LifepathMod.id("boom_target"),
				(ctx, params) -> { throw new IllegalStateException("bad params"); });
		AbilityVocabulary.registerAction(LifepathMod.id("boom_action"),
				(target, ctx, params) -> { throw new IllegalStateException("bad params"); });

		registerAbility("""
				{"display_name": "Throwing", "trigger": {"type": "active"},
				 "conditions": {"all": [{"type": "lifepath:boom_condition"}]},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(), List.of(ABILITY));
		PlayerCharacterData data = characterOfSpecies();
		assertEquals(Outcome.CONDITIONS_FAILED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));

		registerAbility("""
				{"display_name": "ThrowingTarget", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:boom_target"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		assertEquals(Outcome.NO_TARGETS,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));

		registerAbility("""
				{"display_name": "ThrowingAction", "trigger": {"type": "active"},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:boom_action"},
				             {"type": "lifepath:test_fire"}]}
				""");
		// The throwing action is skipped; the sibling still runs.
		assertEquals(Outcome.EXECUTED,
				AbilityEngine.tryActivate(data, null, ABILITY, 1_000L));
		assertEquals(1, fired.get());
	}

	@Test
	void wrongTypedSpecParamsDegradeInsteadOfThrowing() {
		// Raw JsonObject params are unvalidated at parse — evaluators must
		// survive object/array/non-numeric garbage.
		AbilityVocabulary.init();
		var ctx = new AbilityVocabulary.EvalContext(null, PlayerCharacterData.createDefault(), 0L);
		var hasResource = AbilityVocabulary.condition(LifepathMod.id("has_resource"));
		assertFalse(hasResource.test(ctx, JsonParser.parseString(
				"{\"resource\": {\"a\": 1}, \"min\": \"high\"}").getAsJsonObject()));
		var delta = AbilityVocabulary.action(LifepathMod.id("resource_delta"));
		delta.run(new AbilityVocabulary.TargetContext(null, ctx.data()), ctx,
				JsonParser.parseString("{\"resource\": [1,2], \"amount\": \"x\"}").getAsJsonObject());
	}

	@Test
	void codecRejectsInvalidNumbers() {
		// Negative cost would be a resource GENERATOR; negative cooldown means
		// "no cooldown"; NaN per_second would poison a persisted resource.
		assertTrue(AbilityDefinition.AbilityFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"display_name": "NegCost", "trigger": {"type": "active"},
				 "cost": {"resource": "lifepath:stamina", "amount": -5.0},
				 "target": {"type": "lifepath:self"}, "actions": []}
				""")).error().isPresent());
		assertTrue(AbilityDefinition.AbilityFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"display_name": "NegCd", "trigger": {"type": "active"},
				 "cooldown": {"seconds": -1.0},
				 "target": {"type": "lifepath:self"}, "actions": []}
				""")).error().isPresent());
		assertTrue(AbilityDefinition.AbilityFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"display_name": "NaN", "trigger": {"type": "passive"},
				 "resource_interactions": [{"resource": "lifepath:stamina", "per_second": NaN}],
				 "target": {"type": "lifepath:self"}, "actions": []}
				""")).error().isPresent());
		assertTrue(AbilityDefinition.AbilityFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"display_name": "ZeroInterval", "trigger": {"type": "passive", "interval_ticks": 0},
				 "target": {"type": "lifepath:self"}, "actions": []}
				""")).error().isPresent());
	}

	@Test
	void specNodePreservesRawParameters() {
		var node = AbilityDefinition.SpecNode.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("""
						{"type": "lifepath:biome_check", "biome": "minecraft:plains",
						 "nested": {"radius": 3}}
						""")).result().orElseThrow();
		assertEquals(LifepathMod.id("biome_check"), node.type());
		assertEquals("minecraft:plains", node.raw().get("biome").getAsString());
		assertEquals(3, node.raw().getAsJsonObject("nested").get("radius").getAsInt());

		// Missing/invalid 'type' fails at parse time — malformed never loads.
		assertTrue(AbilityDefinition.SpecNode.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"biome\": \"x\"}")).error().isPresent());
		assertTrue(AbilityDefinition.SpecNode.CODEC.parse(JsonOps.INSTANCE,
				JsonParser.parseString("{\"type\": \"!!not-an-id\"}")).error().isPresent());
	}

	@Test
	void malformedAbilityFileSkipsWithoutCorruptingRegistry() {
		java.util.Map<ResourceLocation, com.google.gson.JsonElement> files = new java.util.LinkedHashMap<>();
		files.put(LifepathMod.id("good"), JsonParser.parseString("""
				{"display_name": "Good", "trigger": {"type": "passive"},
				 "target": {"type": "lifepath:self"}, "actions": []}
				"""));
		files.put(LifepathMod.id("bad_trigger"), JsonParser.parseString("""
				{"display_name": "Bad", "trigger": {"type": "telekinesis"},
				 "target": {"type": "lifepath:self"}, "actions": []}
				"""));
		files.put(LifepathMod.id("missing_fields"), JsonParser.parseString("""
				{"display_name": "Missing"}
				"""));

		int loaded = LifepathContent.registerAll("ability", files,
				AbilityDefinition.AbilityFile.CODEC, AbilityDefinition::fromFile,
				LifepathContent.abilities());
		assertEquals(1, loaded);
		assertTrue(LifepathContent.abilities().get(LifepathMod.id("good")) != null);
		assertFalse(LifepathContent.abilities().contains(LifepathMod.id("bad_trigger")));
		assertFalse(LifepathContent.abilities().contains(LifepathMod.id("missing_fields")));
	}

	/**
	 * M14-3 proc seam, data path: a {@code damage_dealt} def runs the FULL
	 * pipeline against the damage context — actions fire per landed hit and
	 * {@code cooldown} gates the proc rate.
	 */
	@Test
	void damageDealtExecutesAndCooldownGates() {
		registerAbility("""
				{"display_name": "Proc", "trigger": {"type": "damage_dealt"},
				 "target": {"type": "lifepath:self"},
				 "actions": [{"type": "lifepath:test_fire"}],
				 "cooldown": {"seconds": 8.0}}
				""");
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();
		var info = new AbilityVocabulary.DamageInfo(null, null, 4f, null);

		AbilityEngine.onDamageDealt(data, null, info, 1_000L);
		assertEquals(1, fired.get());
		AbilityEngine.onDamageDealt(data, null, info, 2_000L);
		assertEquals(1, fired.get()); // 8s cooldown still up
		AbilityEngine.onDamageDealt(data, null, info, 10_000L);
		assertEquals(2, fired.get());
	}

	@Test
	void damageDealtVictimTargetNeedsAVictim() {
		// The victim resolver fails closed without a damage-context victim —
		// a victim-targeted proc fires nothing.
		registerAbility("""
				{"display_name": "Proc", "trigger": {"type": "damage_dealt"},
				 "target": {"type": "lifepath:victim"},
				 "actions": [{"type": "lifepath:test_fire"}]}
				""");
		speciesWith(List.of(ABILITY), List.of());
		PlayerCharacterData data = characterOfSpecies();
		AbilityEngine.onDamageDealt(data, null,
				new AbilityVocabulary.DamageInfo(null, null, 4f), 1_000L);
		assertEquals(0, fired.get());
	}

	@Test
	void expiredFlightGrantMarkerIsConsumedOnce() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		CooldownService.markNextDue(data, AbilityEngine.FLIGHT_GRANT_ID, 5_000L);
		// Not yet expired → grant untouched, marker kept.
		assertFalse(AbilityEngine.consumeExpiredFlightGrant(data, 4_000L));
		assertTrue(CooldownService.nextDueAt(data, AbilityEngine.FLIGHT_GRANT_ID) != null);
		// Expired → consumed: a stale marker can no longer veto mayfly that
		// commands or other mods grant afterwards.
		assertTrue(AbilityEngine.consumeExpiredFlightGrant(data, 6_000L));
		assertNull(CooldownService.nextDueAt(data, AbilityEngine.FLIGHT_GRANT_ID));
		assertFalse(AbilityEngine.consumeExpiredFlightGrant(data, 7_000L));
	}
}
