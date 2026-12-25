package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Burning time and blast knockback: every fire and every explosion asks this
 * class what the victim's armor takes off, so the attributes join in here.
 */
@Mixin(ProtectionEnchantment.class)
public abstract class ProtectionEnchantmentMixin {
	@ModifyReturnValue(method = "getFireAfterDampener", at = @At("RETURN"))
	private static int lifepath$burningTime(int ticks, LivingEntity entity, int original) {
		return Mth.ceil(ticks * ModAttributes.value(entity, ModAttributes.BURNING_TIME, 1.0));
	}

	@ModifyReturnValue(method = "getExplosionKnockbackAfterDampener", at = @At("RETURN"))
	private static double lifepath$blastKnockback(double push, LivingEntity entity,
			double original) {
		return push * (1.0 - ModAttributes.value(entity,
				ModAttributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.0));
	}
}
