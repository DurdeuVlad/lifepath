package com.dwurdy.lifepath.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.skill.Aptitude;
import com.dwurdy.lifepath.skill.SkillProgress;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class CharacterManagerTest {

	@Test
	void snapshotForSyncPrunesExpiredCooldowns() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		ResourceLocation active = new ResourceLocation("lifepath", "active");
		ResourceLocation expired = new ResourceLocation("lifepath", "expired");
		data.setCooldown(active, 2000L);
		data.setCooldown(expired, 500L);

		PlayerCharacterData snapshot = CharacterManager.snapshotForSync(data, 1000L);

		assertTrue(snapshot.cooldowns().containsKey(active));
		assertFalse(snapshot.cooldowns().containsKey(expired));
		// The server model keeps its cooldowns — pruning applies to the copy only.
		assertTrue(data.cooldowns().containsKey(expired));
	}

	@Test
	void snapshotForSyncDoesNotShareMutableState() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSkillProgress(new ResourceLocation("lifepath", "s"),
				new SkillProgress(5.0, 1, 1, 0, Aptitude.C, 0L));

		PlayerCharacterData snapshot = CharacterManager.snapshotForSync(data, 0L);
		snapshot.setSpeciesId(new ResourceLocation("lifepath", "other"));

		org.junit.jupiter.api.Assertions.assertNull(data.speciesId());
		assertEquals(new ResourceLocation("lifepath", "other"), snapshot.speciesId());
		assertEquals(data.skills(), snapshot.skills());
	}

	@Test
	void snapshotForSyncDoesNotSeeLaterMutations() {
		// M7-2: a snapshot taken mid-tick must not observe mutations applied
		// to the live model afterwards (the deep-copy guarantee).
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setCooldown(new ResourceLocation("lifepath", "a"), 5000L);

		PlayerCharacterData snapshot = CharacterManager.snapshotForSync(data, 0L);
		data.setCooldown(new ResourceLocation("lifepath", "b"), 5000L);
		data.setSpeciesId(new ResourceLocation("lifepath", "iceborn"));

		assertFalse(snapshot.cooldowns().containsKey(
				new ResourceLocation("lifepath", "b")));
		org.junit.jupiter.api.Assertions.assertNull(snapshot.speciesId());
	}

	@Test
	void snapshotForSyncStripsScheduleKeysAndLedger() {
		// M7-2: server bookkeeping never reaches the wire.
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setCooldown(new ResourceLocation("lifepath", "schedule/mining"), 5000L);
		data.setCooldown(new ResourceLocation("lifepath", "real_cd"), 5000L);
		data.setActionTimestamps("sig/mining",
				new java.util.ArrayList<>(java.util.List.of(1L)));

		PlayerCharacterData snapshot = CharacterManager.snapshotForSync(data, 0L);
		assertTrue(snapshot.cooldowns().containsKey(
				new ResourceLocation("lifepath", "real_cd")));
		assertFalse(snapshot.cooldowns().keySet().stream().anyMatch(
				com.dwurdy.lifepath.ability.CooldownService::isScheduleKey));
		assertTrue(snapshot.actionSignatures().isEmpty());
	}
}
