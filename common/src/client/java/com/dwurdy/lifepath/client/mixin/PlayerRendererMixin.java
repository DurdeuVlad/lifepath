package com.dwurdy.lifepath.client.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws small and large species at the size of their hitbox. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	@Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
			at = @At("HEAD"))
	private void lifepath$scale(AbstractClientPlayer player, PoseStack pose, float partialTick,
			CallbackInfo ci) {
		float scale = (float) ModAttributes.value(player, ModAttributes.SCALE, 1.0);
		pose.scale(scale, scale, scale);
	}
}
