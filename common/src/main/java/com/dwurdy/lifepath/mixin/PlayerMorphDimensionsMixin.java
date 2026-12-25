package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.dwurdy.lifepath.morph.MorphDisguise;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The player's hitbox and eye height: first the morph form's (M-4), then the
 * {@link ModAttributes#SCALE} of small and large species, which vanilla only
 * has from 1.20.5 on. Both sides run this: the server for the real collision
 * box, the client for prediction and the camera.
 *
 * <p>Pose variants intentionally collapse to the form's base box: the
 * animal's own sleeping or swimming profile is not mapped to player poses.
 * A sleeping player keeps vanilla's box.
 */
@Mixin(Player.class)
public abstract class PlayerMorphDimensionsMixin {
	@Unique
	private float lifepath$appliedScale = 1.0f;

	@ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
	private EntityDimensions lifepath$dimensions(EntityDimensions original, Pose pose) {
		if (pose == Pose.SLEEPING) {
			return original;
		}
		EntityDimensions form = MorphDisguise.dimsFor((Player) (Object) this);
		EntityDimensions dims = form != null ? form : original;
		float scale = lifepath$scale();
		return scale == 1.0f ? dims : dims.scale(scale);
	}

	@ModifyReturnValue(method = "getStandingEyeHeight", at = @At("RETURN"))
	private float lifepath$eyeHeight(float original, Pose pose, EntityDimensions dims) {
		return MorphDisguise.eyeHeightFor((Player) (Object) this, original) * lifepath$scale();
	}

	/** The box is only computed on demand, so ask again when the scale changed. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void lifepath$refreshScale(CallbackInfo ci) {
		float scale = lifepath$scale();
		if (scale != lifepath$appliedScale) {
			lifepath$appliedScale = scale;
			((Player) (Object) this).refreshDimensions();
		}
	}

	@Unique
	private float lifepath$scale() {
		return (float) ModAttributes.value((Player) (Object) this, ModAttributes.SCALE, 1.0);
	}
}
