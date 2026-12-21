package com.dwurdy.lifepath.producer;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * In-memory record of recently player-placed block positions, per world
 * (M2-4 anti-exploit). A block the player placed awards no mining XP when
 * re-broken — the classic place-and-mine farm.
 *
 * <p><b>Deliberate limits (documented):</b> the tracker is RAM-only (a
 * restart forgives old placements — acceptable; persistence would cost more
 * than the exploit is worth) and bounded per world (oldest entries evict).
 * It covers the cheap case — immediate place/break loops — not long-horizon
 * farming, which diminishing returns (M3-4) is for.
 */
public final class PlacedBlockTracker {
	private PlacedBlockTracker() {
	}

	/** Positions retained per world before oldest-eviction. */
	static final int CAPACITY_PER_WORLD = 4096;

	private record WorldKey(net.minecraft.resources.ResourceKey<Level> dim) {
	}

	private static final Map<WorldKey, Map<BlockPos, Boolean>> TRACKED = new LinkedHashMap<>();

	/** Records {@code pos} in {@code world} as player-placed. */
	public static void record(Level world, BlockPos pos) {
		record(world.dimension(), pos);
	}

	/**
	 * Consumes the record: returns true (and clears it) the first time a
	 * recorded position is queried — one placement defeats one break.
	 */
	public static boolean consume(Level world, BlockPos pos) {
		return consume(world.dimension(), pos);
	}

	public static boolean contains(Level world, BlockPos pos) {
		return contains(world.dimension(), pos);
	}

	// RegistryKey-keyed seam: identical semantics, testable without a World.
	static synchronized void record(net.minecraft.resources.ResourceKey<Level> key, BlockPos pos) {
		tracked(key).put(pos.immutable(), Boolean.TRUE);
	}

	static synchronized boolean consume(net.minecraft.resources.ResourceKey<Level> key, BlockPos pos) {
		return tracked(key).remove(pos) != null;
	}

	static synchronized boolean contains(net.minecraft.resources.ResourceKey<Level> key, BlockPos pos) {
		return tracked(key).containsKey(pos);
	}

	private static Map<BlockPos, Boolean> tracked(net.minecraft.resources.ResourceKey<Level> key) {
		return TRACKED.computeIfAbsent(new WorldKey(key),
				k -> new LinkedHashMap<>(16, 0.75f, true) {
					@Override
					protected boolean removeEldestEntry(Map.Entry<BlockPos, Boolean> eldest) {
						return size() > CAPACITY_PER_WORLD;
					}
				});
	}

	/**
	 * Forgets everything. Called when a server stops: in singleplayer the next
	 * world runs in the same process and must not inherit these positions.
	 */
	public static synchronized void clear() {
		TRACKED.clear();
	}
}
