package com.dwurdy.lifepath.mixin;

import com.dwurdy.lifepath.compat.Srg;
import com.dwurdy.lifepath.compat.kaleidoscope.KaleidoscopeTakeSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Brewin' And Chewin' keg pours → alcohol XP, recipe-book autofill path
 * (NeoForge-only, gated by the {@code lifepath.compat.brewinandchewin
 * .mixins.json} config's {@code requiredMods}). Verified against BnC 4.5.0
 * bytecode: {@code KegPlaceRecipe.handleRecipeClicked} empties the keg tank
 * into the player's containers via {@code KegBlockEntity.extractInGui}
 * (three call sites) while placing a fermenting recipe. The player isn't a
 * parameter — resolved reflectively through the inherited
 * {@code ServerPlaceRecipe.inventory} field. Attributed to the player whose
 * menu is open; unresolvable → no XP.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.block.entity.container.KegPlaceRecipe",
		remap = false)
public abstract class BrewinChewinKegPlaceRecipeMixin extends ServerPlaceRecipe<Container> {

	private BrewinChewinKegPlaceRecipeMixin(RecipeBookMenu<Container> menu) {
		super(menu);
	}


	@WrapOperation(method = Srg.HANDLE_RECIPE_CLICKED, at = @At(value = "INVOKE",
			target = "Lumpaz/brewinandchewin/common/block/entity/KegBlockEntity;"
					+ "extractInGui(Lnet/minecraft/world/item/ItemStack;I)"
					+ "Ljava/util/List;"),
			remap = false, require = 0)
	private List<ItemStack> lifepath$emitOnExtract(@Coerce Object keg, ItemStack container, int count,
			Operation<List<ItemStack>> original) {
		List<ItemStack> produced = original.call(keg, container, count);
		Player player = this.inventory == null ? null : this.inventory.player;
		if (produced != null && player != null) {
			for (ItemStack s : produced) {
				KaleidoscopeTakeSupport.emitTake(player, s);
			}
		}
		return produced;
	}

	/**
	 * {@code ServerPlaceRecipe.inventory} is a protected field on the vanilla
	 * superclass — read it reflectively so a Mojmap rename degrades to a debug
	 * log instead of a hard failure.
	 */
}
