package com.dwurdy.lifepath.fabric;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.attribute.ModAttributes;
import com.dwurdy.lifepath.platform.Platform;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Fabric entrypoint (M13-3): installs the platform adapter, registers the
 * attributes, then delegates to the loader-agnostic {@link LifepathMod#init()}.
 * All gameplay wiring lives in common.
 */
public class FabricLifepath implements ModInitializer {
	@Override
	public void onInitialize() {
		Platform.init(new FabricPlatform());
		ModAttributes.all().forEach((path, attribute) ->
				Registry.register(BuiltInRegistries.ATTRIBUTE, LifepathMod.id(path), attribute));
		LifepathMod.init();
	}
}
