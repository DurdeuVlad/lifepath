package com.dwurdy.lifepath.network.s2c;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.content.GateDefinition;
import com.dwurdy.lifepath.network.LifepathNetworking;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The level gates the server enforces, after its config is applied. Gate files
 * are datapack content, which a remote client never loads; without this the
 * client predicts full mining speed on a gated ore and the block flickers back.
 * Preview only: the server re-checks every action. Sent on join and whenever
 * the gates change; empty when gates are off.
 */
public record GateSyncPayload(List<GateDefinition> gates) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GateSyncPayload> ID =
			LifepathNetworking.payloadId(LifepathMod.id("sync/gates"));

	private static final StreamCodec<RegistryFriendlyByteBuf, Map<ResourceLocation, Integer>> LEVELS =
			ByteBufCodecs.map(LinkedHashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT);

	// StreamCodec.composite stops at six fields; a gate has seven.
	private static final StreamCodec<RegistryFriendlyByteBuf, GateDefinition> GATE = StreamCodec.of(
			(buf, gate) -> {
				ResourceLocation.STREAM_CODEC.encode(buf, gate.id());
				ResourceLocation.STREAM_CODEC.encode(buf, gate.skill());
				LEVELS.encode(buf, gate.breakGates());
				LEVELS.encode(buf, gate.useGates());
				LEVELS.encode(buf, gate.attackGates());
				LEVELS.encode(buf, gate.interactGates());
				LEVELS.encode(buf, gate.equipGates());
			},
			buf -> new GateDefinition(
					ResourceLocation.STREAM_CODEC.decode(buf),
					ResourceLocation.STREAM_CODEC.decode(buf),
					LEVELS.decode(buf), LEVELS.decode(buf), LEVELS.decode(buf),
					LEVELS.decode(buf), LEVELS.decode(buf)));

	public static final StreamCodec<RegistryFriendlyByteBuf, GateSyncPayload> PACKET_CODEC =
			StreamCodec.composite(GATE.apply(ByteBufCodecs.list()),
					GateSyncPayload::gates, GateSyncPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return ID;
	}
}
