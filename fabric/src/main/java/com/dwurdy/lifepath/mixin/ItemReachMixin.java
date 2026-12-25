package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.fabric.FabricReach;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Block reach of items that look for their target themselves: buckets, boats. */
@Mixin(Item.class)
public abstract class ItemReachMixin {
	@ModifyExpressionValue(method = "getPlayerPOVHitResult",
			at = @At(value = "CONSTANT", args = "doubleValue=5.0"))
	private static double lifepath$reach(double vanilla, Level level, Player player,
			ClipContext.Fluid fluid) {
		return vanilla + FabricReach.blockBonus(player);
	}
}
