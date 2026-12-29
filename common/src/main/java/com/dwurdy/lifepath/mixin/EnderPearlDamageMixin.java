package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.ability.PearlDamage;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Marks the damage of an ender pearl landing, see {@link PearlDamage}. */
@Mixin(ThrownEnderpearl.class)
public abstract class EnderPearlDamageMixin {

	@ModifyExpressionValue(method = "onHit", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/damagesource/DamageSources;fall()Lnet/minecraft/world/damagesource/DamageSource;"))
	private DamageSource lifepath$markPearlDamage(DamageSource fall) {
		return new PearlDamage(fall);
	}
}
