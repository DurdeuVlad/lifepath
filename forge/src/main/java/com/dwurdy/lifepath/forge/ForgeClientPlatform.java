package com.dwurdy.lifepath.forge;

import com.dwurdy.lifepath.client.platform.ClientPlatformServices;
import com.dwurdy.lifepath.client.screen.HudOptionsScreen;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.dwurdy.lifepath.network.wire.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;

/**
 * Forge adapter for the client platform seam (M13-4). Only constructed
 * when {@code FMLEnvironment.dist == Dist.CLIENT} — never class-loads on a
 * dedicated server.
 */
public final class ForgeClientPlatform implements ClientPlatformServices {

	private final ForgePlatform platform;

	public ForgeClientPlatform(IEventBus modBus, ForgePlatform platform) {
		this.platform = platform;
		modBus.addListener(EventPriority.NORMAL, false, RegisterKeyMappingsEvent.class,
				event -> pendingKeyMappings.forEach(event::register));
		modBus.addListener(EventPriority.NORMAL, false, RegisterGuiOverlaysEvent.class,
				event -> event.registerAboveAll("hud",
						(gui, graphics, partialTick, width, height) ->
								pendingHud.forEach(hud -> hud.render(graphics, partialTick))));
		modBus.addListener(EventPriority.NORMAL, false, RegisterClientReloadListenersEvent.class,
				event -> pendingClientReload.forEach((id, apply) ->
						event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
							@Override
							protected Void prepare(ResourceManager manager, ProfilerFiller profiler) {
								return null;
							}

							@Override
							protected void apply(Void prepared, ResourceManager manager,
									ProfilerFiller profiler) {
								apply.accept(manager);
							}
						})));
	}

	/** The Config button in the mod list opens the player's own settings. */
	static void registerOptionsScreen() {
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory(
						(minecraft, parent) -> new HudOptionsScreen(parent)));
	}

	private final java.util.List<KeyMapping> pendingKeyMappings = new java.util.ArrayList<>();
	private final java.util.List<HudRenderListener> pendingHud = new java.util.ArrayList<>();
	private final java.util.Map<ResourceLocation, Consumer<ResourceManager>> pendingClientReload =
			new java.util.LinkedHashMap<>();

	@Override
	public KeyMapping registerKeyMapping(KeyMapping mapping) {
		// Queued — Forge registers key mappings during
		// RegisterKeyMappingsEvent, fired after mod construction.
		pendingKeyMappings.add(mapping);
		return mapping;
	}

	@Override
	public void onEndClientTick(Consumer<Minecraft> listener) {
		on(TickEvent.ClientTickEvent.class, event -> {
			if (event.phase == TickEvent.Phase.END) {
				listener.accept(Minecraft.getInstance());
			}
		});
	}

	@Override
	public void onClientJoin(Runnable listener) {
		on(ClientPlayerNetworkEvent.LoggingIn.class,
				event -> listener.run());
	}

	@Override
	public void onClientDisconnect(Runnable listener) {
		on(ClientPlayerNetworkEvent.LoggingOut.class,
				event -> listener.run());
	}

	@Override
	public void onHudRender(HudRenderListener listener) {
		pendingHud.add(listener);
	}

	@Override
	public <T extends CustomPacketPayload> void onS2C(
			CustomPacketPayload.Type<T> id, BiConsumer<T, Minecraft> handler) {
		platform.setClientHandler(id, handler);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		platform.sendToServer(payload);
	}

	@Override
	public void registerClientReloadListener(ResourceLocation id,
			Consumer<ResourceManager> apply) {
		pendingClientReload.put(id, apply);
	}

	private static <E extends Event> void on(Class<E> type, Consumer<E> listener) {
		MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, listener);
	}
}
