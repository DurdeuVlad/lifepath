package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fabric only: Forge 1.20.1 has its own gravity attribute. */
@Mixin(LivingEntity.class)
public abstract class GravityMixin {
	@ModifyExpressionValue(method = "travel",
			at = @At(value = "CONSTANT", args = "doubleValue=0.08", ordinal = 0))
	private double lifepath$gravity(double vanilla) {
		return ModAttributes.value((LivingEntity) (Object) this,
				ModAttributes.GRAVITY, vanilla);
	}
}
