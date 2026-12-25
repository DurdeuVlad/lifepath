package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.compat.Srg;
import com.dwurdy.lifepath.producer.HusbandryProducers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Naturalist hand-catch seam (LP-INT-2), applied only with Naturalist
 * installed.
 *
 * <p>{@code Catchable.catchAnimal} is what Naturalist critters (snail, crab,
 * ant, scorpion, caterpillar and others) run when a player picks them up into
 * a held item. It resolves inside the entity's own {@code mobInteract}
 * without delegating to {@code Animal.mobInteract}, so the base seams never
 * see the consumed result. Catching a critter is animal handling:
 * {@code lifepath:cared}, emitted only when the returned {@code Optional}
 * holds a consumed result. {@code Catchable} is an interface, and Mixin on
 * Forge 1.20.1 cannot inject into one, so this wraps the call in each critter.
 */
@Pseudo
@Mixin(targets = {
		"com.crispytwig.naturalist.world.entity.animal.ant.Ant",
		"com.crispytwig.naturalist.world.entity.animal.butterfly.Butterfly",
		"com.crispytwig.naturalist.world.entity.animal.butterfly.Caterpillar",
		"com.crispytwig.naturalist.world.entity.animal.crab.Crab",
		"com.crispytwig.naturalist.world.entity.animal.hedgehog.Hedgehog",
		"com.crispytwig.naturalist.world.entity.animal.rat.Rat",
		"com.crispytwig.naturalist.world.entity.animal.scorpion.DesertScorpion",
		"com.crispytwig.naturalist.world.entity.animal.snail.Snail"
}, remap = false)
public abstract class NaturalistCatchableMixin {

	@WrapOperation(method = Srg.MOB_INTERACT, at = @At(value = "INVOKE",
			target = "Lcom/crispytwig/naturalist/world/entity/Catchable;catchAnimal(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/entity/LivingEntity;Z)Ljava/util/Optional;"),
			require = 0)
	private Optional<InteractionResult> lifepath$natCaught(Player player,
			InteractionHand hand, LivingEntity mob, boolean swap,
			Operation<Optional<InteractionResult>> original) {
		Optional<InteractionResult> result =
				original.call(player, hand, mob, swap);
		if (result.isPresent() && result.get().consumesAction()) {
			HusbandryProducers.onMobCared(player, mob);
		}
		return result;
	}
}
