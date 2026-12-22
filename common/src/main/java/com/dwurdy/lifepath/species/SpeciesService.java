package com.dwurdy.lifepath.species;

import com.dwurdy.lifepath.ability.AbilityEngine;
import com.dwurdy.lifepath.ability.CooldownService;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.morph.MorphService;
import com.dwurdy.lifepath.registry.LifepathContent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The one way to change a character's species, shared by the picker and the
 * admin command so neither can leave parts of the old species behind.
 */
public final class SpeciesService {
	private SpeciesService() {
	}

	/** Live path: swaps the species and clears the old one's leftovers. Callers sync. */
	public static void change(ServerPlayer player, PlayerCharacterData data,
			ResourceLocation speciesId) {
		// The new species may not carry the toggle ability, and a stranded
		// active shape could never demorph.
		MorphService.clearActiveMorph(player, data);
		assign(data, speciesId);
		SpeciesScaleService.apply(player);
		CharacterManager.markDirty(player);
	}

	/** Data core: species, morph pick, meters and cooldowns move together. */
	static void assign(PlayerCharacterData data, ResourceLocation speciesId) {
		data.setSpeciesId(speciesId);
		data.setMorph(null);
		dropForeignResources(data);
		Set<ResourceLocation> owned = AbilityEngine.ownedAbilities(data);
		for (ResourceLocation id : new ArrayList<>(data.cooldowns().keySet())) {
			if (!CooldownService.isScheduleKey(id) && !owned.contains(id)) {
				data.removeCooldown(id);
			}
		}
	}

	/**
	 * Removes meters that belong to some other species: an ex-Iceborn must not
	 * keep a temperature that still slows and burns them. Meters no species
	 * declares (external integrations, datapack pools) are left alone.
	 */
	public static void dropForeignResources(PlayerCharacterData data) {
		Set<ResourceLocation> foreign = new HashSet<>();
		LifepathContent.species().all().values()
				.forEach(def -> foreign.addAll(def.resources()));
		var species = data.speciesId() == null ? null
				: LifepathContent.species().get(data.speciesId());
		if (species != null) {
			species.resources().forEach(foreign::remove);
		}
		for (ResourceLocation conditionId : data.conditions()) {
			var condition = LifepathContent.conditions().get(conditionId);
			if (condition != null) {
				condition.resources().forEach(foreign::remove);
			}
		}
		foreign.forEach(data::removeResource);
	}
}
