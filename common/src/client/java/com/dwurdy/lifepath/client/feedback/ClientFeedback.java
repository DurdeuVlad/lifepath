package com.dwurdy.lifepath.client.feedback;

import com.dwurdy.lifepath.client.LifepathClient;
import com.dwurdy.lifepath.client.character.ClientCharacterState;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.network.s2c.FeedbackPayload;
import com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import com.dwurdy.lifepath.platform.ClientOnly;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * M6-4 client feedback sink. Server-triggered {@link FeedbackPayload}s are
 * rendered localized: transient ability events go to the actionbar, skill
 * messages where {@code client.toml skill_messages} says, the rest to chat. The "ability ready" notice is derived client-side
 * from the synced cooldown map — when a tracked expiry passes, the player is
 * told once. No state is mutated here; this is a renderer for server truth.
 */
@ClientOnly
public final class ClientFeedback {
	/** Cooldowns we have seen, for ready-transition detection. */
	private static final Map<ResourceLocation, Long> SEEN_COOLDOWNS = new HashMap<>();

	private static final int KEYS_HINT_DELAY_TICKS = 20;
	/** Ticks until the keys hint shows; negative = none waiting. */
	private static int keysHintTicks = -1;

	private ClientFeedback() {
	}

	/** Handles one server feedback packet on the client thread. */
	public static void handle(FeedbackPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			return;
		}
		Component message = messageFor(payload);
		String place = switch (payload.kind()) {
			case "ability_denied", "ability_ready", "morphed", "demorphed" -> "action_bar";
			case "level_up", "milestone", "ability_learned", "decay" ->
					LifepathConfig.getString(LifepathConfig.CLIENT, "skill_messages");
			default -> "chat";
		};
		if (!place.equals("off")) {
			client.player.displayClientMessage(message, place.equals("action_bar"));
		}
		if ("species_assigned".equals(payload.kind())) {
			keysHintTicks = KEYS_HINT_DELAY_TICKS;
		}
	}

	/**
	 * UX-P3: species assignment ends mandatory onboarding, so name the mod's
	 * keys once with the player's actual binds. Shown a moment later, when the
	 * new species' abilities have synced: a species without an active ability
	 * must not be told to press the ability key.
	 */
	private static void tickKeysHint(Minecraft client) {
		if (keysHintTicks < 0 || client.player == null || --keysHintTicks >= 0) {
			return;
		}
		if (LifepathClient.characterKey == null || LifepathClient.abilityKey == null) {
			return;
		}
		Component character = LifepathClient.characterKey.getTranslatedKeyMessage();
		boolean hasActive = ClientCharacterState.identity().abilities().values()
				.stream().anyMatch(IdentitySummaryPayload.AbilityEntry::active);
		client.player.displayClientMessage(hasActive
				? Component.translatable("feedback.lifepath.keys_hint", character,
						LifepathClient.abilityKey.getTranslatedKeyMessage())
				: Component.translatable("feedback.lifepath.keys_hint_passive",
						character), false);
	}

	/** Builds the localized message for a payload kind + args. */
	static Component messageFor(FeedbackPayload p) {
		String key = "feedback.lifepath." + p.kind();
		Object[] args = p.args().toArray();
		// Kinds whose last arg is a lang key get it translated client-side.
		return switch (p.kind()) {
			case "milestone" -> Component.translatable(key, argComp(p, 0),
					arg(p, 1),
					arg(p, 2).isEmpty() ? Component.empty()
							: Component.translatable(arg(p, 2)));
			// secondsLeft feeds the REASON's own "%ss" (e.g. "on cooldown
			// (42s)") — the outer "%s — %s" has no slot for it; an unbound
			// placeholder would render a literal "null".
			case "ability_denied" -> Component.translatable(key, argComp(p, 0),
					Component.translatable("feedback.lifepath.reason." + arg(p, 1),
							arg(p, 2)));
			// Same shape as ability_denied minus the seconds arg.
			case "selection_denied" -> Component.translatable(key, argComp(p, 0),
					Component.translatable("feedback.lifepath.reason." + arg(p, 1)));
			default -> Component.translatable(key, args);
		};
	}

	private static String arg(FeedbackPayload p, int i) {
		return i < p.args().size() ? p.args().get(i).getString() : "";
	}

	private static Component argComp(FeedbackPayload p, int i) {
		return i < p.args().size() ? p.args().get(i) : Component.empty();
	}

	/**
	 * Per-tick cooldown watcher: an expiry that passes since last tick yields
	 * one "X ready" actionbar notice naming the ability key.
	 */
	public static void tickReadyWatcher(Minecraft client,
			KeyMapping abilityKey) {
		tickKeysHint(client);
		var snapshot = ClientCharacterState.snapshot();
		long now = System.currentTimeMillis();
		Map<ResourceLocation, Long> current = snapshot == null
				? Map.of() : snapshot.cooldowns();
		// Fire transitions: armed cooldowns whose expiry has now passed.
		Iterator<Map.Entry<ResourceLocation, Long>> it =
				SEEN_COOLDOWNS.entrySet().iterator();
		while (it.hasNext()) {
			var e = it.next();
			// Disarm entries cleared server-side (reset/cancel) — no notice.
			if (!current.containsKey(e.getKey())) {
				it.remove();
				continue;
			}
			if (e.getValue() <= now) {
				it.remove();
				var ability = ClientCharacterState.identity()
						.abilities().get(e.getKey().toString());
				// Only abilities the key can fire: "Frostbite ready, press G"
				// would send the player to a passive.
				if (client.player != null && ability != null && ability.active()) {
					client.player.displayClientMessage(Component.translatable(
							"feedback.lifepath.ability_ready", ability.name(),
							abilityKey.getTranslatedKeyMessage()), true);
				}
			}
		}
		// Arm active cooldowns (re-triggering refreshes the expiry). Entries
		// already expired stay disarmed — they fire exactly once.
		for (var e : current.entrySet()) {
			if (e.getValue() > now) {
				SEEN_COOLDOWNS.put(e.getKey(), e.getValue());
			}
		}
	}

	/** Drops watcher state on disconnect/clear. */
	public static void clear() {
		SEEN_COOLDOWNS.clear();
		keysHintTicks = -1;
	}
}
