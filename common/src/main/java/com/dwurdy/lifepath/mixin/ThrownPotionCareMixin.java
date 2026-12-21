package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.producer.VanillaCareProducers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Treatment at range: a healing splash potion that reaches someone wounded. */
@Mixin(ThrownPotion.class)
public abstract class ThrownPotionCareMixin {
	@Inject(method = "applySplash", at = @At("HEAD"))
	private void lifepath$splashCare(Iterable<MobEffectInstance> effects, Entity hit,
			CallbackInfo ci) {
		Entity potion = (Entity) (Object) this;
		if (((ThrownPotion) (Object) this).getOwner() instanceof ServerPlayer thrower) {
			VanillaCareProducers.onSplash(thrower, potion, effects);
		}
	}
}
