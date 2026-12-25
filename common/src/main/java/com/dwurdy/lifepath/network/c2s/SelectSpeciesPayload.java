package com.dwurdy.lifepath.network.c2s;

import com.dwurdy.lifepath.network.wire.ByteBufCodecs;
import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.network.LifepathNetworking;
import net.minecraft.network.FriendlyByteBuf;
import com.dwurdy.lifepath.network.wire.StreamCodec;
import com.dwurdy.lifepath.network.wire.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S "pick species {@code speciesId}" request (M14) — sent by the selection
 * screen's confirm action. The client is never trusted: the server
 * re-validates existence, {@code selection} policy and held unlocks before
 * writing; a forged packet is inert (denials arrive as a
 * {@code selection_denied} feedback event).
 */
public record SelectSpeciesPayload(ResourceLocation speciesId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SelectSpeciesPayload> ID =
			LifepathNetworking.payloadId(LifepathMod.id("selection/species"));
	public static final StreamCodec<FriendlyByteBuf, SelectSpeciesPayload> PACKET_CODEC =
			ByteBufCodecs.RESOURCE_LOCATION.map(SelectSpeciesPayload::new,
					SelectSpeciesPayload::speciesId).cast();

	@Override
	public CustomPacketPayload.Type<SelectSpeciesPayload> type() {
		return ID;
	}
}
