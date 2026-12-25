package com.dwurdy.lifepath.character.persistence;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.platform.Platform;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Brings characters along when a world moves from Lifepath for Forge 1.20.1.
 *
 * <p>That version keeps the character in Forge's extra player data
 * ({@code ForgeData / PlayerPersisted / lifepath:character_data}). NeoForge
 * 1.21.1 only reads {@code NeoForgeData} and drops the rest on the next save,
 * so the character has to be picked up while the old player file is being read.
 * Both versions store the same blob; {@link CharacterPersistence} migrates it
 * like any other.
 */
public final class Forge1201Character {
	private static final String FORGE_DATA = "ForgeData";
	private static final String PLAYER_PERSISTED = "PlayerPersisted";
	private static final String CHARACTER = LifepathMod.MOD_ID + ":character_data";

	private Forge1201Character() {
	}

	/** The character a Forge 1.20.1 player file holds; empty if there is none. */
	public static CompoundTag find(CompoundTag playerFile) {
		return playerFile.getCompound(FORGE_DATA)
				.getCompound(PLAYER_PERSISTED)
				.getCompound(CHARACTER);
	}

	/** Takes over the old character, unless the player already has one here. */
	public static void adopt(ServerPlayer player, CompoundTag playerFile) {
		CompoundTag old = find(playerFile);
		if (old.isEmpty()) {
			return;
		}
		CompoundTag current = Platform.get().getCharacterData(player);
		if (current != null && !current.isEmpty()) {
			return;
		}
		Platform.get().setCharacterData(player, old.copy());
		LifepathMod.LOGGER.info("took over the Minecraft 1.20.1 character of {}", player.getUUID());
	}
}
