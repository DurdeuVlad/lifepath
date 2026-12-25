package com.dwurdy.lifepath.forge;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies a mixin of {@code lifepath.compat.mixins.json} only when the mod it
 * is for is installed. Forge 1.20.1 has no {@code requiredMods} for mixin
 * configs. The mod follows from the mixin's name: the longest matching prefix
 * below decides, and a name without one never applies.
 */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
	private static final Map<String, String> MOD_BY_PREFIX = Map.ofEntries(
			Map.entry("BetterHorses", "icys_better_horses"),
			Map.entry("Bloodwine", "kaleidoscope_bloodwine"),
			Map.entry("BrewinChewin", "brewinandchewin"),
			Map.entry("Butchery", "butchery"),
			Map.entry("Chipped", "chipped"),
			Map.entry("CooksCollection", "cookscollection"),
			Map.entry("Create", "create"),
			Map.entry("CreateHorsepower", "createhorsepower"),
			Map.entry("Esquisse", "esquissemod"),
			Map.entry("FarmersDelight", "farmersdelight"),
			Map.entry("FarmersRespite", "farmersrespite"),
			Map.entry("FirstAid", "firstaid"),
			Map.entry("HearthHarvest", "hearthandharvest"),
			Map.entry("Hexalia", "hexalia"),
			Map.entry("ImmersiveMelodies", "immersive_melodies"),
			Map.entry("Kaleidoscope", "kaleidoscope_cookery"),
			Map.entry("KaleidoscopeTavern", "kaleidoscope_tavern"),
			Map.entry("MapAtlases", "map_atlases"),
			Map.entry("Naturalist", "naturalist"),
			Map.entry("Overgeared", "overgeared"),
			Map.entry("PotionBundles", "potionbundles"),
			Map.entry("Railways", "railways"),
			Map.entry("RiverFishing", "riverfishing"),
			Map.entry("Scholar", "scholar"),
			Map.entry("Tobacconist", "tobacconistmod"),
			Map.entry("TrottingWagons", "trotting_wagons"),
			Map.entry("Vinery", "vinery"),
			Map.entry("Woodworks", "woodworks"),
			Map.entry("Zetter", "zetter"));

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		String mixin = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
		String longest = "";
		for (String prefix : MOD_BY_PREFIX.keySet()) {
			if (mixin.startsWith(prefix) && prefix.length() > longest.length()) {
				longest = prefix;
			}
		}
		String mod = MOD_BY_PREFIX.get(longest);
		return mod != null && LoadingModList.get().getModFileById(mod) != null;
	}

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass,
			String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass,
			String mixinClassName, IMixinInfo mixinInfo) {
	}
}
