package com.dwurdy.lifepath.network.s2c;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.network.LifepathNetworking;
import net.minecraft.network.FriendlyByteBuf;
import com.dwurdy.lifepath.network.wire.ByteBufCodecs;
import com.dwurdy.lifepath.network.wire.StreamCodec;
import com.dwurdy.lifepath.network.wire.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Single-cooldown delta sent server → client when a cooldown is triggered or
 * cleared (M4-4): {@code (abilityId, expiryEpochMs)}, where {@code expiry <= 0}
 * means "cleared". The M1-2 snapshot still carries the full active-cooldown
 * map on join/respawn/mutation; this packet keeps HUD state fresh between
 * snapshots without re-sending the whole character model.
 *
 * <p>Advisory only — the server re-validates cooldowns on every ability eval.
 */
public record CooldownUpdatePayload(ResourceLocation abilityId, long expiryEpochMs)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CooldownUpdatePayload> ID =
			LifepathNetworking.payloadId(LifepathMod.id("sync/cooldown"));

	public static final StreamCodec<FriendlyByteBuf, CooldownUpdatePayload> PACKET_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.RESOURCE_LOCATION, CooldownUpdatePayload::abilityId,
					ByteBufCodecs.VAR_LONG, CooldownUpdatePayload::expiryEpochMs,
					CooldownUpdatePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return ID;
	}
}
