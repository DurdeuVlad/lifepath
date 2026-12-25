package com.dwurdy.lifepath.character.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.character.PlayerCharacterData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Player files written by Lifepath 1.3.0 for Forge 1.20.1. */
class Forge1201CharacterTest {

	@Test
	void findsTheCharacterOfAForge1201PlayerFile() throws Exception {
		CompoundTag file = TagParser.parseTag("""
				{DataVersion:3465,XpLevel:22,ForgeData:{PlayerPersisted:{"lifepath:character_data":{
				data_version:3,species_id:"lifepath:anima",specialization_id:"lifepath:miner",
				skills:{"lifepath:mining":{level:37,xp:4995.0d,highest_level:37,protected_floor:30,
				aptitude:"a",last_meaningful_use:1798225297841L,last_decay_checkpoint:1798225297973L}}}}}}""");

		PlayerCharacterData data = CharacterPersistence.deserialize(Forge1201Character.find(file));

		assertEquals(ResourceLocation.parse("lifepath:anima"), data.speciesId());
		assertEquals(ResourceLocation.parse("lifepath:miner"), data.specializationId());
		assertEquals(37, data.skill(ResourceLocation.parse("lifepath:mining")).level());
	}

	@Test
	void findsNothingInOtherPlayerFiles() throws Exception {
		assertTrue(Forge1201Character.find(new CompoundTag()).isEmpty());
		assertTrue(Forge1201Character.find(TagParser.parseTag(
				"{ForgeData:{PlayerPersisted:{\"othermod:x\":1b}}}")).isEmpty());
		assertTrue(Forge1201Character.find(TagParser.parseTag(
				"{NeoForgeData:{},\"neoforge:attachments\":{\"lifepath:character_data\":{data_version:3}}}"))
				.isEmpty());
	}
}
