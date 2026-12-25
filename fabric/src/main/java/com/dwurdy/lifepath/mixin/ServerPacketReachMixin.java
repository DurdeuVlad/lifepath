package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.fabric.FabricReach;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The server's distance checks for using blocks and for entities. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerPacketReachMixin {
	@Shadow
	public ServerPlayer player;

	@ModifyExpressionValue(method = "handleUseItemOn",
			at = @At(value = "FIELD",
					target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;MAX_INTERACTION_DISTANCE:D"))
	private double lifepath$useReach(double vanilla) {
		return FabricReach.extendSquared(vanilla, FabricReach.blockBonus(this.player));
	}

	@ModifyExpressionValue(method = "handleUseItemOn",
			at = @At(value = "CONSTANT", args = "doubleValue=64.0"))
	private double lifepath$useReachFromFeet(double vanilla) {
		return FabricReach.extendSquared(vanilla, FabricReach.blockBonus(this.player));
	}

	@ModifyExpressionValue(method = "handleInteract",
			at = @At(value = "FIELD",
					target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;MAX_INTERACTION_DISTANCE:D"))
	private double lifepath$entityReach(double vanilla) {
		return FabricReach.extendSquared(vanilla, FabricReach.entityBonus(this.player));
	}
}
