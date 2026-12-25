package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.compat.Srg;
import com.dwurdy.lifepath.compat.kaleidoscope.KaleidoscopeTakeSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Hexalia mortar take-out as a craft-output activity, credited to the player
 * who takes the item. Checked against Hexalia 1.3.9 for 1.20.1:
 * {@code MortarAndPestleBlock.use} calls {@code takeOutputOne()} on the server
 * only, and only when ground output is waiting. Taking an ingredient back uses
 * {@code extractOneInput()} and pays nothing.
 */
@Pseudo
@Mixin(targets = "net.astralya.hexalia.block.custom.MortarAndPestleBlock", remap = false)
public abstract class HexaliaMortarMixin {

	@WrapOperation(method = Srg.USE,
			at = @At(value = "INVOKE",
					target = "Lnet/astralya/hexalia/block/entity/custom/MortarAndPestleBlockEntity;"
							+ "takeOutputOne()Lnet/minecraft/world/item/ItemStack;"),
			remap = false, require = 0)
	private ItemStack lifepath$emitGround(@Coerce Object mortar,
			Operation<ItemStack> original, BlockState state, Level level,
			BlockPos pos, Player player) {
		ItemStack taken = original.call(mortar);
		KaleidoscopeTakeSupport.emitTake(player, taken);
		return taken;
	}
}
