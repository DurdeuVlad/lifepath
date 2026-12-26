package com.dwurdy.lifepath.forge;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.attribute.ModAttributes;
import com.dwurdy.lifepath.platform.PlatformServices;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import com.dwurdy.lifepath.network.wire.StreamCodec;
import com.dwurdy.lifepath.network.wire.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Forge 1.20.1 adapter for the platform seam (M13-4). Installed by
 * {@code ForgeLifepath}'s {@code @Mod} constructor before
 * {@code LifepathMod.init()}. Every method bridges onto the Forge API, no
 * game logic lives here.
 *
 * <p>All payloads travel as one {@link Envelope} message on one channel, with
 * the payload's id in front. Forge's {@code SimpleChannel} otherwise wants a
 * numbered message per class.
 */
public final class ForgePlatform implements PlatformServices {
	private static final String PROTOCOL = "1";
	private static final String CHARACTER_DATA = LifepathMod.MOD_ID + ":character_data";

	private final SimpleChannel channel = NetworkRegistry.newSimpleChannel(
			LifepathMod.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
	private final java.util.Map<ResourceLocation, Payload<?>> payloads =
			new java.util.concurrent.ConcurrentHashMap<>();

	public ForgePlatform(IEventBus modBus) {
		var attributes = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, LifepathMod.MOD_ID);
		ModAttributes.all().forEach((path, attribute) ->
				attributes.register(path, () -> attribute));
		attributes.register(modBus);
		channel.registerMessage(0, Envelope.class, this::write, this::read, this::receive);
	}

	/** A payload type, the one direction it travels, and who receives it. */
	private static final class Payload<T extends CustomPacketPayload> {
		final StreamCodec<? super FriendlyByteBuf, T> codec;
		final boolean toServer;
		@Nullable BiConsumer<T, ServerPlayer> onServer;
		@Nullable BiConsumer<T, Minecraft> onClient;

		Payload(StreamCodec<? super FriendlyByteBuf, T> codec, boolean toServer) {
			this.codec = codec;
			this.toServer = toServer;
		}
	}

	private record Envelope(CustomPacketPayload payload) {
	}

