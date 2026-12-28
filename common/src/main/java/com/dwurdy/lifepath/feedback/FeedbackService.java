package com.dwurdy.lifepath.feedback;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.ability.AbilityEngine;
import com.dwurdy.lifepath.character.IdentitySummary;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.event.SkillEvents;
import com.dwurdy.lifepath.network.s2c.FeedbackPayload;
import com.dwurdy.lifepath.registry.LifepathContent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import com.dwurdy.lifepath.network.LifepathNetworking;
import com.dwurdy.lifepath.platform.Platform;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * M6-4 player-feedback service: server-triggered, client-rendered,
 * localized one-shot events (level-ups, milestone unlocks, identity
 * assignment, condition and attunement gain/loss, significant decay, ability
 * denials).
 *
 * <p>Two trigger styles: discrete events ({@link SkillEvents#LEVEL_UP},
 * ability-denial results, decay passes) emit immediately; identity/condition
 * changes are detected by diffing {@link PlayerCharacterData} against the
 * last-synced copy inside {@link #onSync} — the single sync funnel in
 * {@code CharacterManager} covers every mutation path, so no caller needs
 * to remember to notify.
 */
public final class FeedbackService {
	/** What we last sent each player — the diff baseline for {@link #onSync}. */
	record Prev(ResourceLocation speciesId, ResourceLocation specId,
			Set<ResourceLocation> conditions, Set<ResourceLocation> attunements) {
		static Prev of(PlayerCharacterData d) {
			return new Prev(d.speciesId(), d.specializationId(),
					new HashSet<>(d.conditions()), new HashSet<>(d.attunements()));
		}
	}

	/** What changed between two syncs; null fields/empty lists = no change. */
	public record SyncDiff(@Nullable ResourceLocation speciesAssigned,
			@Nullable ResourceLocation specAssigned, List<ResourceLocation> conditionsGained,
			List<ResourceLocation> conditionsLost, List<ResourceLocation> attunementsGained,
			List<ResourceLocation> attunementsLost) {
		public boolean isEmpty() {
			return speciesAssigned == null && specAssigned == null
					&& conditionsGained.isEmpty() && conditionsLost.isEmpty()
					&& attunementsGained.isEmpty() && attunementsLost.isEmpty();
		}
	}

	private static final Map<UUID, Prev> PREVIOUS = new ConcurrentHashMap<>();
	private static boolean initialized;

	private FeedbackService() {
	}

	/** Registers the level-up listener + disconnect cleanup. Idempotent. */
	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		SkillEvents.LEVEL_UP.register(FeedbackService::onLevelUp);
		Platform.get().onPlayerDisconnect(player -> PREVIOUS.remove(player.getUUID()));
	}

	/** Pure diff — baseline vs current data. Baseline {@code null} means
	 * first sync (join): current state becomes the baseline with no messages. */
	public static SyncDiff diff(@Nullable Prev prev, PlayerCharacterData data) {
		ResourceLocation species = null, spec = null;
		if (prev == null) {
			return new SyncDiff(null, null, List.of(), List.of(), List.of(), List.of());
		}
		if (data.speciesId() != null && !data.speciesId().equals(prev.speciesId())) {
			species = data.speciesId();
		}
		if (data.specializationId() != null
				&& !data.specializationId().equals(prev.specId())) {
			spec = data.specializationId();
		}
		return new SyncDiff(species, spec,
				missingFrom(prev.conditions(), data.conditions()),
				missingFrom(data.conditions(), prev.conditions()),
				missingFrom(prev.attunements(), data.attunements()),
				missingFrom(data.attunements(), prev.attunements()));
	}

	/** The ids that are in {@code ids} but not in {@code base}. */
	private static List<ResourceLocation> missingFrom(Collection<ResourceLocation> base,
			Collection<ResourceLocation> ids) {
		List<ResourceLocation> out = new ArrayList<>(ids);
		out.removeAll(base);
		return out;
	}

	/**
	 * "Air attunement": the bare name would read "Gained: Air". It travels as
	 * the argument of the condition kinds, with the English text as fallback,
	 * because a client from before this message existed would show the raw lang
	 * key of a kind it doesn't know.
	 */
	static Component attunementName(ResourceLocation id) {
		return Component.translatableWithFallback("feedback.lifepath.attunement",
				"%s attunement", IdentitySummary.displayNameComponent(id));
	}

	/**
	 * Called from the character-sync funnel AFTER the payload sends. Emits
	 * the diff messages, then stores the new baseline.
	 */
	public static void onSync(ServerPlayer player, PlayerCharacterData data) {
		if (player == null || data == null) {
			return;
		}
		SyncDiff d = diff(PREVIOUS.get(player.getUUID()), data);
		if (!d.isEmpty()) {
			if (d.speciesAssigned() != null) {
				send(player, "species_assigned",
						IdentitySummary.displayNameComponent(d.speciesAssigned()));
			}
			if (d.specAssigned() != null) {
				send(player, "spec_assigned",
						IdentitySummary.displayNameComponent(d.specAssigned()));
			}
			for (ResourceLocation c : d.conditionsGained()) {
				send(player, "condition_gained",
						IdentitySummary.displayNameComponent(c));
			}
			for (ResourceLocation c : d.conditionsLost()) {
				send(player, "condition_lost",
						IdentitySummary.displayNameComponent(c));
			}
			for (ResourceLocation a : d.attunementsGained()) {
				send(player, "condition_gained", attunementName(a));
			}
			for (ResourceLocation a : d.attunementsLost()) {
				send(player, "condition_lost", attunementName(a));
			}
		}
		PREVIOUS.put(player.getUUID(), Prev.of(data));
	}

	/** LEVEL_UP listener — level message + any milestones crossed. */
	private static void onLevelUp(ServerPlayer player, ResourceLocation skillId,
			int oldLevel, int newLevel,
			com.dwurdy.lifepath.event.ActivityEvent source) {
		Component skillName = IdentitySummary.displayNameComponent(skillId);
		send(player, "level_up", skillName, Component.literal(String.valueOf(newLevel)));
		SkillDefinition def = LifepathContent.skills().get(skillId);
		if (def != null) {
			for (SkillDefinition.Milestone m : def.milestones()) {
				if (m.level() > oldLevel && m.level() <= newLevel) {
					send(player, "milestone", skillName,
							Component.literal(String.valueOf(m.level())),
							Component.literal(m.descriptionKey()));
				}
			}
		}
	}

	/** "Significant decay" — a skill that lost whole levels. */
	public static void decayed(ServerPlayer player, ResourceLocation skillId,
			int levelsLost) {
		if (levelsLost > 0) {
			send(player, "decay", IdentitySummary.displayNameComponent(skillId),
					Component.literal(String.valueOf(levelsLost)));
		}
	}

	/**
	 * Ability-activation denial with a human reason (M6-4 "denied with
	 * reason, phrased helpfully").
	 */
	public static void abilityDenied(ServerPlayer player,
			ResourceLocation abilityId, AbilityEngine.Outcome outcome) {
		String reason = switch (outcome) {
			case ON_COOLDOWN -> "cooldown";
			case CONDITIONS_FAILED -> "conditions";
			case COST_UNMET -> "cost";
			case NO_TARGETS -> "no_target";
			case NOT_OWNED -> com.dwurdy.lifepath.network.c2s.ActivateAbilityPayload
					.AUTO.equals(abilityId) ? "no_ability" : "unavailable";
			default -> "unavailable";
		};
		long secs = com.dwurdy.lifepath.ability.CooldownService
				.remainingMillis(com.dwurdy.lifepath.character
								.CharacterManager.getCharacter(player),
						abilityId, System.currentTimeMillis()) / 1000L;
		// The AUTO sentinel reaches here only when nothing ACTIVE was owned —
		// show a plain label instead of leaking the wire id to the player.
		Component name = com.dwurdy.lifepath.network.c2s
				.ActivateAbilityPayload.AUTO.equals(abilityId)
				? Component.translatable("feedback.lifepath.ability_label")
				: IdentitySummary.displayNameComponent(abilityId);
		send(player, "ability_denied", name, Component.literal(reason),
				Component.literal(String.valueOf(secs)));
	}

	/** Milestone-ability grant notice — "Learned: X" (B5). */
	public static void abilityLearned(ServerPlayer player, ResourceLocation abilityId) {
		send(player, "ability_learned",
				IdentitySummary.displayNameComponent(abilityId));
	}

	/**
	 * Decay pass with feedback (M6-4): runs {@code applyLazyAll} and reports
	 * each skill that lost whole levels — "significant decay". Returns the
	 * changed-count so callers keep their dirty/sync semantics.
	 */
	public static int applyDecayWithFeedback(ServerPlayer player, long now) {
		var data = com.dwurdy.lifepath.character.CharacterManager
				.getCharacter(player);
		Map<ResourceLocation, Integer> before = new java.util.HashMap<>();
		for (Map.Entry<ResourceLocation, ?> e : data.skills().entrySet()) {
			before.put(e.getKey(),
					((com.dwurdy.lifepath.skill.SkillProgress)
							e.getValue()).level());
		}
		int changed = com.dwurdy.lifepath.skill.SkillDecayService
				.applyLazyAll(data, now);
		if (changed > 0) {
			for (Map.Entry<ResourceLocation, Integer> e : before.entrySet()) {
				var after = data.skill(e.getKey());
				if (after != null && after.level() < e.getValue()) {
					decayed(player, e.getKey(), e.getValue() - after.level());
				}
			}
		}
		return changed;
	}

	/** Sends one feedback packet; no-ops for null/offline players. Args are
	 *  components so translatable-with-fallback names resolve per-client. */
	public static void send(@Nullable ServerPlayer player, String kind,
			Component... args) {
		if (player == null) {
			return;
		}
		try {
			LifepathNetworking.sendTo(player,
					new FeedbackPayload(kind, List.of(args)));
		} catch (Exception e) {
			LifepathMod.LOGGER.error("failed to send feedback {} to {}", kind,
					player.getUUID(), e);
		}
	}

	/** Test hook: drops all baselines + init flag. */
	static void resetForTests() {
		PREVIOUS.clear();
		initialized = false;
	}
}
