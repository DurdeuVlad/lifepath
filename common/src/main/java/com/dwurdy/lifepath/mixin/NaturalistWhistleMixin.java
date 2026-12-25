package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.compat.Srg;
import com.dwurdy.lifepath.producer.HusbandryProducers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Naturalist whistle-command seam (LP-INT-2), applied only with Naturalist
 * installed.
 *
 * <p>{@code FollowingPet.tryWhistle} is what every Naturalist pet's
 * {@code mobInteract} calls first: with the whistle in hand it toggles
 * follow/stay and returns a consumed result <em>before</em> the entity
 * delegates to {@code Animal.mobInteract}, so the vanilla feed/care TAIL
 * never sees the act. A pet command is animal handling:
 * {@code lifepath:cared}. {@code FollowingPet} is an interface, and Mixin on
 * Forge 1.20.1 cannot inject into one, so this wraps the call in each pet.
 */
@Pseudo
@Mixin(targets = {
		"com.crispytwig.naturalist.world.entity.animal.bear.Bear",
		"com.crispytwig.naturalist.world.entity.animal.bird.Bird",
		"com.crispytwig.naturalist.world.entity.animal.capybara.Capybara",
		"com.crispytwig.naturalist.world.entity.animal.crab.Crab",
		"com.crispytwig.naturalist.world.entity.animal.duck.Duck",
		"com.crispytwig.naturalist.world.entity.animal.hedgehog.Hedgehog",
		"com.crispytwig.naturalist.world.entity.animal.hippo.Hippo",
		"com.crispytwig.naturalist.world.entity.animal.lion.Lion",
		"com.crispytwig.naturalist.world.entity.animal.lizard.Lizard",
		"com.crispytwig.naturalist.world.entity.animal.ostrich.Ostrich",
		"com.crispytwig.naturalist.world.entity.animal.rat.Rat",
		"com.crispytwig.naturalist.world.entity.animal.snake.Snake",
		"com.crispytwig.naturalist.world.entity.animal.tiger.Tiger",
		"com.crispytwig.naturalist.world.entity.animal.tortoise.Tortoise"
}, remap = false)
public abstract class NaturalistWhistleMixin {

	@WrapOperation(method = Srg.MOB_INTERACT, at = @At(value = "INVOKE",
			target = "Lcom/crispytwig/naturalist/world/entity/FollowingPet;tryWhistle(Lnet/minecraft/world/entity/TamableAnimal;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"),
			require = 0)
	private InteractionResult lifepath$natWhistled(TamableAnimal pet,
			Player player, InteractionHand hand,
			Operation<InteractionResult> original) {
		InteractionResult result = original.call(pet, player, hand);
		if (result.consumesAction()) {
			HusbandryProducers.onMobCared(player, pet);
		}
		return result;
	}
}
