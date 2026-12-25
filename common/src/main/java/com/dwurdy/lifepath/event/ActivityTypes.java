package com.dwurdy.lifepath.event;

import net.minecraft.resources.ResourceLocation;

/**
 * Canonical activity-type ids. These are domain VOCABULARY (what kinds of
 * activity exist at all), not content identity — adding a type is a constant
 * or a datapack reference, never a new class.
 */
public final class ActivityTypes {
	private ActivityTypes() {
	}

	public static final ResourceLocation MINING = new ResourceLocation("lifepath", "mining");
	public static final ResourceLocation FARMING = new ResourceLocation("lifepath", "farming");
	public static final ResourceLocation SMITHING = new ResourceLocation("lifepath", "smithing");
	public static final ResourceLocation FISHING = new ResourceLocation("lifepath", "fishing");
	public static final ResourceLocation CRAFTING = new ResourceLocation("lifepath", "crafting");
	public static final ResourceLocation COMBAT = new ResourceLocation("lifepath", "combat");
	/** Ranged kills — emitted alongside {@link #COMBAT} for projectile kills (M8-3). */
	public static final ResourceLocation ARCHERY = new ResourceLocation("lifepath", "archery");
	/** Hostile damage survived — emitted when a mob damages a player (M8-3). */
	public static final ResourceLocation DEFENCE = new ResourceLocation("lifepath", "defence");
	/** Potion take-outs from a brewing stand (M24 Brewer). */
	public static final ResourceLocation BREWING = new ResourceLocation("lifepath", "brewing");
	/** Animal care: feed/breed/birth/milk/shear/groom interactions. */
	public static final ResourceLocation HUSBANDRY = new ResourceLocation("lifepath", "husbandry");
	/** Song/spell performance — SpellEngine SPELL_CAST completions. */
	public static final ResourceLocation PERFORMANCE = new ResourceLocation("lifepath", "performance");
	/** Instrument play — melody starts (Immersive Melodies when present). */
	public static final ResourceLocation MUSIC = new ResourceLocation("lifepath", "music");
	/** Medical diagnosis — reserved; emitters arrive with Medic mod intake. */
	public static final ResourceLocation DIAGNOSIS = new ResourceLocation("lifepath", "diagnosis");
	/** Medical treatment — reserved; emitters arrive with Medic mod intake. */
	public static final ResourceLocation TREATMENT = new ResourceLocation("lifepath", "treatment");
}
