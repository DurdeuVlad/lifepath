package com.dwurdy.lifepath.network.s2c;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.network.LifepathNetworking;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.dwurdy.lifepath.network.wire.ByteBufCodecs;
import com.dwurdy.lifepath.network.wire.StreamCodec;
import com.dwurdy.lifepath.network.wire.CustomPacketPayload;

/**
 * S2C one-shot player-feedback event (M6-4). {@code kind} selects the
 * client-side lang key {@code feedback.lifepath.<kind>} and channel
 * (chat vs actionbar); {@code args} are the translation arguments — already
 * display-resolved server-side unless the kind's contract marks an arg as a
 * lang key (e.g. milestone description keys, which the client translates).
 *
 * <p>Kinds: {@code level_up} [skillName, newLevel], {@code milestone}
 * [skillName, milestoneLevel, descriptionKey], {@code species_assigned}
 * [name], {@code spec_assigned} [name], {@code condition_gained} [name],
 * {@code condition_lost} [name] (both also carry attunements, as
 * "Air attunement"), {@code decay} [skillName, levelsLost],
 * {@code ability_denied} [abilityName, reasonKey, secondsLeft],
 * {@code ability_ready} is client-generated (see {@code ClientFeedback}).
 */
public record FeedbackPayload(String kind, List<Component> args) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FeedbackPayload> ID =
			LifepathNetworking.payloadId(LifepathMod.id("feedback"));

	public static final StreamCodec<FriendlyByteBuf, FeedbackPayload> PACKET_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.STRING_UTF8, FeedbackPayload::kind,
					ByteBufCodecs.COMPONENT
							.apply(ByteBufCodecs.list()),
							FeedbackPayload::args,
					FeedbackPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return ID;
	}
}
