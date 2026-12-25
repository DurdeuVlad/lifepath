package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.fabric.FabricReach;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The server's distance check for digging. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerGameModeReachMixin {
	@Shadow
	@Final
	protected ServerPlayer player;

	@ModifyExpressionValue(method = "handleBlockBreakAction",
			at = @At(value = "FIELD",
					target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;MAX_INTERACTION_DISTANCE:D"))
	private double lifepath$digReach(double vanilla) {
		return FabricReach.extendSquared(vanilla, FabricReach.blockBonus(this.player));
	}
}
