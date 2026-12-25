package com.dwurdy.lifepath.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.network.wire.CustomPacketPayload;
import org.junit.jupiter.api.Test;

class LifepathNetworkingTest {

	@Test
	void payloadIdWrapsChannelIdentifier() {
		CustomPacketPayload.Type<CustomPacketPayload> id = LifepathNetworking.payloadId(LifepathMod.id("test/dummy"));
		assertEquals(LifepathMod.id("test/dummy"), id.id());
	}
}
