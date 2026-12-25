package com.dwurdy.lifepath.network.wire;

import net.minecraft.resources.ResourceLocation;

/** One Lifepath packet; {@link Type#id()} is its channel. */
public interface CustomPacketPayload {

	Type<? extends CustomPacketPayload> type();

	record Type<T extends CustomPacketPayload>(ResourceLocation id) {
	}
}