	private <T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T> id,
			StreamCodec<? super FriendlyByteBuf, T> codec, boolean toServer) {
		if (payloads.putIfAbsent(id.id(), new Payload<>(codec, toServer)) != null) {
			throw new IllegalStateException("duplicate payload " + id.id());
		}
	}

	@SuppressWarnings("unchecked")
	private <T extends CustomPacketPayload> Payload<T> payload(ResourceLocation id) {
		Payload<?> found = payloads.get(id);
		if (found == null) {
			throw new io.netty.handler.codec.DecoderException("unknown Lifepath payload " + id);
		}
		return (Payload<T>) found;
	}

	private void write(Envelope message, FriendlyByteBuf buf) {
		ResourceLocation id = message.payload().type().id();
		buf.writeResourceLocation(id);
		payload(id).codec.encode(buf, message.payload());
	}

	private Envelope read(FriendlyByteBuf buf) {
		return new Envelope(payload(buf.readResourceLocation()).codec.decode(buf));
	}

	private void receive(Envelope message, java.util.function.Supplier<NetworkEvent.Context> source) {
		NetworkEvent.Context context = source.get();
		context.setPacketHandled(true);
		CustomPacketPayload content = message.payload();
		Payload<CustomPacketPayload> payload = payload(content.type().id());
		boolean onServer = context.getDirection().getReceptionSide().isServer();
		if (payload.toServer != onServer) {
			return;
		}
		if (onServer) {
			ServerPlayer sender = context.getSender();
			if (sender != null && payload.onServer != null) {
				context.enqueueWork(() -> payload.onServer.accept(content, sender));
			}
		} else if (payload.onClient != null) {
			context.enqueueWork(() -> payload.onClient.accept(content, Minecraft.getInstance()));
		}
	}

	/** Called by {@code ForgeClientPlatform.onS2C}. */
	<T extends CustomPacketPayload> void setClientHandler(
			CustomPacketPayload.Type<T> id, BiConsumer<T, Minecraft> handler) {
		this.<T>payload(id.id()).onClient = handler;
	}

	/** Called by {@code ForgeClientPlatform.sendToServer}. */
	void sendToServer(CustomPacketPayload payload) {
		channel.sendToServer(new Envelope(payload));
	}

	private static <E extends Event> void on(Class<E> type, Consumer<E> listener) {
		on(EventPriority.NORMAL, type, listener);
	}

	private static <E extends Event> void on(EventPriority priority, Class<E> type,
			Consumer<E> listener) {
		MinecraftForge.EVENT_BUS.addListener(priority, false, type, listener);
	}

	// ---- introspection -------------------------------------------------

	@Override
	public boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}

	@Override
	public boolean isAutomation(Player player) {
		return player instanceof FakePlayer;
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public Optional<String> modVersion(String modId) {
		return ModList.get().getModContainerById(modId)
				.map(c -> c.getModInfo().getVersion().toString());
	}

	/**
	 * Forge has no entrypoint mechanism — {@code lifepath:adapter}
	 * adapters are discovered through plain {@link ServiceLoader} instead:
	 * integration mods ship
	 * {@code META-INF/services/com.dwurdy.lifepath.compat.ExternalActivityAdapter}.
	 * The {@code key} parameter is documented on the port; Forge ignores
	 * it (the service type is the contract).
	 */
	@Override
	public <T> List<T> entrypoints(String key, Class<T> type) {
		List<T> found = new ArrayList<>();
		ServiceLoader.load(type, getClass().getClassLoader())
				.forEach(found::add);
		return found;
	}

	/** Forge 1.20.1 already has three of the 1.21 attributes players need. */
	@Override
	@Nullable
	public Attribute loaderAttribute(ResourceLocation id) {
		return switch (id.toString()) {
			case "minecraft:generic.gravity" -> ForgeMod.ENTITY_GRAVITY.get();
			case "minecraft:player.block_interaction_range" -> ForgeMod.BLOCK_REACH.get();
			case "minecraft:player.entity_interaction_range" -> ForgeMod.ENTITY_REACH.get();
			default -> null;
		};
	}

	// ---- persistence ---------------------------------------------------

	/**
	 * Nothing to register: the character lives in the part of the player's
	 * persistent NBT that Forge itself carries over death and respawn.
	 */
	@Override
	public void registerCharacterAttachment() {
	}

	@Override
	@Nullable
	public CompoundTag getCharacterData(ServerPlayer player) {
		return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
				.getCompound(CHARACTER_DATA);
	}

	@Override
	public void setCharacterData(ServerPlayer player, CompoundTag data) {
		CompoundTag root = player.getPersistentData();
		CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
		kept.put(CHARACTER_DATA, data);
		root.put(Player.PERSISTED_NBT_TAG, kept);
	}

	// ---- networking ----------------------------------------------------

	@Override
	public <T extends CustomPacketPayload> void registerS2C(
			CustomPacketPayload.Type<T> id,
			StreamCodec<? super FriendlyByteBuf, T> codec) {
		register(id, codec, false);
	}

	@Override
	public <T extends CustomPacketPayload> void registerC2S(
			CustomPacketPayload.Type<T> id,
			StreamCodec<? super FriendlyByteBuf, T> codec) {
		register(id, codec, true);
	}

	@Override
	public <T extends CustomPacketPayload> void onC2S(
			CustomPacketPayload.Type<T> id, BiConsumer<T, ServerPlayer> handler) {
		Payload<T> payload = payload(id.id());
		if (payload.onServer != null) {
			throw new IllegalStateException("duplicate C2S receiver for payload " + id.id());
		}
		payload.onServer = handler;
	}

	@Override
	public void sendTo(ServerPlayer player, CustomPacketPayload payload) {
		channel.send(PacketDistributor.PLAYER.with(() -> player), new Envelope(payload));
	}

	// ---- server lifecycle ----------------------------------------------

	@Override
	public void onEndServerTick(Consumer<MinecraftServer> listener) {
		on(TickEvent.ServerTickEvent.class, event -> {
			if (event.phase == TickEvent.Phase.END) {
				listener.accept(event.getServer());
			}
		});
	}

	@Override
	public void onServerStopping(Consumer<MinecraftServer> listener) {
		on(ServerStoppingEvent.class,
				event -> listener.accept(event.getServer()));
	}

	@Override
	public void onServerStopped(Consumer<MinecraftServer> listener) {
		on(ServerStoppedEvent.class,
				event -> listener.accept(event.getServer()));
	}

	// ---- player lifecycle ----------------------------------------------

	@Override
	public void onPlayerJoin(Consumer<ServerPlayer> listener) {
		on(PlayerEvent.PlayerLoggedInEvent.class,
				event -> listener.accept((ServerPlayer) event.getEntity()));
	}

	@Override
	public void onPlayerDisconnect(Consumer<ServerPlayer> listener) {
		on(PlayerEvent.PlayerLoggedOutEvent.class,
				event -> listener.accept((ServerPlayer) event.getEntity()));
	}

	/**
	 * Forge's {@code PlayerRespawnEvent} exposes only the new player;
	 * both listener arguments carry it, its data already copied.
	 */
	@Override
	public void onPlayerRespawn(PlayerRespawnListener listener) {
		on(PlayerEvent.PlayerRespawnEvent.class,
				event -> {
					ServerPlayer player = (ServerPlayer) event.getEntity();
					listener.onRespawn(player, player, event.isEndConquered());
				});
	}

	@Override
	public void onPlayerChangeWorld(PlayerChangeWorldListener listener) {
		on(PlayerEvent.PlayerChangedDimensionEvent.class,
				event -> {
					ServerPlayer player = (ServerPlayer) event.getEntity();
					var server = player.getServer();
					if (server == null) {
						return;
					}
					listener.onChangeWorld(player,
							server.getLevel(event.getFrom()),
							server.getLevel(event.getTo()));
				});
	}

	// ---- gameplay events -----------------------------------------------

	/**
	 * Forge's {@code BlockEvent.BreakEvent} fires pre-break (cancelable)
	 * where Fabric's {@code PlayerBlockBreakEvents.AFTER} is post-break.
	 * Recorded parity gap for #136 — listeners must not mutate block state.
	 * LOWEST so land-claim mods cancel first: a refused break pays no XP and
	 * starts no vein.
	 */
	@Override
	public void onBlockBreak(BlockBreakListener listener) {
		on(EventPriority.LOWEST, BlockEvent.BreakEvent.class,
				event -> listener.onBlockBreak(event.getPlayer().level(),
						event.getPlayer(), event.getPos(), event.getState(),
						event.getLevel().getBlockEntity(event.getPos())));
	}

	@Override
	public boolean mayBreakBlock(ServerPlayer player, ServerLevel level, BlockPos pos,
			BlockState state) {
		return ForgeHooks.onBlockBreakEvent(level,
				player.gameMode.getGameModeForPlayer(), player, pos) != -1;
	}

	@Override
	public void onUseBlock(UseBlockListener listener) {
		on(PlayerInteractEvent.RightClickBlock.class,
				event -> {
					InteractionResult result = listener.onUseBlock(event.getEntity(),
							event.getLevel(), event.getHand(), event.getHitVec());
					if (result != InteractionResult.PASS) {
						event.setCancellationResult(result);
						event.setCanceled(true);
					}
				});
	}

	/**
	 * {@code RightClickItem}'s cancellation result is an
	 * {@link InteractionResult} — the stack inside our
	 * {@code InteractionResultHolder} cannot be substituted, recorded on #136.
	 */
	@Override
	public void onUseItem(UseItemListener listener) {
		on(PlayerInteractEvent.RightClickItem.class,
				event -> {
					var result = listener.onUseItem(event.getEntity(),
							event.getLevel(), event.getHand());
					if (result.getResult() != InteractionResult.PASS) {
						event.setCancellationResult(result.getResult());
						event.setCanceled(true);
					}
				});
	}

	@Override
	public void onEntityKilledOther(EntityKillListener listener) {
		on(EventPriority.LOWEST, LivingDeathEvent.class, event -> {
			var killer = event.getSource() == null ? null : event.getSource().getEntity();
			if (killer == null || !(event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel level)) {
				return;
			}
			listener.onKilledOther(level, killer, event.getEntity());
		});
	}

	/**
	 * {@code LivingDamageEvent} fires after armour and just before the health
	 * drops, and not at all for a hit a shield stopped. LOWEST, so another
	 * mod can cancel it first.
	 */
	@Override
	public void onLivingDamage(LivingDamageListener listener) {
		on(EventPriority.LOWEST, LivingDamageEvent.class,
				event -> listener.afterDamage(event.getEntity(), event.getSource(),
						event.getAmount(), event.getAmount(), false));
	}

	@Override
	public boolean hasPermission(CommandSourceStack source, String node, int level) {
		return ForgePermissions.check(source, node, level);
	}

	@Override
	public void onCommandRegistration(CommandRegistrationListener listener) {
		on(RegisterCommandsEvent.class,
				event -> listener.register(event.getDispatcher(),
						event.getBuildContext(), event.getCommandSelection()));
	}

	// ---- datapack reload -----------------------------------------------

	@Override
	public void registerReloadListener(ResourceLocation id, Consumer<ResourceManager> apply) {
		on(AddReloadListenerEvent.class,
				event -> event.addListener(new SimplePreparableReloadListener<Void>() {
					@Override
					protected Void prepare(ResourceManager manager, ProfilerFiller profiler) {
						return null;
					}

					@Override
					protected void apply(Void prepared, ResourceManager manager,
							ProfilerFiller profiler) {
						apply.accept(manager);
					}
				}));
	}
}
