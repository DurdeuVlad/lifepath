package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sneaking speed and sweeping damage: 1.20.1 only knows them as the bonus of
 * an enchantment, so the attributes add to that bonus.
 */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
	@ModifyReturnValue(method = "getSneakingSpeedBonus", at = @At("RETURN"))
	private static float lifepath$sneakingSpeed(float bonus, LivingEntity entity) {
		double base = ModAttributes.SNEAKING_SPEED.getDefaultValue();
		return bonus + (float) (ModAttributes.value(entity, ModAttributes.SNEAKING_SPEED, base)
				- base);
	}

	@ModifyReturnValue(method = "getSweepingDamageRatio", at = @At("RETURN"))
	private static float lifepath$sweepingDamage(float ratio, LivingEntity entity) {
		double added = ModAttributes.value(entity, ModAttributes.SWEEPING_DAMAGE_RATIO, 0.0);
		return added == 0.0 ? ratio : Math.min(1.0f, ratio + (float) added);
	}
}
