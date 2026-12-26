package com.dwurdy.lifepath.network.s2c;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.network.LifepathNetworking;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C selection catalog (M14): the picker's option list — every selectable
 * species and specialization resolved server-side into display fields the
 * client can render without owning the datapack registries. Per-player:
 * {@link Entry#availability} already reflects this player's unlocks and
 * specialization state, so the screen never re-derives policy (and can't get
 * it wrong — the select request is re-validated server-side anyway).
 *
 * <p>Pushed on join (drives the auto-open onboarding screen), after a
 * successful selection, and on a {@code RequestSelectionCatalogPayload}
 * refresh — which is what the screen sends when opened, so the list is
 * always fresh at the moment of choice even after datapack reloads or
 * mid-session unlocks.
 *
 * <p>M-2 morph forms: {@code morphForms} is the pickable whitelist and
 * {@code morphSpecies} the species ids whose active abilities carry a
 * {@code morph_toggle} action — the client shows the form step when the
 * picked species is in that set, and never re-derives the capability rule.
 */
public record SelectionCatalogPayload(List<Entry> species,
		List<Entry> specializations, List<Entry> morphForms,
		Set<String> morphSpecies) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SelectionCatalogPayload> ID =
			LifepathNetworking.payloadId(LifepathMod.id("selection/catalog"));

	/**
	 * Marker inside {@code morphSpecies}: the server lets players change their
	 * specialization later. It travels there because no species has this id, so
	 * the message stays readable for clients of 1.3.x.
	 */
	public static final String SPEC_CAN_CHANGE = "lifepath:engine/specialization_can_change";

	/** One picker option: display fields resolved server-side. {@code details}
	 *  are {@link Component}s (mostly {@code text.lifepath.detail.*}
	 *  translatables) so every client renders them in its own locale —
	 *  the wire carries keys + resolved names, never formatted English. */
	public record Entry(String id, Component name, Component description,
			String icon, List<Component> details, int availability) {
		/** Player may pick this right now. */
		public static final int AVAILABLE = 0;
		/** {@code selection:"unlocked"} species whose unlock id the player lacks. */
		public static final int NEEDS_UNLOCK = 1;
		/** {@code selection:"admin_only"} — listed for visibility, never player-pickable. */
		public static final int ADMIN_ONLY = 2;
		/** Specialization already set — the first pick is one-time (M3-2). */
		public static final int ALREADY_CHOSEN = 3;
		/** A change is allowed, but the player has to wait or can't pay for it yet. */
		public static final int NOT_YET = 4;

		static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC =
				StreamCodec.composite(
						ByteBufCodecs.STRING_UTF8, Entry::id,
						ComponentSerialization.TRUSTED_STREAM_CODEC, Entry::name,
						ComponentSerialization.TRUSTED_STREAM_CODEC,
								Entry::description,
						ByteBufCodecs.STRING_UTF8, Entry::icon,
						ComponentSerialization.TRUSTED_STREAM_CODEC
								.apply(ByteBufCodecs.list()),
						Entry::details,
						ByteBufCodecs.INT, Entry::availability,
						Entry::new);
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, SelectionCatalogPayload> PACKET_CODEC =
			StreamCodec.composite(
					Entry.CODEC.apply(ByteBufCodecs.list()),
					SelectionCatalogPayload::species,
					Entry.CODEC.apply(ByteBufCodecs.list()),
					SelectionCatalogPayload::specializations,
					Entry.CODEC.apply(ByteBufCodecs.list()),
					SelectionCatalogPayload::morphForms,
					ByteBufCodecs.STRING_UTF8.apply(
							ByteBufCodecs.collection(HashSet::new)),
					SelectionCatalogPayload::morphSpecies,
					SelectionCatalogPayload::new);

	public static SelectionCatalogPayload empty() {
		return new SelectionCatalogPayload(List.of(), List.of(), List.of(),
				Set.of());
	}

	@Override
	public CustomPacketPayload.Type<SelectionCatalogPayload> type() {
		return ID;
	}
}
