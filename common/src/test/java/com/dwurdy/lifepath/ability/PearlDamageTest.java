package com.dwurdy.lifepath.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.dwurdy.lifepath.ability.AbilityVocabulary.DamageInfo;
import com.dwurdy.lifepath.ability.AbilityVocabulary.EvalContext;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** An ender pearl's hit answers to its own id, and stays the fall damage it is in vanilla. */
class PearlDamageTest {
	private static final DamageSource FALL =
			new DamageSource(Holder.direct(new DamageType("fall", 0.0f)));

	@BeforeEach
	void setUp() {
		AbilityVocabulary.resetForTests();
		AbilityVocabulary.init();
	}

	@AfterEach
	void tearDown() {
		AbilityVocabulary.resetForTests();
	}

	private static boolean isPearl(DamageSource source) {
		JsonObject params = new JsonObject();
		params.addProperty("id", "minecraft:ender_pearl");
		return AbilityVocabulary.condition(com.dwurdy.lifepath.LifepathMod.id("damage_type"))
				.test(context(source), params);
	}

	private static EvalContext context(DamageSource source) {
		return new EvalContext(null, PlayerCharacterData.createDefault(), 0L, null,
				new DamageInfo(null, source, 5.0f));
	}

	@Test
	void onlyThePearlAnswersToThePearlId() {
		assertTrue(isPearl(new PearlDamage(FALL)));
		assertFalse(isPearl(FALL));
	}

	@Test
	void theDamageTypeDoesNotChange() {
		assertEquals(FALL.typeHolder(), new PearlDamage(FALL).typeHolder());
	}
}
