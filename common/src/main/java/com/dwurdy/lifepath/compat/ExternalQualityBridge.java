package com.dwurdy.lifepath.compat;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.platform.Platform;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Writes Lifepath quality as Overgeared's own forging quality (POOR to
 * MASTER), so forged output gets Overgeared's durability and mining speed
 * multipliers. Goes through Overgeared's {@code ForgingQualityHelper} by
 * reflection; without the mod nothing happens.
 *
 * <p>Kaleidoscope Cookery is not covered on 1.20.1: its dishes only carry a
 * quality on 1.21, here the pot turns quality into extra portions instead.
 */
public final class ExternalQualityBridge {
	private ExternalQualityBridge() {}

	private static final String MOD = "overgeared";

	private static final TagKey<Item> FORGED_OUTPUTS =
			TagKey.create(Registries.ITEM, LifepathMod.id("forged_outputs"));

	private static final Map<String, String> FORGING_TIERS = Map.of(
			"crude", "POOR",
			"poor", "WELL",
			"standard", "EXPERT",
			"fine", "PERFECT",
			"masterwork", "MASTER");

	/** Safe no-op for {@code null} or unknown tiers, other items and a missing mod. */
	public static void apply(ItemStack stack, @Nullable String lifepathTier) {
		String quality = lifepathTier == null ? null : FORGING_TIERS.get(lifepathTier);
		// Forged items only: never stamp wheat with a forging grade.
		if (quality == null || !Platform.get().isModLoaded(MOD) || !isForged(stack)) {
			return;
		}
		applyForgingQuality(stack, quality);
	}

	private static boolean isForged(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(MOD)
				|| stack.is(FORGED_OUTPUTS);
	}

	/** {@code ForgingQualityHelper.applyQuality(ItemStack, ForgingQuality)}. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void applyForgingQuality(ItemStack stack, String quality) {
		try {
			Class<?> qualityEnum = Class.forName("net.stirdrem.overgeared.ForgingQuality");
			Object value = Enum.valueOf((Class) qualityEnum, quality);
			Class.forName("net.stirdrem.overgeared.util.ForgingQualityHelper")
					.getMethod("applyQuality", ItemStack.class, qualityEnum)
					.invoke(null, stack, value);
		} catch (ReflectiveOperationException | RuntimeException e) {
			LifepathMod.LOGGER.debug("Overgeared quality {} not applied: {}", quality, e.toString());
		}
	}
}
