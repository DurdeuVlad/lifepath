package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Falling, breathing, stepping and walking attributes, each applied where
 * 1.21 applies it. Entities without the attributes (everything but players)
 * read the default and behave as before.
 */
@Mixin(LivingEntity.class)
public abstract class LivingAttributesMixin {
	@Unique
	private double lifepath$attribute(net.minecraft.world.entity.ai.attributes.Attribute attribute) {
		return ModAttributes.value((LivingEntity) (Object) this, attribute,
				attribute.getDefaultValue());
	}

	/** Vanilla subtracts its own 3 blocks later, so remove only the rest here. */
	@ModifyVariable(method = "calculateFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float lifepath$safeFall(float distance) {
		return distance - (float) (lifepath$attribute(ModAttributes.SAFE_FALL_DISTANCE) - 3.0);
	}

	@ModifyVariable(method = "calculateFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float lifepath$fallDamage(float multiplier) {
		return multiplier * (float) lifepath$attribute(ModAttributes.FALL_DAMAGE_MULTIPLIER);
	}

	@Inject(method = "decreaseAirSupply", at = @At("HEAD"), cancellable = true)
	private void lifepath$holdBreath(int air, CallbackInfoReturnable<Integer> cir) {
		double bonus = lifepath$attribute(ModAttributes.OXYGEN_BONUS);
		if (bonus > 0.0 && ((LivingEntity) (Object) this).getRandom().nextDouble()
				>= 1.0 / (bonus + 1.0)) {
			cir.setReturnValue(air);
		}
	}

	@ModifyReturnValue(method = "getBlockSpeedFactor", at = @At("RETURN"))
	private float lifepath$slowBlocks(float factor) {
		return Mth.lerp((float) lifepath$attribute(ModAttributes.MOVEMENT_EFFICIENCY),
				factor, 1.0f);
	}

	@ModifyReturnValue(method = "maxUpStep", at = @At("RETURN"))
	private float lifepath$stepHeight(float height) {
		return Math.max(0.0f, height + (float) (lifepath$attribute(ModAttributes.STEP_HEIGHT)
				- ModAttributes.STEP_HEIGHT.getDefaultValue()));
	}

	/**
	 * The Depth Strider level that {@code travel} reads into a float: level 3
	 * is full speed, which is 1 for the attribute. Vanilla caps the sum at 3.
	 */
	@ModifyVariable(method = "travel", at = @At(value = "STORE", ordinal = 0), ordinal = 2)
	private float lifepath$waterMovement(float depthStrider) {
		return depthStrider + 3.0f
				* (float) lifepath$attribute(ModAttributes.WATER_MOVEMENT_EFFICIENCY);
	}
}
