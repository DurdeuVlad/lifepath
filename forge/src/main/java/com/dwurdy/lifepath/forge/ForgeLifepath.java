package com.dwurdy.lifepath.forge;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.client.platform.ClientPlatform;
import com.dwurdy.lifepath.platform.Platform;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Forge entrypoint (M13-4): installs the platform adapters, then delegates
 * to the loader-agnostic {@link LifepathMod#init()} (and
 * {@code LifepathClient.init()} on the client dist). The client platform's
 * mod-bus listeners are registered inside the dist check so a dedicated
 * server never class-loads them.
 */
@Mod(LifepathMod.MOD_ID)
public final class ForgeLifepath {

	public ForgeLifepath() {
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		var platform = new ForgePlatform(modBus);
		Platform.init(platform);
		LifepathMod.init();
		ForgePermissions.register();
		BreakSpeedBridge.register();
		if (ModList.get().isLoaded("rightclickharvest")) {
			RightClickHarvestBridge.register();
		}
		if (FMLEnvironment.dist == Dist.CLIENT) {
			ClientPlatform.init(new ForgeClientPlatform(modBus, platform));
			com.dwurdy.lifepath.client.LifepathClient.init();
			ForgeClientPlatform.registerOptionsScreen();
		}
	}
}
