package com.dwurdy.lifepath.relation;

import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.content.RelationDefinition;
import com.dwurdy.lifepath.content.SpeciesDefinition;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.species.SpeciesService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

/**
 * Generic mob-disposition gate (M5-4): a species' optional
 * {@code mob_dispositions} def decides whether a mob's target predicate may
 * select this character. Consulted inside {@code TargetPredicate.test} — the
 * single predicate behind goal-driven targeting (active target selection,
 * revenge, defend). No rules → vanilla behavior.
 */
public final class DispositionService {
	private DispositionService() {
	}

	/** The species' relation def, or null when none is declared/loaded. */
	@Nullable
	public static RelationDefinition relationOf(@Nullable PlayerCharacterData data) {
		if (data == null) {
			return null;
		}
		SpeciesDefinition species = SpeciesService.active(data);
		if (species == null || species.mobDispositions().isEmpty()) {
			return null;
		}
		return LifepathContent.relations().get(species.mobDispositions().get());
	}

	/**
	 * Should {@code mobType} be barred from targeting this character?
	 * {@code NEUTRAL}/{@code FRIENDLY} suppress; {@code HOSTILE} and
	 * unmatched rules leave vanilla targeting alone.
	 */
	public static boolean blocksTargeting(@Nullable PlayerCharacterData data,
			EntityType<?> mobType) {
		RelationDefinition def = relationOf(data);
		if (def == null) {
			return false;
		}
		ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(mobType);
		var entry = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(mobType);
		var disposition = def.dispositionFor(typeId, entry);
		return disposition != null && disposition.suppressesTargeting();
	}
}
