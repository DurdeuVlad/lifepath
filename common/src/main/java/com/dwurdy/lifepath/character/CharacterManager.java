package com.dwurdy.lifepath.character;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.persistence.CharacterPersistence;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.network.s2c.CharacterSyncPayload;
import com.dwurdy.lifepath.resource.ResourceService;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;




import com.dwurdy.lifepath.network.LifepathNetworking;
import com.dwurdy.lifepath.platform.Platform;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Single authoritative access point for {@link PlayerCharacterData} on the
 * server. Feature code MUST go through this service — nothing else touches
 * {@link CharacterAttachments}/{@link CharacterPersistence} for player state.
 *
 * <p><b>In-memory model:</b> each online player's data is cached by UUID and is
 * the live working copy — callers mutate the object returned by
 * {@link #getCharacter} and then call {@link #markDirty} (and
 * {@link #syncCharacter} when synced fields changed). The cache is written
 * back to the persistent attachment lazily: on disconnect, on server stop,
 * and periodically every {@code character.flush_interval_ticks} ticks
 * (config, default 6000) — so saves are never per-tick.
 *
 * <p><b>Lifecycle:</b> join → load into cache + sync; disconnect → flush +
 * evict; respawn and dimension change → re-sync (the {@code copyOnDeath}
 * attachment travels with the entity; the cached model — including unflushed
 * mutations — survives respawn because it is keyed by UUID, not entity).
 *
 * <p><b>Sync:</b> {@link #syncCharacter} sends a bounded full snapshot of the
 * UI-needed state (expired cooldowns are pruned from the snapshot copy only).
 * There is deliberately no C2S mutation channel.
 *
 * <p><b>Threading:</b> all public methods must be called on the server main
 * thread — the same thread that fires every lifecycle hook registered here.
 * The map is concurrent only for structural safety; the model objects and
 * entity attachments it guards are NOT thread-safe.
 */
public final class CharacterManager {
	/** Default for {@code character.flush_interval_ticks}; referenced by the config spec. */
	public static final int DEFAULT_FLUSH_INTERVAL_TICKS = 6000;
	private static final int MIN_FLUSH_INTERVAL_TICKS = 200;

	private static final Map<UUID, CachedCharacter> CACHE = new ConcurrentHashMap<>();
	private static final Set<UUID> DIRTY = ConcurrentHashMap.newKeySet();
	/** Players whose client is due a fresh snapshot at the next sync point. */
	private static final Set<UUID> SYNC_PENDING = ConcurrentHashMap.newKeySet();
	/** Coalescing window for {@link #changed}: one sync per player per window. */
	private static final int SYNC_INTERVAL_TICKS = 10;
	private static int ticksSinceFlush;
	private static int ticksSinceSync;

	private CharacterManager() {
	}

	/**
	 * Cache entry. {@code owner} tracks WHICH entity currently owns this data —
	 * a UUID can briefly own two sessions during a duplicate/zombie login (the
	 * new player entity is constructed before the old one's disconnect cleanup
	 * runs). Keeping data keyed to its owner prevents an old session's
	 * disconnect from evicting or overwriting the new session's live state.
	 */
	private static final class CachedCharacter {
		private ServerPlayer owner;
		private final PlayerCharacterData data;
		/**
		 * True once a real login claimed this entry. An entry some other code
		 * path created for a UUID that is not logged in must never outrank
		 * what is saved on disk (see {@link #initializeCharacter}).
		 */
		private boolean joined;
		/** The last snapshot {@link #sync} sent; null = always send. */
		private net.minecraft.nbt.Tag lastSent;
		private com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload lastIdentity;
		private java.util.List<com.dwurdy.lifepath.network.s2c
				.SkillsSummaryPayload.SkillCard> lastCards;

		private CachedCharacter(ServerPlayer owner, PlayerCharacterData data) {
			this.owner = owner;
			this.data = data;
		}

		/** A new entity or login starts from nothing the client can rely on. */
		private void forgetSent() {
			lastSent = null;
			lastIdentity = null;
			lastCards = null;
		}
	}

	/** Registers lifecycle hooks. Called once during common mod init. */
	public static void init() {
		var platform = Platform.get();
		platform.onPlayerJoin(CharacterManager::initializeCharacter);
		platform.onPlayerDisconnect(player -> {
			saveCharacter(player);
			// Evict only if THIS session still owns the entry — a stale/zombie
			// session must not remove a newer session's cache NOR its dirty
			// flag (clearing it would let SERVER_STOPPING skip the flush and
			// lose the live session's unflushed mutations).
			CACHE.computeIfPresent(player.getUUID(), (uuid, entry) -> {
				if (entry.owner != player) {
					return entry;
				}
				DIRTY.remove(uuid);
				SYNC_PENDING.remove(uuid);
				return null;
			});
		});
		platform.onPlayerRespawn((oldPlayer, newPlayer, alive) -> {
			// Respawn builds a NEW entity for the same UUID — the cache entry
			// must follow it or owner-gated save/evict would silently no-op
			// (data still keyed to the dead entity → flushes skipped, cache
			// leak on disconnect).
			CACHE.computeIfPresent(newPlayer.getUUID(), (uuid, entry) -> {
				entry.owner = newPlayer;
				entry.forgetSent();
				return entry;
			});
			syncCharacter(newPlayer);
		});
		platform.onPlayerChangeWorld((player, origin, destination) ->
				syncCharacter(player));
		platform.onEndServerTick(server -> {
			if (++ticksSinceFlush >= flushIntervalTicks()) {
				ticksSinceFlush = 0;
				flushDirty(server);
				evictOffline(server);
			}
			if (++ticksSinceSync >= SYNC_INTERVAL_TICKS) {
				ticksSinceSync = 0;
				flushPendingSyncs(server);
			}
		});
		platform.onServerStopping(server -> {
			flushDirty(server);
			CACHE.clear();
			DIRTY.clear();
			SYNC_PENDING.clear();
		});
	}

	/**
	 * Loads (or reloads) the player's data into the cache and syncs the client.
	 * If an entry already exists for this UUID (e.g. duplicate login while a
	 * zombie session is still winding down), the EXISTING cached data is kept —
	 * it may hold unflushed mutations that are fresher than what was just read
	 * from disk — and ownership transfers to the new entity.
	 *
	 * <p>Only an entry a real login created is kept. Machines act through fake
	 * players that carry their OWNER's UUID (Create deployers, ComputerCraft
	 * turtles, claim mods); an entry left behind by one of those holds empty
	 * defaults, and adopting it here would overwrite the owner's saved
	 * progress the next time they log in.
	 */
	public static void initializeCharacter(ServerPlayer player) {
		CACHE.compute(player.getUUID(), (uuid, entry) -> {
			if (entry == null || !entry.joined && entry.owner != player) {
				entry = new CachedCharacter(player, CharacterAttachments.get(player));
			}
			entry.owner = player;
			entry.joined = true;
			entry.forgetSent();
			return entry;
		});
		// Offline half of `/lifepath character resetall`: a marker in world
		// saved data means this player's persisted data predates the wipe —
		// reset BEFORE decay/sync so the login lands on fresh defaults and
		// the join catalog push (SelectionService, registered after this
		// hook) re-arms the pickers. The marker is consumed only AFTER the
		// reset is durably saved — consuming first would silently lose the
		// deferred wipe if saveCharacter threw or the JVM died between.
		var server = player.getServer();
		if (server != null) {
			var pending = com.dwurdy.lifepath.character.persistence
					.PendingResetsData.get(server);
			if (pending.isPending(player.getUUID())) {
				PlayerCharacterData data = getCharacter(player);
				data.reset();
				markDirty(player);
				saveCharacter(player);
				pending.consume(player.getUUID());
				LifepathMod.LOGGER.info("consumed pending reset for {} ({})",
						player.getName().getString(), player.getUUID());
			}
		}
		// Lazy decay trigger (M3-3): offline elapsed time is charged once here —
		// deterministic because the window anchors on persisted timestamps.
		if (com.dwurdy.lifepath.perf.PerfCounters.time("decay.login_batch",
				() -> com.dwurdy.lifepath.feedback.FeedbackService
						.applyDecayWithFeedback(player, System.currentTimeMillis())) > 0) {
			markDirty(player);
		}
		if (com.dwurdy.lifepath.skill.SkillMilestoneService
				.grantReached(getCharacter(player)) > 0) {
			markDirty(player);
		}
		syncCharacter(player);
	}

	/**
	 * Returns the player's cached character data, lazy-loading it from the
	 * attachment on first access. The returned object is the live model —
	 * mutate it, then {@link #markDirty}. Call on the server thread only, and
	 * only for players currently connected (an offline entity would leak a
	 * cache entry with no eviction path).
	 *
	 * <p>Automation actors have no character: they get throwaway defaults that
	 * are never cached, saved or synced. See {@link #initializeCharacter} for
	 * why caching one is dangerous.
	 */
	public static PlayerCharacterData getCharacter(ServerPlayer player) {
		if (isAutomation(player)) {
			return PlayerCharacterData.createDefault();
		}
		return CACHE.computeIfAbsent(player.getUUID(),
				uuid -> new CachedCharacter(player, CharacterAttachments.get(player))).data;
	}

	/** Flags the player's cached data as modified; persisted at the next flush point. */
	public static void markDirty(ServerPlayer player) {
		if (isAutomation(player)) {
			return;
		}
		DIRTY.add(player.getUUID());
	}

	/**
	 * Convenience for mutation call sites: marks dirty and schedules a client
	 * sync (synced fields changed ⇒ client must see them). Syncs are coalesced
	 * to one per player per {@link #SYNC_INTERVAL_TICKS}: a snapshot is a full
	 * copy of the character, and fast mining or a dozen passives would
	 * otherwise send many of them every second.
	 */
	public static void changed(ServerPlayer player) {
		if (isAutomation(player)) {
			return;
		}
		markDirty(player);
		SYNC_PENDING.add(player.getUUID());
	}

	private static boolean isAutomation(ServerPlayer player) {
		return Platform.isInitialized() && Platform.get().isAutomation(player);
	}

	/**
	 * Writes the cached data back to the persistent attachment. No-op if the
	 * player no longer owns the cache entry (e.g. a zombie session flushing
	 * after a duplicate login already transferred ownership).
	 */
	public static void saveCharacter(ServerPlayer player) {
		CachedCharacter entry = CACHE.get(player.getUUID());
		if (entry != null && entry.owner == player) {
			CharacterAttachments.set(player, entry.data);
			DIRTY.remove(player.getUUID());
		}
	}

	/** Sends the syncs {@link #changed} queued, skipping any that changed nothing visible. */
	private static void flushPendingSyncs(MinecraftServer server) {
		if (SYNC_PENDING.isEmpty()) {
			return;
		}
		var due = java.util.List.copyOf(SYNC_PENDING);
		SYNC_PENDING.clear();
		for (UUID uuid : due) {
			ServerPlayer player = server.getPlayerList().getPlayer(uuid);
			if (player != null) {
				sync(player, false);
			}
		}
	}

	/** Sends a full bounded snapshot of the player's synced state to their client, now. */
	public static void syncCharacter(ServerPlayer player) {
		if (isAutomation(player)) {
			return;
		}
		SYNC_PENDING.remove(player.getUUID());
		sync(player, true);
	}

	private static void sync(ServerPlayer player, boolean force) {
		PlayerCharacterData data = getCharacter(player);
		try {
			PlayerCharacterData snapshot =
					snapshotForSync(data, System.currentTimeMillis());
			// M7-3: payload size in bytes rides the counters alongside the
			// send timing so the report has both volume and cost per sync.
			net.minecraft.nbt.Tag encoded = PlayerCharacterData.CODEC.encodeStart(
					net.minecraft.nbt.NbtOps.INSTANCE, snapshot).result().orElse(null);
			CachedCharacter entry = CACHE.get(player.getUUID());
			if (entry != null) {
				// Passives touch only server bookkeeping on most sweeps — the
				// client already has this exact state.
				if (!force && encoded != null && encoded.equals(entry.lastSent)) {
					return;
				}
				entry.lastSent = encoded;
			}
			com.dwurdy.lifepath.perf.PerfCounters.record(
					"sync.payload_bytes", encoded == null ? 0 : encoded.sizeInBytes());
			com.dwurdy.lifepath.perf.PerfCounters.time("sync.character",
					() -> LifepathNetworking.sendTo(player,
							new CharacterSyncPayload(snapshot)));
			// M6-1: display strings ride the same funnel so identity text is
			// fresh after join/respawn/dimension change/mutation.
			var identity = IdentitySummary.build(data);
			if (force || entry == null || !identity.equals(entry.lastIdentity)) {
				com.dwurdy.lifepath.perf.PerfCounters.time("sync.identity",
						() -> LifepathNetworking.sendTo(player, identity));
			}
			// M6-2: per-skill display cards ride the same funnel. The whole
			// set is large, so routine updates send only the changed cards.
			var cards = com.dwurdy.lifepath.skill.SkillSummary.build(data,
					System.currentTimeMillis());
			var update = force || entry == null
					? cards : cards.since(entry.lastCards);
			if (update.full() || !update.skills().isEmpty()) {
				com.dwurdy.lifepath.perf.PerfCounters.time("sync.skills",
						() -> LifepathNetworking.sendTo(player, update));
			}
			if (entry != null) {
				entry.lastIdentity = identity;
				entry.lastCards = cards.skills();
			}
			// M6-4: identity/condition deltas become feedback events — the
			// funnel covers every mutation path, so no caller needs to
			// remember to notify.
			com.dwurdy.lifepath.feedback.FeedbackService
					.onSync(player, data);
		} catch (Exception e) {
			LifepathMod.LOGGER.error("failed to send character sync to {}", player.getUUID(), e);
		}
	}

	/**
	 * Deep-copies {@code data} for the wire and prunes expired cooldowns from
	 * the copy (the server model keeps them until they naturally clear — the
	 * snapshot must show only active cooldowns). Codec round-trip is used so
	 * the copy can never share mutable state with the cache.
	 */
	static PlayerCharacterData snapshotForSync(PlayerCharacterData data, long nowMillis) {
		PlayerCharacterData copy = CharacterPersistence.copy(data);
		copy.clearExpiredCooldowns(nowMillis);
		// Passive-schedule markers are server bookkeeping, not cooldowns —
		// a HUD iterating cooldowns must never see them (M4-4).
		copy.cooldowns().keySet().stream()
				.filter(com.dwurdy.lifepath.ability.CooldownService::isScheduleKey)
				.toList().forEach(copy::removeCooldown);
		ResourceService.dormant(data).forEach(copy::removeResource);
		// The anti-exploit ledger is server-only bookkeeping - never synced.
		copy.clearActionSignatures();
		return copy;
	}

	private static void flushDirty(MinecraftServer server) {
		// getPlayerList() is null when shutdown fires before full init (e.g.
		// a failed port bind) — nothing to flush then.
		var players = server.getPlayerList();
		if (players == null) {
			return;
		}
		for (ServerPlayer player : players.getPlayers()) {
			if (DIRTY.contains(player.getUUID())) {
				saveCharacter(player);
			}
		}
	}

	/** Safety net: drops entries for UUIDs with no online player behind them. */
	private static void evictOffline(MinecraftServer server) {
		CACHE.keySet().removeIf(uuid ->
				server.getPlayerList().getPlayer(uuid) == null);
		DIRTY.retainAll(CACHE.keySet());
	}

	private static int flushIntervalTicks() {
		return Math.max(MIN_FLUSH_INTERVAL_TICKS,
				LifepathConfig.getInt(LifepathMod.id("character"), "flush_interval_ticks"));
	}
}
