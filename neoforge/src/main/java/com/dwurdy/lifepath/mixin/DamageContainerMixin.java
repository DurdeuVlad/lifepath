package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.platform.IncomingDamage;
import java.util.Stack;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** NeoForge reads this hit again inside Player.actuallyHurt before applying armor. */
@Mixin(LivingEntity.class)
public abstract class DamageContainerMixin implements IncomingDamage {
	@Shadow(remap = false)
	protected Stack<DamageContainer> damageContainers;

	@Override
	public float lifepath$getIncomingDamage() {
		return damageContainers.peek().getNewDamage();
	}

	@Override
	public void lifepath$setIncomingDamage(float amount) {
		damageContainers.peek().setNewDamage(amount);
	}
}
