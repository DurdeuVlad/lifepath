package com.dwurdy.lifepath.neoforge;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.command.LifepathPermissions;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

/** Lifepath's permission nodes on NeoForge's own permission API, which LuckPerms answers. */
final class NeoforgePermissions {
	private static final Map<String, PermissionNode<Boolean>> NODES = LifepathPermissions.ALL.stream()
			.map(permission -> new PermissionNode<>(LifepathMod.MOD_ID, permission.name(),
					PermissionTypes.BOOLEAN, (player, uuid, context) -> player != null
							&& player.hasPermissions(LifepathPermissions.OPERATOR)))
			.collect(Collectors.toUnmodifiableMap(PermissionNode::getNodeName, Function.identity()));

	private NeoforgePermissions() {
	}

	static void register() {
		NeoForge.EVENT_BUS.addListener(PermissionGatherEvent.Nodes.class,
				event -> event.addNodes(NODES.values().toArray(PermissionNode<?>[]::new)));
		// Last, so that a permissions mod has loaded the player's data.
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerEvent.PlayerLoggedInEvent.class,
				event -> resendCommands(event.getEntity()));
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerEvent.PlayerRespawnEvent.class,
				event -> resendCommands(event.getEntity()));
	}

	/**
	 * The game sends the command list before the player is in the world, when
	 * {@link #check} still goes by operator level. Send it again to players
	 * whose nodes say something else.
	 */
	private static void resendCommands(Player who) {
		if (who instanceof ServerPlayer player && NODES.values().stream().anyMatch(
				node -> PermissionAPI.getPermission(player, node)
						!= player.hasPermissions(LifepathPermissions.OPERATOR))) {
			player.server.getCommands().sendCommands(player);
		}
	}

	static boolean check(CommandSourceStack source, String name, int level) {
		PermissionNode<Boolean> node = NODES.get(name);
		// The API knows players only; the console and command blocks go by their level.
		// So does a source raised above the player, such as a function or /execute.
		if (node == null || !(source.getEntity() instanceof ServerPlayer player)
				|| source.hasPermission(level) && !player.hasPermissions(level)) {
			return source.hasPermission(level);
		}
		// LuckPerms throws for a player who is not in the world yet, and that
		// would stop them from joining.
		if (!player.isAddedToLevel()) {
			return source.hasPermission(level);
		}
		return PermissionAPI.getPermission(player, node);
	}
}
