package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.producer.VanillaCareProducers;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Treatment by hand: compares the patient before and after any interaction, so
 * feeding a wounded wolf, patching a golem and modded bandages all count
 * without naming a single item.
 */
@Mixin(Player.class)
public abstract class PlayerCareMixin {
	@Inject(method = "interactOn", at = @At("HEAD"))
	private void lifepath$beforeCare(Entity target, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir,
			@Share("health") LocalFloatRef health, @Share("curing") LocalBooleanRef curing) {
		health.set(target instanceof LivingEntity living ? living.getHealth() : 0.0f);
		curing.set(VanillaCareProducers.isCuring(target));
	}

	@Inject(method = "interactOn", at = @At("RETURN"))
	private void lifepath$afterCare(Entity target, InteractionHand hand,
			CallbackInfoReturnable<InteractionResult> cir,
			@Share("health") LocalFloatRef health, @Share("curing") LocalBooleanRef curing) {
		if ((Object) this instanceof ServerPlayer player) {
			VanillaCareProducers.onInteracted(player, target, health.get(), curing.get());
		}
	}
}
