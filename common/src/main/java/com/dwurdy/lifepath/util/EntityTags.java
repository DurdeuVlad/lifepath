package com.dwurdy.lifepath.util;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;

/**
 * An entity's tags as datapacks written for 1.21 expect them. Vanilla turned
 * {@link MobType} into entity tags in 1.20.5 ({@code #minecraft:undead} and
 * others); on 1.20.1 those follow from the mob's type, for modded mobs too.
 */
public final class EntityTags {
	private EntityTags() {
	}

	/** A new, changeable set of all tags of this entity. */
	public static Set<ResourceLocation> of(Entity entity) {
		Set<ResourceLocation> tags = entity.getType().builtInRegistryHolder()
				.tags().map(TagKey::location)
				.collect(Collectors.toCollection(HashSet::new));
		if (entity instanceof LivingEntity living) {
			tags.addAll(ofMobType(living.getMobType()));
		}
		return tags;
	}

	public static boolean has(Entity entity, ResourceLocation tag) {
		return entity.getType().builtInRegistryHolder()
				.is(TagKey.create(Registries.ENTITY_TYPE, tag))
				|| entity instanceof LivingEntity living
						&& ofMobType(living.getMobType()).contains(tag);
	}

	static Set<ResourceLocation> ofMobType(MobType type) {
		if (type == MobType.UNDEAD) {
			return UNDEAD;
		}
		if (type == MobType.ARTHROPOD) {
			return ARTHROPOD;
		}
		if (type == MobType.ILLAGER) {
			return ILLAGER;
		}
		return type == MobType.WATER ? AQUATIC : Set.of();
	}

	private static final Set<ResourceLocation> UNDEAD =
			tags("undead", "sensitive_to_smite", "inverted_healing_and_harm");
	private static final Set<ResourceLocation> ARTHROPOD =
			tags("arthropod", "sensitive_to_bane_of_arthropods");
	private static final Set<ResourceLocation> ILLAGER = tags("illager");
	private static final Set<ResourceLocation> AQUATIC =
			tags("aquatic", "sensitive_to_impaling");

	private static Set<ResourceLocation> tags(String... paths) {
		return java.util.Arrays.stream(paths).map(ResourceLocation::new)
				.collect(Collectors.toUnmodifiableSet());
	}
}
