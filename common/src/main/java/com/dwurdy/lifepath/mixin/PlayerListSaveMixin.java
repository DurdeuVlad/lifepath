package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.character.CharacterManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Writes the live character into the player right before vanilla writes the
 * player to disk. Autosaves, {@code /save-all} and backup mods then always
 * capture skills and inventory from the same moment, instead of skills from up
 * to one flush interval earlier.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListSaveMixin {
	@Inject(method = "save", at = @At("HEAD"))
	private void lifepath$saveCharacter(ServerPlayer player, CallbackInfo ci) {
		CharacterManager.saveCharacter(player);
	}
}
