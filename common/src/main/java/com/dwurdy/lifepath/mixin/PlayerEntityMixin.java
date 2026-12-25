package com.dwurdy.lifepath.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.dwurdy.lifepath.ability.AbilityEngine;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.skill.SkillGates;
import com.dwurdy.lifepath.species.DietService;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * M5-4 diet backstop: wraps the {@code HungerManager.eat} call inside
 * {@link Player#eat}. The D5 hard-block at the use-start gates
 * ({@code ItemMixin}/{@code ItemUtilsMixin}) keeps denied food from being
 * consumed at all; this wrap remains for direct {@code Player.eat} calls
 * that bypass item use — a denied food still completes the eat but
 * contributes zero hunger/saturation. Client passes through unchanged.
 */
@Mixin(Player.class)
public abstract class PlayerEntityMixin {

	/**
	 * M-3 (morph) lethal-damage seam: {@code Player.actuallyHurt} overrides
	 * {@code LivingEntity}'s, so the interception must live on THIS override —
	 * the {@code setHealth} write it makes is post-armor/post-absorption, i.e.
	 * the true lethal quantity. A write that would kill a morphed player is
	 * rewritten to the carried remainder after force-demorph.
	 */
	@WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
	private void lifepath$morphLethalWrite(Player self, float health,
			Operation<Void> original) {
		original.call(self, com.dwurdy.lifepath.morph.MorphService
				.onLethalHealthWrite(self, health));
	}

	/**
	 * M14-3 {@code damage_dealt} seam: wraps the {@code hurt} calls inside
	 * {@link Player#attack} — the main hit ({@code Entity.hurt}) and each
	 * sweep victim ({@code LivingEntity.hurt}). The hook runs only after a
	 * landed hit (hurt returned true): whiffs, invulnerable targets, and
	 * fully-negated hits proc nothing — a shield-ABSORBED hit still lands
	 * and procs. Server-side only.
	 */
	@WrapOperation(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean lifepath$damageDealtMainHit(net.minecraft.world.entity.Entity victim,
			net.minecraft.world.damagesource.DamageSource source, float amount,
			Operation<Boolean> original) {
		boolean landed = original.call(victim, source, amount);
		lifepath$procDamageDealt(victim, source, amount, landed);
		return landed;
	}

	// Two handlers: the owner param must match each call site's declared
	// owner — the main hit invokes Entity.hurt, the sweep LivingEntity.hurt —
	// so a single wrapper signature can't cover both (MixinApplyError).
	@WrapOperation(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean lifepath$damageDealtSweep(net.minecraft.world.entity.LivingEntity victim,
			net.minecraft.world.damagesource.DamageSource source, float amount,
			Operation<Boolean> original) {
		boolean landed = original.call(victim, source, amount);
		lifepath$procDamageDealt(victim, source, amount, landed);
		return landed;
	}

	private void lifepath$procDamageDealt(net.minecraft.world.entity.Entity victim,
			net.minecraft.world.damagesource.DamageSource source, float amount,
			boolean landed) {
		if (landed && (Object) this instanceof ServerPlayer player) {
			AbilityEngine.onDamageDealt(player, victim, source, amount);
		}
	}

	/**
	 * M29 feeble-weapon gate: wraps the {@code ATTACK_DAMAGE} read inside
	 * {@link Player#attack}: a skill-denied held
	 * weapon collapses base damage to {@link SkillGates#FEEBLE_DAMAGE_CAP}
	 * (sweep scales off it naturally). Server-side only.
	 */
	@WrapOperation(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/world/entity/ai/attributes/Attribute;)D"))
	private double lifepath$feebleWeapon(Player self,
			Attribute attribute, Operation<Double> original) {
		double damage = original.call(self, attribute);
		if (attribute == Attributes.ATTACK_DAMAGE
				&& (Object) this instanceof ServerPlayer player) {
			SkillGates.Denial denial = SkillGates.denialForAttack(player,
					player.getMainHandItem());
			if (denial != null) {
				SkillGates.notifyDenied(player, denial);
				return Math.min(damage, SkillGates.FEEBLE_DAMAGE_CAP);
			}
		}
		return damage;
	}

	/**
	 * M29 feeble-weapon gate, enchant half: the clamp above only caps the
	 * {@code ATTACK_DAMAGE} attribute. Sharpness and Smite are added on top,
	 * so a denied weapon gets no enchantment bonus at all.
	 */
	@WrapOperation(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDamageBonus(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/MobType;)F"))
	private float lifepath$feebleEnchants(net.minecraft.world.item.ItemStack weapon,
			net.minecraft.world.entity.MobType victim, Operation<Float> original) {
		if ((Object) this instanceof ServerPlayer player
				&& SkillGates.denialForAttack(player, weapon) != null) {
			return 0.0f;
		}
		return original.call(weapon, victim);
	}
}
