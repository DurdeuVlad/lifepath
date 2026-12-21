package com.dwurdy.lifepath.neoforge;

import com.dwurdy.lifepath.morph.MorphDisguise;
import com.dwurdy.lifepath.skill.SkillGates;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Mining speed on NeoForge. NeoForge moves vanilla's calculation from
 * {@code Player.getDestroySpeed} into its own {@code getDigSpeed}, which block
 * breaking calls directly, so the mixins Fabric uses never run here. The event
 * fires at the end of {@code getDigSpeed} on both sides.
 */
final class BreakSpeedBridge {
	private BreakSpeedBridge() {
	}

	static void register() {
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerEvent.BreakSpeed.class,
				event -> {
					if (MorphDisguise.isDisguised(event.getEntity())) {
						event.setNewSpeed(0.0f);
						return;
					}
					event.setNewSpeed(event.getNewSpeed()
							* SkillGates.breakSpeedFactor(event.getEntity(), event.getState()));
				});
	}
}
