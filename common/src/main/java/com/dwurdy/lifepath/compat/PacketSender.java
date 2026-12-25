package com.dwurdy.lifepath.compat;

import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The player behind another mod's network packet. On Forge 1.20.1 packet
 * handlers receive a {@code Supplier<NetworkEvent.Context>}; the context's
 * {@code getSender()} is null on the client. Read by reflection because the
 * shared code compiles without Forge.
 */
public final class PacketSender {
	private PacketSender() {
	}

	@Nullable
	public static Player of(@Nullable Object contextSupplier) {
		if (!(contextSupplier instanceof Supplier<?> supplier)) {
			return null;
		}
		try {
			Object context = supplier.get();
			Object sender = context.getClass().getMethod("getSender").invoke(context);
			return sender instanceof Player player ? player : null;
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}
}
