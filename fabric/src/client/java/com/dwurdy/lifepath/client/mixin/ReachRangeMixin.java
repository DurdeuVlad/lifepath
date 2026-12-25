package com.dwurdy.lifepath.client.mixin;

import com.dwurdy.lifepath.fabric.FabricReach;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Block reach on the client: what the crosshair can hit. */
@Mixin(MultiPlayerGameMode.class)
public abstract class ReachRangeMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@ModifyReturnValue(method = "getPickRange", at = @At("RETURN"))
	private float lifepath$blockReach(float vanilla) {
		return this.minecraft.player == null ? vanilla
				: vanilla + (float) FabricReach.blockBonus(this.minecraft.player);
	}
}
