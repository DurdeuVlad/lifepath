package com.dwurdy.lifepath.fabric;

import com.dwurdy.lifepath.attribute.ModAttributes;
import net.minecraft.world.entity.player.Player;

/**
 * Interaction range on Fabric 1.20.1, where neither vanilla nor Fabric API
 * has an attribute for it. The mixins add what the player's two reach
 * attributes give beyond vanilla's range to each vanilla distance.
 */
public final class FabricReach {
	private static final double VANILLA_BLOCK = 4.5;
	private static final double VANILLA_ENTITY = 3.0;

	private FabricReach() {
	}

	/** Blocks of reach gained (or lost) for blocks. */
	public static double blockBonus(Player player) {
		return ModAttributes.value(player, ModAttributes.BLOCK_INTERACTION_RANGE,
				VANILLA_BLOCK) - VANILLA_BLOCK;
	}

	/** Blocks of reach gained (or lost) for entities. */
	public static double entityBonus(Player player) {
		return ModAttributes.value(player, ModAttributes.ENTITY_INTERACTION_RANGE,
				VANILLA_ENTITY) - VANILLA_ENTITY;
	}

	/** A squared distance limit, made longer by {@code bonus} blocks. */
	public static double extendSquared(double limit, double bonus) {
		if (bonus == 0.0) {
			return limit;
		}
		double distance = Math.max(0.0, Math.sqrt(limit) + bonus);
		return distance * distance;
	}
}
