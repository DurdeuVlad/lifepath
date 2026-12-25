package com.dwurdy.lifepath.forge;

import com.dwurdy.lifepath.attribute.ModAttributes;
import com.dwurdy.lifepath.morph.MorphDisguise;
import com.dwurdy.lifepath.skill.SkillGates;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Mining speed on Forge. Forge moves vanilla's calculation from
 * {@code Player.getDestroySpeed} into its own {@code getDigSpeed}, which block
 * breaking calls directly, so the mixins Fabric uses would miss other mods' changes. The event
 * fires at the end of {@code getDigSpeed} on both sides.
 */
final class BreakSpeedBridge {
	private BreakSpeedBridge() {
	}

	static void register() {
		MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerEvent.BreakSpeed.class,
				event -> {
					if (MorphDisguise.isDisguised(event.getEntity())) {
						event.setNewSpeed(0.0f);
						return;
					}
					event.setNewSpeed(event.getNewSpeed()
							* SkillGates.breakSpeedFactor(event.getEntity(), event.getState())
							* ModAttributes.miningFactor(event.getEntity(), event.getState()));
				});
	}
}
