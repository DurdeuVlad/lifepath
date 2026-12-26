package com.dwurdy.lifepath.config;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.ability.AbilityEngine;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.content.AbilityDefinition;
import com.dwurdy.lifepath.morph.MorphService;
import com.dwurdy.lifepath.platform.Platform;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.selection.SelectionService;
import com.dwurdy.lifepath.species.SpeciesScaleService;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Brings online players in line after the config was loaded again. Most values
 * are read whenever they are needed; this covers what was already applied to
 * a player or sent to a client.
 */
public final class LiveSettings {
	/** Differs from every generation, so the first tick checks the files too. */
	private static int applied = -1;

	private LiveSettings() {
	}

	public static void init() {
		Platform.get().onEndServerTick(server -> {
			if (applied != LifepathConfig.generation()) {
				applied = LifepathConfig.generation();
				apply(server);
			}
		});
	}

	private static void apply(MinecraftServer server) {
		warnAboutUnknownContent();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			try {
				PlayerCharacterData data = CharacterManager.getCharacter(player);
				if (!canMorph(data)) {
					MorphService.endMorph(player, data);
				}
				SpeciesScaleService.apply(player);
				CharacterManager.syncCharacter(player);
				SelectionService.pushCatalog(player);
			} catch (Exception e) {
				LifepathMod.LOGGER.error("could not apply changed settings to {}",
						player.getUUID(), e);
			}
		}
	}

	private static boolean canMorph(PlayerCharacterData data) {
		if (!LifepathConfig.getOrDefault(LifepathSettings.ABILITIES, "enabled", true)) {
			return false;
		}
		for (ResourceLocation id : AbilityEngine.ownedAbilities(data)) {
			AbilityDefinition ability = LifepathContent.abilities().get(id);
			if (ability != null && ability.actions().stream()
					.anyMatch(action -> action.type().equals(MorphService.TOGGLE_ACTION))) {
				return true;
			}
		}
		return false;
	}

	/** A typo in an id changes nothing in the game, so the log has to name it. */
	private static void warnAboutUnknownContent() {
		FoodLists.warnAboutUnknown();
		for (ContentToggles.Kind kind : ContentToggles.Kind.values()) {
			for (Object entry : kind.entries()) {
				if (kind.matching(String.valueOf(entry)).isEmpty()) {
					LifepathMod.LOGGER.warn("config {}: '{}' in {} matches nothing that is loaded",
							kind.file().getPath() + ".toml", entry, kind.key());
				}
			}
		}
		for (Map.Entry<String, Object> line : LifepathConfig.values(LifepathSettings.SKILLS).entrySet()) {
			if (LifepathSettings.isUnknownSkill(line.getKey())) {
				LifepathMod.LOGGER.warn("config skills.toml: no skill is loaded for '{}'", line.getKey());
			}
		}
	}
}
