package com.dwurdy.lifepath.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.skill.Aptitude;
import com.dwurdy.lifepath.character.PlayerCharacterData.ResourceState;
import com.dwurdy.lifepath.skill.SkillProgress;
import com.dwurdy.lifepath.util.Serialization;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PlayerCharacterDataCodecTest {

	@Test
	void defaultDataRoundTrips() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();

		Tag nbt = Serialization.toNbt(PlayerCharacterData.CODEC, data);

		assertEquals(data, Serialization.fromNbt(PlayerCharacterData.CODEC, nbt));
	}

	@Test
	void fullyPopulatedDataRoundTrips() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(new ResourceLocation("lifepath", "test_species"));
		data.setSpecializationId(new ResourceLocation("lifepath", "test_spec"));
		data.setSkillProgress(new ResourceLocation("lifepath", "test_skill"),
				new SkillProgress(123.5, 4, 6, 2, Aptitude.B, 1727000000000L));
		data.addId(PlayerCharacterData.ListKind.TRAITS, new ResourceLocation("lifepath", "t1"));
		data.addId(PlayerCharacterData.ListKind.CONDITIONS, new ResourceLocation("lifepath", "c1"));
		data.addId(PlayerCharacterData.ListKind.ATTUNEMENTS, new ResourceLocation("lifepath", "a1"));
		data.addId(PlayerCharacterData.ListKind.UNLOCKS, new ResourceLocation("lifepath", "u1"));
		data.setResource(new ResourceLocation("lifepath", "mana"), new ResourceState(40.0, 0.0, 100.0));
		data.setCooldown(new ResourceLocation("lifepath", "ab1"), 999999L);
		data.setDataVersion(1);

		PlayerCharacterData decoded = Serialization.fromNbt(
				PlayerCharacterData.CODEC, Serialization.toNbt(PlayerCharacterData.CODEC, data));

		assertEquals(data, decoded);
		assertEquals(123.5, decoded.skill(new ResourceLocation("lifepath", "test_skill")).xp());
		assertEquals(Aptitude.B, decoded.skill(new ResourceLocation("lifepath", "test_skill")).aptitude());
	}

	@Test
	void jsonRoundTripMatchesNbtRoundTrip() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(new ResourceLocation("lifepath", "test_species"));
		data.setSkillProgress(new ResourceLocation("lifepath", "s"), new SkillProgress(1.0, 1, 1, 0, Aptitude.A, 7L));

		PlayerCharacterData viaJson = Serialization.fromJson(
				PlayerCharacterData.CODEC, Serialization.toJson(PlayerCharacterData.CODEC, data));

		assertEquals(data, viaJson);
	}

	@Test
	void absentSpeciesDecodesAsNull() {
		PlayerCharacterData decoded = Serialization.fromNbt(
				PlayerCharacterData.CODEC, new net.minecraft.nbt.CompoundTag());

		assertNull(decoded.speciesId());
		assertNull(decoded.specializationId());
		assertNull(decoded.morph());
		assertTrue(decoded.skills().isEmpty());
		assertTrue(decoded.traits().isEmpty());
		assertEquals(0, decoded.dataVersion());
	}

	/**
	 * M-1 (morph): the optional {@code morph} record round-trips and stays
	 * absent on pre-v3 blobs — migration-safe by codec default.
	 */
	@Test
	void morphStateRoundTrips() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setMorph(new PlayerCharacterData.MorphState(
				new ResourceLocation("lifepath", "fox"), true, 1727000000000L));

		PlayerCharacterData decoded = Serialization.fromNbt(
				PlayerCharacterData.CODEC, Serialization.toNbt(PlayerCharacterData.CODEC, data));

		assertEquals(data, decoded);
		assertTrue(decoded.isMorphed());
		assertEquals(new ResourceLocation("lifepath", "fox"),
				decoded.morph().formId());
		assertEquals(1727000000000L, decoded.morph().lastMorphMs());
	}

	/**
	 * Admin reset restores fresh defaults across every field — including the
	 * morph state that the live-entity cleanup paths key off of. Covers the
	 * data half of {@code /lifepath character reset[all]}.
	 */
	@Test
	void resetRestoresFreshDefaults() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(new ResourceLocation("lifepath", "test_species"));
		data.setSpecializationId(new ResourceLocation("lifepath", "test_spec"));
		data.setSkillProgress(new ResourceLocation("lifepath", "s"),
				new SkillProgress(1.0, 1, 1, 0, Aptitude.A, 7L));
		data.setMorph(new PlayerCharacterData.MorphState(
				new ResourceLocation("lifepath", "fox"), true, 1727000000000L));
		data.setDataVersion(1);

		data.reset();

		assertEquals(PlayerCharacterData.createDefault(), data);
		assertNull(data.morph());
		assertNull(data.speciesId());
		assertNull(data.specializationId());
		assertTrue(data.skills().isEmpty());
		assertEquals(LifepathMod.DATA_VERSION, data.dataVersion());
	}

	@Test
	void morphFieldOptionalInDecode() {
		// A morph record with only form_id decodes with inactive/epoch-0 defaults.
		net.minecraft.nbt.CompoundTag raw = new net.minecraft.nbt.CompoundTag();
		net.minecraft.nbt.CompoundTag morph = new net.minecraft.nbt.CompoundTag();
		morph.putString("form_id", "lifepath:fox");
		raw.put("morph", morph);

		PlayerCharacterData decoded = Serialization.fromNbt(PlayerCharacterData.CODEC, raw);

		org.junit.jupiter.api.Assertions.assertNotNull(decoded.morph());
		org.junit.jupiter.api.Assertions.assertFalse(decoded.isMorphed());
		assertEquals(0L, decoded.morph().lastMorphMs());
	}

	@Test
	void duplicateListEntriesAreRejected() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		ResourceLocation id = new ResourceLocation(LifepathMod.MOD_ID, "x");

		assertTrue(data.addId(PlayerCharacterData.ListKind.TRAITS, id));
		assertEquals(1, data.traits().size());
		org.junit.jupiter.api.Assertions.assertFalse(data.addId(PlayerCharacterData.ListKind.TRAITS, id));
	}

	@Test
	void clearExpiredCooldownsBoundary() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		ResourceLocation active = new ResourceLocation("lifepath", "active");
		ResourceLocation boundary = new ResourceLocation("lifepath", "boundary");
		ResourceLocation expired = new ResourceLocation("lifepath", "expired");
		data.setCooldown(active, 101L);
		data.setCooldown(boundary, 100L);
		data.setCooldown(expired, 50L);

		data.clearExpiredCooldowns(100L);

		assertTrue(data.cooldowns().containsKey(active));
		org.junit.jupiter.api.Assertions.assertFalse(data.cooldowns().containsKey(boundary));
		org.junit.jupiter.api.Assertions.assertFalse(data.cooldowns().containsKey(expired));
	}
}
