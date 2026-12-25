package com.dwurdy.lifepath.client.mixin;

import com.dwurdy.lifepath.fabric.FabricReach;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Entity reach on the client. Vanilla looks for entities no farther than for
 * blocks and then drops those beyond 3 blocks, so a longer entity reach needs
 * both the longer look and the longer limit. Creative has its own 6 blocks.
 */
@Mixin(GameRenderer.class)
public abstract class ReachPickMixin {
	@Shadow
	@Final
	Minecraft minecraft;

	@ModifyExpressionValue(method = "pick(F)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;getPickRange()F"))
	private float lifepath$lookFarEnough(float blockReach) {
		return this.minecraft.gameMode.hasFarPickRange() ? blockReach
				: Math.max(blockReach, lifepath$entityReach());
	}

	/** A block beyond block reach still hides entities, but is no target. */
	@WrapOperation(method = "pick(F)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;pick(DFZ)Lnet/minecraft/world/phys/HitResult;"))
	private HitResult lifepath$blockInReach(Entity camera, double distance,
			float partialTick, boolean fluids, Operation<HitResult> original) {
		HitResult hit = original.call(camera, distance, partialTick, fluids);
		double blockReach = this.minecraft.gameMode.getPickRange();
		if (hit instanceof BlockHitResult block && hit.getType() != HitResult.Type.MISS
				&& hit.getLocation().distanceToSqr(camera.getEyePosition(partialTick))
						> blockReach * blockReach) {
			return BlockHitResult.miss(hit.getLocation(), block.getDirection(),
					block.getBlockPos());
		}
		return hit;
	}

	@ModifyExpressionValue(method = "pick(F)V",
			at = @At(value = "CONSTANT", args = "doubleValue=9.0"))
	private double lifepath$entityLimit(double vanilla) {
		float reach = lifepath$entityReach();
		return reach * reach;
	}

	private float lifepath$entityReach() {
		return this.minecraft.player == null ? 3.0f
				: 3.0f + (float) FabricReach.entityBonus(this.minecraft.player);
	}
}
