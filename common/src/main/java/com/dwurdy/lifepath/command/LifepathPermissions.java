package com.dwurdy.lifepath.command;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.platform.Platform;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;

/**
 * The permission node of each admin command. LuckPerms and similar mods can
 * give or deny them per player; without such a mod each needs operator level
 * {@link #OPERATOR}.
 */
public record LifepathPermissions(String name) implements Predicate<CommandSourceStack> {
	public static final int OPERATOR = 2;

	public static final LifepathPermissions CONFIG = new LifepathPermissions("config");
	public static final LifepathPermissions RELOAD = new LifepathPermissions("reload");
	public static final LifepathPermissions CHARACTER = new LifepathPermissions("character");
	public static final LifepathPermissions SPECIES = new LifepathPermissions("species");
	public static final LifepathPermissions SPECIALIZATION = new LifepathPermissions("specialization");
	public static final LifepathPermissions MORPH = new LifepathPermissions("morph");
	public static final LifepathPermissions CONDITION = new LifepathPermissions("condition");
	public static final LifepathPermissions ATTUNEMENT = new LifepathPermissions("attunement");
	public static final LifepathPermissions UNLOCK = new LifepathPermissions("unlock");
	public static final LifepathPermissions COOLDOWN = new LifepathPermissions("cooldown");
	public static final LifepathPermissions DEBUG = new LifepathPermissions("debug");
	/** Not a command: changing species or specialization in the picker for free. */
	public static final LifepathPermissions RESPEC = new LifepathPermissions("respec");

	/** All of them, for loaders that want nodes declared up front. */
	public static final List<LifepathPermissions> ALL = List.of(CONFIG, RELOAD, CHARACTER,
			SPECIES, SPECIALIZATION, MORPH, CONDITION, ATTUNEMENT, UNLOCK, COOLDOWN, DEBUG, RESPEC);

	/** The full node, such as {@code lifepath.config}. */
	public String node() {
		return LifepathMod.MOD_ID + "." + name;
	}

	@Override
	public boolean test(CommandSourceStack source) {
		return Platform.get().hasPermission(source, node(), OPERATOR);
	}
}
