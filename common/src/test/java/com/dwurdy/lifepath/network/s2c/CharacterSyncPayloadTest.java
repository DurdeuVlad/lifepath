package com.dwurdy.lifepath.network.s2c;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.skill.Aptitude;
import com.dwurdy.lifepath.skill.SkillProgress;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class CharacterSyncPayloadTest {

	@Test
	void packetCodecRoundTripsFullSnapshot() {
		PlayerCharacterData data = sampleData();

		// The payload encodes pure NBT — the registry manager is never consulted,
		// so EMPTY is sufficient (full Minecraft bootstrap is not needed).
		FriendlyByteBuf buf = new FriendlyByteBuf(
				Unpooled.buffer());
		CharacterSyncPayload.PACKET_CODEC.encode(buf, new CharacterSyncPayload(data));
		CharacterSyncPayload decoded = CharacterSyncPayload.PACKET_CODEC.decode(buf);

		assertEquals(data, decoded.snapshot());
	}

	@Test
	void payloadIdUsesSyncNamespace() {
		assertEquals(new ResourceLocation("lifepath", "sync/character"), CharacterSyncPayload.ID.id());
	}

	private static PlayerCharacterData sampleData() {
		PlayerCharacterData data = PlayerCharacterData.createDefault();
		data.setSpeciesId(new ResourceLocation("lifepath", "test_species"));
		data.setSkillProgress(new ResourceLocation("lifepath", "s"),
				new SkillProgress(1.0, 2, 3, 1, Aptitude.B, 9L));
		data.addId(PlayerCharacterData.ListKind.CONDITIONS, new ResourceLocation("lifepath", "c1"));
		data.setCooldown(new ResourceLocation("lifepath", "ab"), 5000L);
		return data;
	}
}
