package com.dwurdy.lifepath.fabric;

import com.dwurdy.lifepath.LifepathMod;
import java.lang.reflect.Method;
import net.minecraft.commands.CommandSourceStack;
import org.jetbrains.annotations.Nullable;

/**
 * Asks fabric-permissions-api, which LuckPerms brings along on Fabric. Called
 * by reflection because the mod works without it and most servers don't have it.
 */
final class FabricPermissions {
	private static final String API = "me.lucko.fabric.api.permissions.v0.Permissions";
	/** {@code Permissions.check(source, node, defaultOperatorLevel)}, or null without the API. */
	private static final @Nullable Method CHECK = findCheck();

	private FabricPermissions() {
	}

	/** Found by what it accepts: the name of its first parameter's type is remapped. */
	private static @Nullable Method findCheck() {
		try {
			for (Method method : Class.forName(API).getMethods()) {
				Class<?>[] types = method.getParameterTypes();
				if (method.getName().equals("check") && method.getReturnType() == boolean.class
						&& types.length == 3 && types[0].isAssignableFrom(CommandSourceStack.class)
						&& types[1] == String.class && types[2] == int.class) {
					return method;
				}
			}
			LifepathMod.LOGGER.warn("fabric-permissions-api has no usable check; operator levels decide");
		} catch (ClassNotFoundException | LinkageError e) {
			LifepathMod.LOGGER.debug("no fabric-permissions-api; operator levels decide");
		}
		return null;
	}

	static boolean check(CommandSourceStack source, String node, int level) {
		if (CHECK == null) {
			return source.hasPermission(level);
		}
		try {
			return (Boolean) CHECK.invoke(null, source, node, level);
		} catch (ReflectiveOperationException e) {
			LifepathMod.LOGGER.error("permission check for {} failed; the operator level decides", node, e);
			return source.hasPermission(level);
		}
	}
}
