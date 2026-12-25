package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gives every player the attributes 1.20.1 lacks, see {@link ModAttributes}. */
@Mixin(Player.class)
public abstract class PlayerAttributesMixin {
	@ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
	private static AttributeSupplier.Builder lifepath$addAttributes(
			AttributeSupplier.Builder builder) {
		ModAttributes.addTo(builder);
		return builder;
	}
}
