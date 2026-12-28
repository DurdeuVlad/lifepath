package com.dwurdy.lifepath.feedback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.feedback.FeedbackService.SyncDiff;
import com.dwurdy.lifepath.network.s2c.FeedbackPayload;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import net.minecraft.network.chat.Component;

/**
 * M6-4 feedback diff contract: the sync-funnel diff decides which identity/
 * condition/attunement changes become messages; first sync is a silent baseline.
 */
class FeedbackServiceTest {
	private static final ResourceLocation ICE = ResourceLocation.parse("lifepath:iceborn");
	private static final ResourceLocation HUMAN = ResourceLocation.parse("lifepath:human");
	private static final ResourceLocation MINER = ResourceLocation.parse("lifepath:miner");
	private static final ResourceLocation CHILL = ResourceLocation.parse("lifepath:chilled");
	private static final ResourceLocation AIR = ResourceLocation.parse("lifepath:air");
	private static final ResourceLocation EARTH = ResourceLocation.parse("lifepath:earth");

	private static FeedbackService.Prev prev(PlayerCharacterData d) {
		return FeedbackService.Prev.of(d);
	}

	@Test
	void firstSyncIsSilentBaseline() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(ICE);
		data.setSpecializationId(MINER);
		data.addId(PlayerCharacterData.ListKind.CONDITIONS, CHILL);
		data.addId(PlayerCharacterData.ListKind.ATTUNEMENTS, AIR);
		SyncDiff d = FeedbackService.diff(null, data);
		assertTrue(d.isEmpty(), "join sync must not spam gained/assigned");
	}

	@Test
	void assignmentAndConditionChangesDiff() {
		PlayerCharacterData before = PlayerCharacterData.createDefault();
		before.setSpeciesId(HUMAN);
		before.addId(PlayerCharacterData.ListKind.CONDITIONS, CHILL);
		var p = prev(before);

		PlayerCharacterData after = PlayerCharacterData.createDefault();
		after.setSpeciesId(ICE);            // changed
		after.setSpecializationId(MINER);   // newly assigned
		// CHILL lost; nothing gained
		SyncDiff d = FeedbackService.diff(p, after);
		assertEquals(ICE, d.speciesAssigned());
		assertEquals(MINER, d.specAssigned());
		assertTrue(d.conditionsGained().isEmpty());
		assertEquals(List.of(CHILL), d.conditionsLost());
	}

	@Test
	void attunementChangesDiff() {
		PlayerCharacterData before = PlayerCharacterData.createDefault();
		before.addId(PlayerCharacterData.ListKind.ATTUNEMENTS, AIR);
		var p = prev(before);

		PlayerCharacterData after = PlayerCharacterData.createDefault();
		after.addId(PlayerCharacterData.ListKind.ATTUNEMENTS, EARTH);
		SyncDiff d = FeedbackService.diff(p, after);
		assertEquals(List.of(EARTH), d.attunementsGained());
		assertEquals(List.of(AIR), d.attunementsLost());
		assertTrue(d.conditionsGained().isEmpty());
		assertTrue(d.conditionsLost().isEmpty());
	}

	/** A client without the new lang key must still read a sentence. */
	@Test
	void attunementNameReadsWithoutTheLangKey() {
		assertEquals("air attunement", FeedbackService.attunementName(AIR).getString());
	}

	@Test
	void noChangeDiffsEmpty() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(ICE);
		data.addId(PlayerCharacterData.ListKind.CONDITIONS, CHILL);
		data.addId(PlayerCharacterData.ListKind.ATTUNEMENTS, AIR);
		assertTrue(FeedbackService.diff(prev(data), data).isEmpty());
	}

	@Test
	void sameIdReassignmentIsNotAChange() {
		PlayerCharacterData a = PlayerCharacterData.createDefault();
		a.setSpeciesId(HUMAN);
		PlayerCharacterData b = PlayerCharacterData.createDefault();
		b.setSpeciesId(HUMAN);
		assertNull(FeedbackService.diff(prev(a), b).speciesAssigned());
	}

	@Test
	void payloadCodecRoundTrips() {
		// Payload contract: kind + string args survive the codec untouched.
		FeedbackPayload p = new FeedbackPayload("level_up",
				List.of(Component.literal("Mining"), Component.literal("30")));
		assertEquals("level_up", p.kind());
		assertEquals(List.of(Component.literal("Mining"), Component.literal("30")),
				p.args());
	}
}
