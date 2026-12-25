package com.dwurdy.lifepath.forge;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.producer.VanillaGameplayProducers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;

/**
 * RightClickHarvest compat bridge (Forge-only, mod-presence gated).
 * RCH harvests crops <em>without</em> breaking the block, so neither the
 * block-break path nor the {@code click_harvest} right-click path sees the
 * harvest — every RCH harvest was silently paying zero Farming XP.
 * RCH exposes {@code RightClickHarvestForgeEvents$AfterHarvest} carrying a
 * {@code HarvestContext(player, block)}; subscription and member access are
 * reflective so an RCH update that renames internals degrades to a debug log.
 * Maturity is guaranteed by the event contract (it only fires post-harvest).
 */
final class RightClickHarvestBridge {

	private RightClickHarvestBridge() {
	}

	@SuppressWarnings("unchecked")
	static void register() {
		try {
			Class<?> eventClass = Class.forName(
					"io.github.jamalam360.rightclickharvest.forge"
							+ ".RightClickHarvestForgeEvents$AfterHarvest");
			MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false,
					(Class<? extends Event>) eventClass,
					RightClickHarvestBridge::onAfterHarvest);
			LifepathMod.LOGGER.info("Lifepath: RightClickHarvest AfterHarvest seam wired");
		} catch (ClassNotFoundException | ClassCastException e) {
			LifepathMod.LOGGER.debug(
					"RightClickHarvest bridge degraded: {}", e.toString());
		}
	}

	private static void onAfterHarvest(Event event) {
		try {
			Object ctx = event.getClass().getMethod("getContext").invoke(event);
			Object player = ctx.getClass().getMethod("player").invoke(ctx);
			Object block = ctx.getClass().getMethod("block").invoke(ctx);
			if (player instanceof Player p && block instanceof Block b) {
				VanillaGameplayProducers.onExternalHarvest(p, b.defaultBlockState());
			}
		} catch (ReflectiveOperationException | ClassCastException e) {
			LifepathMod.LOGGER.debug(
					"RightClickHarvest AfterHarvest handler degraded: {}", e.toString());
		}
	}
}
