package com.dwurdy.lifepath.selection;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.ability.CooldownService;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.command.LifepathPermissions;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Who may change species or specialization after the first pick, how often
 * and for what price ({@code selection.toml}).
 */
final class ChangePolicy {
	private static final long HOUR_MS = 3_600_000L;
	private static final long MINUTE_MS = 60_000L;
	/**
	 * When the player last picked, kept beside the ability timers: those
	 * markers survive every cleanup and are never sent to the client.
	 */
	static final ResourceLocation SPECIES_PICK = pickKey("species_pick");
	static final ResourceLocation SPECIALIZATION_PICK = pickKey("specialization_pick");

	/**
	 * @param open   the player may change right now
	 * @param free   operators' terms: no price, no waiting, no limits
	 * @param cost   experience levels a change costs
	 * @param notice what the player should know about price or waiting, or null
	 */
	record Terms(boolean open, boolean free, int cost, @Nullable Component notice) {
		static final Terms FREE = new Terms(true, true, 0, null);
		static final Terms CLOSED = new Terms(false, false, 0, null);

		void charge(ServerPlayer player) {
			if (cost > 0) {
				player.giveExperienceLevels(-cost);
			}
		}
	}

	private ChangePolicy() {
	}

	static Terms species(ServerPlayer player, PlayerCharacterData data) {
		return terms("species_change", "operators", SPECIES_PICK, player, data);
	}

	static Terms specialization(ServerPlayer player, PlayerCharacterData data) {
		return terms("specialization_change", "nobody", SPECIALIZATION_PICK, player, data);
	}

	static boolean specializationChangeForEveryone() {
		return LifepathConfig.getOrDefault(LifepathSettings.SELECTION,
				"specialization_change", "nobody").equals("everyone");
	}

	private static Terms terms(String key, String fallback, ResourceLocation lastPick,
			ServerPlayer player, PlayerCharacterData data) {
		String who = LifepathConfig.getOrDefault(LifepathSettings.SELECTION, key, fallback);
		return terms(who, mayRespec(player), player.experienceLevel,
				data.cooldowns().get(lastPick), System.currentTimeMillis());
	}

	/** Pure core of the rule. {@code lastPick} is null when no pick was recorded. */
	static Terms terms(String who, boolean operator, int levels, @Nullable Long lastPick, long now) {
		if (who.equals("nobody") || who.equals("operators") && !operator) {
			return Terms.CLOSED;
		}
		if (operator) {
			return Terms.FREE;
		}
		long cooldown = (long) (LifepathConfig.getOrDefault(LifepathSettings.SELECTION,
				"change_cooldown_hours", 24.0) * HOUR_MS);
		// A clock that was set back must not lock anybody out for longer.
		long wait = lastPick == null ? 0 : Math.min(cooldown, lastPick + cooldown - now);
		if (wait > 0) {
			long minutes = (wait + MINUTE_MS - 1) / MINUTE_MS;
			return new Terms(false, false, 0, Component.translatableWithFallback(
					"text.lifepath.change.wait", "You can change again in %s h %s min.",
					minutes / 60, minutes % 60).withStyle(ChatFormatting.GOLD));
		}
		int cost = LifepathConfig.getOrDefault(LifepathSettings.SELECTION, "change_cost_levels", 0);
		if (cost <= 0) {
			return new Terms(true, false, 0, null);
		}
		return new Terms(levels >= cost, false, cost, Component.translatableWithFallback(
				"text.lifepath.change.cost", "A change costs %s experience levels. You have %s.",
				cost, levels).withStyle(ChatFormatting.GOLD));
	}

	private static boolean mayRespec(ServerPlayer player) {
		var server = player.getServer();
		return server != null && server.isSingleplayer()
				|| LifepathPermissions.RESPEC.test(player.createCommandSourceStack());
	}

	static void recordSpeciesPick(PlayerCharacterData data) {
		data.setCooldown(SPECIES_PICK, System.currentTimeMillis());
	}

	static void recordSpecializationPick(PlayerCharacterData data) {
		data.setCooldown(SPECIALIZATION_PICK, System.currentTimeMillis());
	}

	private static ResourceLocation pickKey(String name) {
		return LifepathMod.id(CooldownService.SCHEDULE_PREFIX + "engine/" + name);
	}
}
