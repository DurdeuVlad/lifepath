package com.dwurdy.lifepath.ability;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.ability.AbilityVocabulary.TargetContext;
import com.dwurdy.lifepath.character.CharacterManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/**
 * AoE target resolvers (M4-3): {@code entities_in_radius} and
 * {@code blocks_in_radius} — the multi-target complement to {@code self}.
 * Radius params clamp to {@code abilities.toml} {@code nearby_max_radius};
 * unloaded chunks are skipped rather than force-loaded.
 *
 * <p>Params: {@code radius} (required-ish, default 8 → clamped),
 * {@code entity} idOrTag filter + {@code living_only} (entity resolver),
 * {@code harmful} (spares own pets, allies and PvP-protected players),
 * {@code cone_degrees} (full opening angle along the look; needs sight),
 * {@code block} idOrTag filter (block resolver).
 */
final class BuiltinTargets {
	private BuiltinTargets() {}

	private static boolean initialized;

	/** Harmful abilities spare the caster's pets, allies and, with PvP off, players. */
	private static boolean mayHarm(ServerPlayer self, Entity e) {
		if (e instanceof Player other && !self.canHarmPlayer(other)) {
			return false;
		}
		if (e instanceof OwnableEntity pet && self.getUUID().equals(pet.getOwnerUUID())) {
			return false;
		}
		return !self.isAlliedTo(e);
	}

	/** In front of the player, inside the cone, and not behind a wall. */
	private static boolean inCone(ServerPlayer self, Entity e, double minDot) {
		var to = e.getBoundingBox().getCenter().subtract(self.getEyePosition());
		// Point blank the angle is meaningless: a mob at your feet still counts.
		return (to.lengthSqr() < 2.25 || self.getLookAngle().dot(to.normalize()) >= minDot)
				&& self.hasLineOfSight(e);
	}

	static void init() {
		if (initialized) {
			return;
		}
		initialized = true;

		AbilityVocabulary.registerTarget(LifepathMod.id("entities_in_radius"), (ctx, params) ->
				com.dwurdy.lifepath.perf.PerfCounters.time(
						"scan.entities_in_radius", () -> {
			var p = ctx.self();
			String idOrTag = BuiltinConditions.str(params, "entity");
			if (p == null) {
				return List.of();
			}
			int radius = BuiltinConditions.radius(params);
			boolean livingOnly = BuiltinConditions.bool(params, "living_only", true);
			Predicate<Entity> type = entityMatcher(idOrTag);
			double r2 = radius * radius;
			boolean harmful = BuiltinConditions.bool(params, "harmful", false);
			// Dot product against the look vector; no cone_degrees = all round.
			double cone = BuiltinConditions.num(params, "cone_degrees", 360);
			double minDot = cone >= 360 ? -2 : Math.cos(Math.toRadians(cone / 2));
			List<TargetContext> out = new ArrayList<>();
			for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(radius),
					e -> !e.isSpectator()
							&& (!livingOnly || (e instanceof LivingEntity
									&& !(e instanceof ArmorStand)))
							&& e.distanceToSqr(p) <= r2
							&& (!harmful || mayHarm(p, e))
							&& (minDot <= -1 || inCone(p, e, minDot)))) {
				if (type == null || type.test(e)) {
					// Player targets carry their OWN model — resource/XP
					// actions act per-target; non-players get null.
					out.add(new TargetContext(e, e.blockPosition(),
							e instanceof ServerPlayer sp
									? CharacterManager.getCharacter(sp) : null));
				}
			}
			return out;
		}));

		AbilityVocabulary.registerTarget(LifepathMod.id("blocks_in_radius"), (ctx, params) ->
				com.dwurdy.lifepath.perf.PerfCounters.time(
						"scan.blocks_in_radius", () -> {
			var p = ctx.self();
			String idOrTag = BuiltinConditions.str(params, "block");
			if (p == null || idOrTag == null) {
				return List.of(); // required filter — fail closed, don't match-all
			}
			// Tighter than nearby_max_radius: this resolver scans the whole
			// cube with no early exit, so cap hard and bound the result count.
			int radius = Math.min(BuiltinConditions.radius(params), 32);
			int limit = Math.min(Math.max(1,
					(int) BuiltinConditions.num(params, "limit", 64)), 512);
			Predicate<net.minecraft.world.level.block.state.BlockState> match = blockMatcher(idOrTag);
			if (match == null) {
				return List.of();
			}
			BlockPos center = p.blockPosition();
			List<TargetContext> out = new ArrayList<>();
			for (BlockPos pos : BlockPos.withinManhattan(center, radius, radius, radius)) {
				if (out.size() >= limit) {
					break;
				}
				if (pos.closerThan(center, radius + 0.5)
						&& p.level().hasChunkAt(pos)
						&& match.test(p.level().getBlockState(pos))) {
					// Block targets carry no character model — caster-model
					// actions (resources/XP) don't multiply per resolved block.
					out.add(new TargetContext(null, pos.immutable(), null));
				}
			}
			return out;
		}));
	}

	@org.jetbrains.annotations.Nullable
	private static Predicate<Entity> entityMatcher(@org.jetbrains.annotations.Nullable String idOrTag) {
		if (idOrTag == null) {
			return null; // absent filter matches everything
		}
		return BuiltinConditions.entityMatcher(idOrTag);
	}

	@org.jetbrains.annotations.Nullable
	private static Predicate<net.minecraft.world.level.block.state.BlockState> blockMatcher(
			@org.jetbrains.annotations.Nullable String idOrTag) {
		return BuiltinConditions.blockMatcher(idOrTag);
	}

	/** Test hook — pairs with {@link AbilityVocabulary#resetForTests}. */
	static void resetForTests() {
		initialized = false;
	}
}
