package com.dwurdy.lifepath.ability;

import net.minecraft.world.damagesource.DamageSource;

/**
 * The hit a player takes from their own ender pearl. Vanilla deals it as plain
 * fall damage and has no {@code ender_pearl} damage type before 1.21.2, so the
 * {@code damage_type} condition could not tell it from a fall. It still is fall
 * damage for everything else: boots, tags and other mods see no difference.
 */
public final class PearlDamage extends DamageSource {
	/** The id newer Minecraft versions use for this damage. */
	static final String ID = "minecraft:ender_pearl";

	public PearlDamage(DamageSource fall) {
		super(fall.typeHolder());
	}
}
