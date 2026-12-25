package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.producer.VanillaGameplayProducers;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Cook's Collection oven takes → Cooking XP (NeoForge-only, gated by the
 * {@code lifepath.compat.cookscollection.mixins.json} config's
 * {@code requiredMods}). Verified against cookscollection 0.5.7 bytecode:
 * the result slot {@code ModResultSlot extends SlotItemHandler} overrides
 * {@code onTake}, and {@code OvenMenu.quickMoveStack} → {@code Slot.onTake}
 * covers shift-click — the same slot-seam shape as the Farmer's Delight
 * cooking pot, so it emits the same cooking-domain craft activity.
 * Attributed to whoever takes the meal.
 */
@Pseudo
@Mixin(targets = "com.baisylia.cookscollection.screen.slot.ModResultSlot",
		remap = false)
public abstract class CooksCollectionOvenMixin extends Slot {

	private CooksCollectionOvenMixin(Container container, int slot, int x, int y) {
		super(container, slot, x, y);
	}

	/** The slot class has no {@code onTake} of its own to inject into. */
	@Override
	public void onTake(Player player, ItemStack stack) {
		super.onTake(player, stack);
		VanillaGameplayProducers.onCraftOutput(player, stack);
	}
}
