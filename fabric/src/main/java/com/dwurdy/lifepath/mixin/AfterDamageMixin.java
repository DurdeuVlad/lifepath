package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.fabric.FabricPlatform;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * What newer Fabric API versions offer as
 * {@code ServerLivingEntityEvents.AFTER_DAMAGE}: a living entity took a hit
 * and survived it. The last return of {@code hurt} is only reached when the
 * hit was not ignored (immunity, or the pause after another hit).
 */
@Mixin(LivingEntity.class)
public abstract class AfterDamageMixin {
	@Inject(method = "hurt", at = @At("TAIL"))
	private void lifepath$afterDamage(DamageSource source, float amount,
			CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!self.isDeadOrDying()) {
			boolean blocked = !cir.getReturnValueZ();
			FabricPlatform.afterDamage(self, source, amount, blocked ? 0.0f : amount,
					blocked);
		}
	}
}
