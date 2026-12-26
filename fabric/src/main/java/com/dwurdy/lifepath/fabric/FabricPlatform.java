package com.dwurdy.lifepath.fabric;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.platform.PlatformServices;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * Fabric adapter for the platform seam (M13-3). Installed by
 * {@code FabricLifepath#onInitialize} before {@code LifepathMod.init()}.
 * The methods bridge onto the Fabric API and hold no game logic.
 */
public final class FabricPlatform implements PlatformServices {

	// ---- introspection -------------------------------------------------

	@Override
	public boolean isModLoaded(String modId) {
		return FabricLoader.getInstance().isModLoaded(modId);
	}

	@Override
	public boolean isAutomation(Player player) {
		return player instanceof net.fabricmc.fabric.api.entity.FakePlayer;
	}

	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public Optional<String> modVersion(String modId) {
		return FabricLoader.getInstance().getModContainer(modId)
				.map(c -> c.getMetadata().getVersion().getFriendlyString());
	}

	@Override
	public <T> List<T> entrypoints(String key, Class<T> type) {
		return FabricLoader.getInstance().getEntrypoints(key, type);
	}

	/** Fabric 1.20.1 has none of these attributes; Lifepath registers its own. */
	@Override
	@Nullable
	public Attribute loaderAttribute(ResourceLocation id) {
		return null;
	}

	// ---- persistence ---------------------------------------------------

	private AttachmentType<CompoundTag> characterData;

	@Override
	public void registerCharacterAttachment() {
		if (characterData != null) {
			return;
		}
		characterData = AttachmentRegistry.<CompoundTag>builder()
				.persistent(CompoundTag.CODEC)
				.copyOnDeath()
				.initializer(CompoundTag::new)
				.buildAndRegister(LifepathMod.id("character_data"));
	}

	@Override
	@Nullable
	public CompoundTag getCharacterData(ServerPlayer player) {
		return player.getAttached(characterData);
	}

	@Override
	public void setCharacterData(ServerPlayer player, CompoundTag data) {
		player.setAttached(characterData, data);
	}

	// ---- networking ----------------------------------------------------

	/** Payload id to its codec, both directions. */
	private static final Map<ResourceLocation, StreamCodec<FriendlyByteBuf, CustomPacketPayload>>
			CODECS = new HashMap<>();

	@Override
	public <T extends CustomPacketPayload> void registerS2C(
			CustomPacketPayload.Type<T> id,
			StreamCodec<? super FriendlyByteBuf, T> codec) {
		registerCodec(id, codec);
	}

	@Override
	public <T extends CustomPacketPayload> void registerC2S(
			CustomPacketPayload.Type<T> id,
			StreamCodec<? super FriendlyByteBuf, T> codec) {
		registerCodec(id, codec);
	}

	@SuppressWarnings("unchecked")
	private static <T extends CustomPacketPayload> void registerCodec(
			CustomPacketPayload.Type<T> id, StreamCodec<? super FriendlyByteBuf, T> codec) {
		if (CODECS.putIfAbsent(id.id(),
				(StreamCodec<FriendlyByteBuf, CustomPacketPayload>) (StreamCodec<?, ?>) codec) != null) {
			throw new IllegalStateException("duplicate payload " + id.id());
		}
	}

	/** Reads a payload; on the network thread, before the buffer is released. */
	@SuppressWarnings("unchecked")
	public static <T extends CustomPacketPayload> T read(CustomPacketPayload.Type<T> id,
			FriendlyByteBuf buf) {
		return (T) codec(id.id()).decode(buf);
	}

	public static FriendlyByteBuf write(CustomPacketPayload payload) {
		FriendlyByteBuf buf = PacketByteBufs.create();
		codec(payload.type().id()).encode(buf, payload);
		return buf;
	}

	private static StreamCodec<FriendlyByteBuf, CustomPacketPayload> codec(ResourceLocation id) {
		var codec = CODECS.get(id);
		if (codec == null) {
			throw new IllegalStateException("payload " + id + " was never registered");
		}
		return codec;
	}

	@Override
	public <T extends CustomPacketPayload> void onC2S(
			CustomPacketPayload.Type<T> id, BiConsumer<T, ServerPlayer> handler) {
		if (!ServerPlayNetworking.registerGlobalReceiver(id.id(),
				(server, player, listener, buf, sender) -> {
					T payload = read(id, buf);
					server.execute(() -> handler.accept(payload, player));
				})) {
			throw new IllegalStateException("duplicate C2S receiver for payload " + id.id());
		}
	}

	@Override
	public void sendTo(ServerPlayer player, CustomPacketPayload payload) {
		ServerPlayNetworking.send(player, payload.type().id(), write(payload));
	}

	// ---- server lifecycle ----------------------------------------------

	@Override
	public void onEndServerTick(Consumer<MinecraftServer> listener) {
		ServerTickEvents.END_SERVER_TICK.register(listener::accept);
	}

	@Override
	public void onServerStopping(Consumer<MinecraftServer> listener) {
		ServerLifecycleEvents.SERVER_STOPPING.register(listener::accept);
	}

	@Override
	public void onServerStopped(Consumer<MinecraftServer> listener) {
		ServerLifecycleEvents.SERVER_STOPPED.register(listener::accept);
	}

	// ---- player lifecycle ----------------------------------------------

	@Override
	public void onPlayerJoin(Consumer<ServerPlayer> listener) {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				listener.accept(handler.getPlayer()));
	}

	@Override
	public void onPlayerDisconnect(Consumer<ServerPlayer> listener) {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				listener.accept(handler.getPlayer()));
	}

	@Override
	public void onPlayerRespawn(PlayerRespawnListener listener) {
		ServerPlayerEvents.AFTER_RESPAWN.register(listener::onRespawn);
	}

	@Override
	public void onPlayerChangeWorld(PlayerChangeWorldListener listener) {
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(listener::onChangeWorld);
	}

	// ---- gameplay events -----------------------------------------------

	@Override
	public void onBlockBreak(BlockBreakListener listener) {
		PlayerBlockBreakEvents.AFTER.register(listener::onBlockBreak);
	}

	@Override
	public boolean mayBreakBlock(ServerPlayer player, ServerLevel level, BlockPos pos,
			BlockState state) {
		return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(
				level, player, pos, state, level.getBlockEntity(pos));
	}

	@Override
	public void onUseBlock(UseBlockListener listener) {
		UseBlockCallback.EVENT.register(listener::onUseBlock);
	}

	@Override
	public void onUseItem(UseItemListener listener) {
		UseItemCallback.EVENT.register(listener::onUseItem);
	}

	@Override
	public void onEntityKilledOther(EntityKillListener listener) {
		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register(
				(world, entity, killedEntity) ->
						listener.onKilledOther(world, entity, killedEntity));
	}

	private static final List<LivingDamageListener> DAMAGE_LISTENERS = new ArrayList<>();

	@Override
	public void onLivingDamage(LivingDamageListener listener) {
		DAMAGE_LISTENERS.add(listener);
	}

	/** Called by {@code AfterDamageMixin}, on the server and the client. */
	public static void afterDamage(LivingEntity entity, DamageSource source,
			float dealt, float taken, boolean blocked) {
		if (!entity.level().isClientSide()) {
			DAMAGE_LISTENERS.forEach(listener ->
					listener.afterDamage(entity, source, dealt, taken, blocked));
		}
	}

	@Override
	public boolean hasPermission(CommandSourceStack source, String node, int level) {
		return FabricPermissions.check(source, node, level);
	}

	@Override
	public void onCommandRegistration(CommandRegistrationListener listener) {
		CommandRegistrationCallback.EVENT.register(listener::register);
	}

	// ---- datapack reload -----------------------------------------------

	@Override
	public void registerReloadListener(ResourceLocation id, Consumer<ResourceManager> apply) {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(
				new SimpleSynchronousResourceReloadListener() {
					@Override
					public ResourceLocation getFabricId() {
						return id;
					}

					@Override
					public void onResourceManagerReload(ResourceManager manager) {
						apply.accept(manager);
					}
				});
	}
}
