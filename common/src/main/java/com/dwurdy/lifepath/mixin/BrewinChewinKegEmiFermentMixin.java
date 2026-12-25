package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.compat.PacketSender;
import com.dwurdy.lifepath.compat.kaleidoscope.KaleidoscopeTakeSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Brewin' And Chewin' keg pours → alcohol XP, EMI fermenting-recipe path
 * (NeoForge-only, gated by the {@code lifepath.compat.brewinandchewin
 * .mixins.json} config's {@code requiredMods}). Verified against BnC 4.5.0
 * bytecode: {@code EMIFillFermentingRecipeServerboundPacket.handle(
 * ServerPlayer)} defers to a {@code lambda$handle$0} that empties the keg
 * tank into the player's containers via
 * {@code KegBlockEntity.extractInGui} (two call sites) and returns the
 * filled items to the player's inventory. Wrapped at the call sites where
 * the {@link ServerPlayer} is in scope; if a BnC update renames the lambda
 * this hook silently skips rather than failing. Attributed to the player.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.network.serverbound.EMIFillFermentingRecipeServerboundPacket$Handler",
		remap = false)
public abstract class BrewinChewinKegEmiFermentMixin {

	@WrapOperation(method = "lambda$handle$0", at = @At(value = "INVOKE",
			target = "Lumpaz/brewinandchewin/common/block/entity/KegBlockEntity;"
					+ "extractInGui(Lnet/minecraft/world/item/ItemStack;I)"
					+ "Ljava/util/List;"),
			remap = false, require = 0)
	private static List<ItemStack> lifepath$emitOnExtract(@Coerce Object keg, ItemStack container, int count,
			Operation<List<ItemStack>> original, Supplier<?> context) {
		List<ItemStack> produced = original.call(keg, container, count);
		Player player = PacketSender.of(context);
		if (produced != null && player != null) {
			for (ItemStack s : produced) {
				KaleidoscopeTakeSupport.emitTake(player, s);
			}
		}
		return produced;
	}
}
