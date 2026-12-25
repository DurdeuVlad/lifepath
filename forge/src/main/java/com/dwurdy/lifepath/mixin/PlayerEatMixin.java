package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.species.DietService;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Asks the diet before an eaten item feeds the player. Forge and vanilla call
 * a different {@code FoodData.eat} here, so each loader has its own copy.
 */
@Mixin(Player.class)
public abstract class PlayerEatMixin {
	@WrapOperation(method = "eat", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/item/Item;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)V",
			remap = false))
	private void lifepath$diet(FoodData food, Item item, ItemStack stack, LivingEntity eater,
			Operation<Void> original) {
		if (DietService.onEat((Player) (Object) this, stack)) {
			original.call(food, item, stack, eater);
		}
	}
}
