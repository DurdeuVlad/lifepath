package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.producer.VanillaGameplayProducers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BrewingStandMenu.class)
public abstract class BrewingStandMenuMixin {
	// In 1.20.1 a successful shift-click passes the depleted stack to onTake.
	// The first ItemStack local is the copy the menu returns to its caller.
	@WrapOperation(method = "quickMoveStack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/Slot;onTake(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V"))
	private void lifepath$quickBrew(Slot slot, Player player, ItemStack remainder,
			Operation<Void> original, @Local(ordinal = 0) ItemStack moved,
			@Local(argsOnly = true) int index) {
		boolean missed = index >= 0 && index < 3 && remainder.isEmpty();
		original.call(slot, player, remainder);
		if (missed) {
			VanillaGameplayProducers.onBrewingOutput(player, moved);
		}
	}
}
