package com.dwurdy.lifepath.ability;

import com.google.gson.JsonObject;
import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.attribute.ModAttributes;
import com.dwurdy.lifepath.ability.AbilityVocabulary.TargetContext;
import com.dwurdy.lifepath.network.s2c.HighlightEntitiesPayload;
import com.dwurdy.lifepath.network.LifepathNetworking;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/**
 * The M4-3 action vocabulary (GAMEDESIGN §12.3) — the "then do" primitives.
 * Registered additively in {@link AbilityVocabulary}. Actions acting on
 * entities/positions no-op when the resolved {@link TargetContext} lacks the
 * part they need (e.g. data-path evaluation has no live entities).
 *
 * <p><b>modify_attribute semantics:</b> modifiers are <i>temporary</i>
 * (vanilla never persists them across entity unload). {@code duration_ticks}
 * absent = transient-until-unload; present = auto-removed after that many
 * server ticks via an expiry queue on the ability tick.
 */
final class BuiltinActions {
	private BuiltinActions() {}

	private static boolean initialized;

	/** Pending attribute-modifier expiries (world, entity, attribute, modifier, tick). */
	private record PendingExpiry(net.minecraft.resources.ResourceKey<Level> world,
			UUID entity, ResourceLocation attribute, ResourceLocation modifierId, long expireTick) {}

	private static final List<PendingExpiry> EXPIRIES = new ArrayList<>();
	private static long tick;

	static void init() {
		if (initialized) {
			return;
		}
		initialized = true;

		// Pending expiries must not linger across an integrated-server restart
		// in the same JVM (dev); temporary modifiers die on unload anyway.
		com.dwurdy.lifepath.platform.Platform.get()
				.onServerStopped(server -> EXPIRIES.clear());

		register("apply_effect", (target, ctx, params) -> {
			ResourceLocation effect = id(params, "effect");
			if (!(target.entity() instanceof LivingEntity le) || effect == null) {
				return;
			}
			var entry = BuiltInRegistries.MOB_EFFECT.getOptional(effect).orElse(null);
			if (entry == null) {
				return;
			}
			int duration = (int) num(params, "duration", 200);
			int amplifier = (int) num(params, "amplifier", 0);
			// Swirls on yourself fill the first-person view, so effects on the
			// caster keep only their icon. On others the swirl is the cue.
			boolean visible = bool(params, "visible", le != ctx.self());
			le.addEffect(new MobEffectInstance(entry, duration, amplifier,
					!visible, visible, true));
		});

		register("remove_effect", (target, ctx, params) -> {
			if (!(target.entity() instanceof LivingEntity le)) {
				return;
			}
			String idOrTag = str(params, "effect");
			if (idOrTag == null) {
				return;
			}
			if (idOrTag.startsWith("#")) {
				ResourceLocation tag = ResourceLocation.tryParse(idOrTag.substring(1));
				if (tag == null) {
					return;
				}
				var key = net.minecraft.tags.TagKey.create(
						net.minecraft.core.registries.Registries.MOB_EFFECT, tag);
				le.getActiveEffectsMap().keySet().stream()
						.filter(e -> BuiltInRegistries.MOB_EFFECT.wrapAsHolder(e).is(key)).toList()
						.forEach(le::removeEffect);
			} else {
				ResourceLocation effect = ResourceLocation.tryParse(idOrTag);
				if (effect != null) {
					BuiltInRegistries.MOB_EFFECT.getOptional(effect)
							.ifPresent(le::removeEffect);
				}
			}
		});

		register("modify_attribute", (target, ctx, params) -> {
			ResourceLocation attribute = id(params, "attribute");
			String opName = str(params, "operation");
			if (!(target.entity() instanceof LivingEntity le) || attribute == null
					|| opName == null || !hasNumber(params, "value")) {
				return;
			}
			var entry = ModAttributes.find(attribute);
			var instance = entry == null ? null : le.getAttribute(entry);
			AttributeModifier.Operation op = switch (opName) {
				case "add_value" -> AttributeModifier.Operation.ADDITION;
				case "add_multiplied_base" -> AttributeModifier.Operation.MULTIPLY_BASE;
				case "add_multiplied_total" -> AttributeModifier.Operation.MULTIPLY_TOTAL;
				default -> null;
			};
			if (instance == null || op == null) {
				return;
			}
			// Modifier id namespaces ability AND attribute — one ability may
			// touch several attributes without collisions; re-applying the same
			// (ability, attribute) pair replaces rather than stacking.
			ResourceLocation modifierId = LifepathMod.id("ability/"
					+ (ctx.abilityId() != null ? ctx.abilityId() : "external").toString()
							.replace(':', '_')
					+ "/" + attribute.toString().replace(':', '_'));
			double value = num(params, "value", 0);
			instance.removeModifier(ModAttributes.modifierUuid(modifierId)); // re-application replaces, never stacks
			instance.addTransientModifier(
					ModAttributes.modifier(modifierId, value, op));
			if (hasNumber(params, "duration_ticks") && le.level() instanceof ServerLevel) {
				// Keyed by the MODIFIED entity — expiry must find the target,
				// not the caster. Recast replaces the pending entry so the
				// first cast's timer can't truncate the refreshed duration.
				EXPIRIES.removeIf(e -> e.entity().equals(le.getUUID())
						&& e.attribute().equals(attribute)
						&& e.modifierId().equals(modifierId));
				EXPIRIES.add(new PendingExpiry(le.level().dimension(),
						le.getUUID(), attribute, modifierId,
						tick + (long) num(params, "duration_ticks", 0)));
			}
		});

		register("damage", (target, ctx, params) -> {
			if (!(target.entity() instanceof LivingEntity le) || !hasNumber(params, "amount")) {
				return;
			}
			if (!(le.level() instanceof ServerLevel world)) {
				return;
			}
			float amount = (float) num(params, "amount", 0);
			if (amount <= 0) {
				return; // negative damage would heal while playing hurt feedback
			}
			String source = str(params, "source");
			DamageSource ds = source == null ? world.damageSources().generic()
					: switch (source) {
						case "magic" -> world.damageSources().magic();
						case "starve" -> world.damageSources().starve();
						case "fall" -> world.damageSources().fall();
						case "fire" -> world.damageSources().inFire();
						case "wither" -> world.damageSources().wither();
						case "drown" -> world.damageSources().drown();
						default -> world.damageSources().generic();
					};
			if (ctx.self() != null && le != ctx.self()) {
				// Name the caster: kills then drop XP and player-only loot,
				// and the server's PvP rule applies to player victims.
				ds = new DamageSource(ds.typeHolder(), ctx.self());
			}
			le.hurt(ds, amount);
		});

		// Sets the target burning — {@code duration_ticks} (default 80). Never
		// shortens an existing burn; re-application only extends.
		register("ignite", (target, ctx, params) -> {
			Entity e = target.entity();
			if (!(e instanceof LivingEntity)) {
				return;
			}
			int ticks = Math.max(1, (int) num(params, "duration_ticks", 80));
			e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), ticks));
		});

		// M14-3 powder-snow-style freeze: writes the entity's frost meter
		// (shiver overlay + freeze damage past the vanilla threshold). Only
		// extends an existing value — never thaws. Entities immune to
		// freezing (canFreeze=false) are skipped.
		register("freeze_ticks", (target, ctx, params) -> {
			Entity e = target.entity();
			int ticks = (int) num(params, "ticks", 0);
			if (e == null || ticks <= 0 || !e.canFreeze()) {
				return;
			}
			e.setTicksFrozen(Math.max(e.getTicksFrozen(), ticks));
		});

		// M14-2 nutrition seam: feeds the target without an eat animation so
		// non-food items (automaton iron) can nourish a species whose diet
		// gates normal food. Vanilla food shape — {@code nutrition} is
		// half-shanks, {@code saturation_modifier} multiplies like vanilla
		// (saturation gained = nutrition × modifier × 2).
		register("feed", (target, ctx, params) -> {
			if (!(target.entity() instanceof ServerPlayer p)) {
				return;
			}
			int nutrition = (int) num(params, "nutrition", 0);
			float satMod = (float) num(params, "saturation_modifier", 0.0);
			if (nutrition <= 0 || satMod < 0) {
				return;
			}
			p.getFoodData().eat(nutrition, satMod);
		});

		// Chorus-fruit-style blink (M8-1, Enderian): samples {@code attempts}
		// random offsets within {@code range} blocks, picks the first spot with
		// two non-colliding blocks for the body and a floor within 4 below —
		// never into a wall, void, or lava. No-op when every sample fails.
		register("random_teleport", (target, ctx, params) -> {
			Entity e = target.entity();
			if (e == null || !(e.level() instanceof ServerLevel world)) {
				return;
			}
			// Bounded so malformed data can't turn one cast into a chunk-load storm.
			double range = Math.min(Math.max(num(params, "range", 8), 1), 64);
			int attempts = Math.min(Math.max(1, (int) num(params, "attempts", 16)), 64);
			if (bool(params, "forward", false) && stepForward(world, e, range)) {
				return;
			}
			var rand = world.getRandom();
			for (int i = 0; i < attempts; i++) {
				double tx = e.getX() + (rand.nextDouble() - 0.5) * 2 * range;
				double ty = e.getY() + (rand.nextDouble() - 0.5) * 2
						* Math.min(range, 6);
				double tz = e.getZ() + (rand.nextDouble() - 0.5) * 2 * range;
				BlockPos pos = BlockPos.containing(tx, ty, tz);
				if (!isSafeSpot(world, pos)) {
					continue;
				}
				teleport(world, e, tx, pos.getY(), tz);
				return;
			}
		});

		register("heal", (target, ctx, params) -> {
			if (target.entity() instanceof LivingEntity le && hasNumber(params, "amount")) {
				float amount = (float) num(params, "amount", 0);
				if (amount > 0) { // heal(<=0) bypasses the death path — never allow
					le.heal(amount);
				}
			}
		});

		register("grow_blocks", (target, ctx, params) -> {
			BlockPos pos = target.pos();
			if (pos == null || ctx.self() == null) {
				return;
			}
			ServerLevel world = (ServerLevel) ctx.self().level();
			int rolls = Math.max(1, (int) num(params, "growth_rolls", 1));
			for (int i = 0; i < rolls; i++) {
				var state = world.getBlockState(pos);
				if (state.getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock f
						&& f.isValidBonemealTarget(world, pos, state, false)) {
					f.performBonemeal(world, world.getRandom(), pos, state);
				} else {
					break;
				}
			}
		});

		register("freeze_water", (target, ctx, params) -> {
			BlockPos pos = target.pos();
			if (pos == null || ctx.self() == null) {
				return;
			}
			ServerLevel world = (ServerLevel) ctx.self().level();
			boolean temporary = bool(params, "temporary", true);
			int radius = Math.min((int) num(params, "radius", 0), 16);
			if (radius <= 0) {
				freezeWater(world, pos, temporary);
				return;
			}
			// Surface mode: every open water top in the disc, at foot level
			// or one below, so the caster can walk out on it.
			for (BlockPos p : BlockPos.betweenClosed(pos.offset(-radius, -1, -radius),
					pos.offset(radius, 0, radius))) {
				int dx = p.getX() - pos.getX(), dz = p.getZ() - pos.getZ();
				if (dx * dx + dz * dz <= radius * radius && world.hasChunkAt(p)
						&& world.getBlockState(p.above()).isAir()) {
					freezeWater(world, p.immutable(), temporary);
				}
			}
		});

		register("highlight_entities", (target, ctx, params) -> {
			Entity e = target.entity();
			if (e == null || ctx.self() == null) {
				return;
			}
			int duration = (int) num(params, "duration_ticks", 100);
			String visibility = str(params, "visibility");
			var payload = new HighlightEntitiesPayload(List.of(e.getId()), duration);
			ServerLevel world = (ServerLevel) ctx.self().level();
			if ("global".equals(visibility)) {
				for (ServerPlayer watcher : world.players()) {
					if (watcher.distanceToSqr(e) <= 128 * 128) {
						LifepathNetworking.sendTo(watcher, payload);
					}
				}
			} else {
				// private: the casting player only — never the global glowing flag
				LifepathNetworking.sendTo(ctx.self(), payload);
			}
		});

		register("consume_item", (target, ctx, params) -> {
			if (!(target.entity() instanceof ServerPlayer p)) {
				return;
			}
			String idOrTag = str(params, "item");
			Predicate<ItemStack> match = idOrTag == null ? null
					: BuiltinConditions.itemMatcher(idOrTag);
			if (match == null) {
				return;
			}
			consumeMatching(p.getInventory(), match,
					Math.max(1, (int) num(params, "count", 1)));
		});

		register("modify_resource", (target, ctx, params) -> {
			ResourceLocation res = id(params, "resource");
			if (res == null || target.data() == null) {
				return;
			}
			ServerPlayer sp = target.entity() instanceof ServerPlayer p
					? p : null;
			if (hasNumber(params, "set_to")) {
				com.dwurdy.lifepath.resource.ResourceService.setTo(
						target.data(), sp, res, num(params, "set_to", 0.0), ctx.now());
			} else {
				com.dwurdy.lifepath.resource.ResourceService.modify(
						target.data(), sp, res, num(params, "delta", 0.0), ctx.now());
			}
		});

		// Two-state resource flip (M9-4, Phantom form toggle): min ↔ max of the
		// resource's definition range. No-op on unknown resources.
		register("toggle_resource", (target, ctx, params) -> {
			ResourceLocation res = id(params, "resource");
			if (res == null || target.data() == null) {
				return;
			}
			var def = com.dwurdy.lifepath.registry.LifepathContent
					.resources().get(res);
			if (def == null) {
				return;
			}
			double cur = com.dwurdy.lifepath.resource.ResourceService
					.current(target.data(), res);
			double mid = (def.min() + def.max()) / 2.0;
			ServerPlayer sp = target.entity() instanceof ServerPlayer p
					? p : null;
			com.dwurdy.lifepath.resource.ResourceService.setTo(
					target.data(), sp, res, cur >= mid ? def.min() : def.max(), ctx.now());
		});

		register("play_sound", (target, ctx, params) -> {
			ResourceLocation sound = id(params, "sound");
			BlockPos pos = livePos(target);
			if (sound == null || pos == null || ctx.self() == null) {
				return;
			}
			var event = BuiltInRegistries.SOUND_EVENT.getOptional(sound).orElse(null);
			if (event == null) {
				return;
			}
			float volume = (float) num(params, "volume", 1.0);
			float pitch = (float) num(params, "pitch", 1.0);
			ctx.self().level().playSound(null, pos, event,
					SoundSource.PLAYERS, volume, pitch);
		});

		// M17: creative-style flight as a REFRESHED grant, not a permanent
		// write — mayfly persists in player NBT, so the grant's expiry rides
		// the persisted schedule-marker slot in the cooldown map and the
		// passive sweep revokes stale grants (AbilityEngine.reconcileFlight).
		// duration_ticks is the keep-alive window, not a session length.
		register("grant_flight", (target, ctx, params) -> {
			if (!(target.entity() instanceof ServerPlayer p) || target.data() == null) {
				return;
			}
			int ticks = Math.max(20, (int) num(params, "duration_ticks", 60));
			var ab = p.getAbilities();
			if (!ab.mayfly) {
				ab.mayfly = true;
				p.onUpdateAbilities();
			}
			// The marker refreshes every eval — reconciliation revokes flight
			// only when a marker EXISTS and has expired, so players never
			// granted flight by lifepath keep command/vanilla grants.
			CooldownService.markNextDue(target.data(), AbilityEngine.FLIGHT_GRANT_ID,
					ctx.now() + ticks * 50L);
		});

		// M-3 (morph): the anima_morph ability's toggle. Entity path only —
		// a data-path eval has no attributes to morph.
		register("morph_toggle", (target, ctx, params) -> {
			if (target.entity() instanceof ServerPlayer sp && target.data() != null) {
				com.dwurdy.lifepath.morph.MorphService
						.toggle(sp, target.data(), ctx.abilityId(), ctx.now());
			}
		});

		register("spawn_particle", (target, ctx, params) -> {
			ResourceLocation particle = id(params, "particle");
			BlockPos pos = livePos(target);
			if (particle == null || pos == null || ctx.self() == null) {
				return;
			}
			ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.getOptional(particle).orElse(null);
			if (!(type instanceof ParticleOptions effect)) {
				// dust/block/item particles need parameters — fail visibly, not silently
				LifepathMod.LOGGER.debug(
						"[ability] spawn_particle skipped: {} is not a simple particle", particle);
				return;
			}
			int count = (int) num(params, "count", 8);
			double dx = num(params, "dx", 0.3), dy = num(params, "dy", 0.5),
					dz = num(params, "dz", 0.3);
			double speed = num(params, "speed", 0.02);
			String shape = str(params, "shape");
			if (shape != null && target.entity() != null) {
				burst((ServerLevel) ctx.self().level(), target.entity(), effect,
						shape, Math.min(Math.max(1, count), 200),
						num(params, "speed", 0.3));
				return;
			}
			((ServerLevel) ctx.self().level()).sendParticles(effect,
					pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
					Math.max(1, count), dx, dy, dz, speed);
		});
	}

	/** Shortest forward step worth taking; anything nearer falls back to random. */
	private static final double MIN_FORWARD_STEP = 3;

	/**
	 * Steps as far as {@code range} along the look, stopping before the first
	 * wall. False when nothing in that direction is safe to stand on.
	 */
	private static boolean stepForward(ServerLevel world, Entity e, double range) {
		var eye = e.getEyePosition();
		var look = e.getLookAngle();
		var hit = world.clip(new net.minecraft.world.level.ClipContext(eye,
				eye.add(look.scale(range)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.ANY, e));
		for (double reach = eye.distanceTo(hit.getLocation()) - 0.5;
				reach >= MIN_FORWARD_STEP; reach--) {
			var at = eye.add(look.scale(reach));
			// Aiming at the ground or a ledge: try level with it, then around.
			for (int dy : new int[] {0, -1, 1}) {
				BlockPos pos = BlockPos.containing(at).above(dy);
				if (isSafeSpot(world, pos)) {
					teleport(world, e, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
					return true;
				}
			}
		}
		return false;
	}

	private static void teleport(ServerLevel world, Entity e, double x, double y, double z) {
		if (e instanceof ServerPlayer sp) {
			sp.teleportTo(world, x, y, z, sp.getYRot(), sp.getXRot());
		} else {
			e.teleportTo(world, x, y, z, java.util.Set.of(), e.getYRot(), e.getXRot());
		}
	}

	/** Where the target is now: an earlier action may have moved it. */
	private static BlockPos livePos(AbilityVocabulary.TargetContext target) {
		return target.entity() != null ? target.entity().blockPosition() : target.pos();
	}

	/** Freezes one still, unoccupied water block; anything else is left alone. */
	private static void freezeWater(ServerLevel world, BlockPos pos, boolean temporary) {
		var state = world.getBlockState(pos);
		if (!state.is(Blocks.WATER) || !state.getFluidState().isSource()) {
			return;
		}
		var ice = (temporary ? Blocks.FROSTED_ICE : Blocks.ICE).defaultBlockState();
		if (!world.isUnobstructed(ice, pos,
				net.minecraft.world.phys.shapes.CollisionContext.empty())) {
			return;
		}
		world.setBlockAndUpdate(pos, ice);
		if (temporary) {
			// Same path as FrostWalker: frosted ice + a scheduled melt tick.
			// (randomTick alone only melts under light, so night ice would persist.)
			world.scheduleTick(pos, Blocks.FROSTED_ICE,
					60 + world.getRandom().nextInt(61));
		}
	}

	/** Half-angle of the {@code cone} particle shape. */
	private static final double CONE_SPREAD = Math.toRadians(25);

	/**
	 * Throws particles outward from an entity: {@code cone} along its look,
	 * {@code ring} level with the ground in every direction. A count of zero
	 * makes the client read the offsets as a velocity.
	 */
	private static void burst(ServerLevel world, Entity from, ParticleOptions effect,
			String shape, int count, double speed) {
		var rand = world.getRandom();
		boolean cone = "cone".equals(shape);
		var look = from.getLookAngle();
		for (int i = 0; i < count; i++) {
			net.minecraft.world.phys.Vec3 dir;
			if (cone) {
				double spread = Math.tan(CONE_SPREAD);
				dir = look.add((rand.nextDouble() * 2 - 1) * spread,
						(rand.nextDouble() * 2 - 1) * spread,
						(rand.nextDouble() * 2 - 1) * spread).normalize();
			} else {
				double angle = Math.PI * 2 * i / count;
				dir = new net.minecraft.world.phys.Vec3(Math.cos(angle), 0.05, Math.sin(angle));
			}
			double y = cone ? from.getEyeY() - 0.2 : from.getY() + 0.4;
			double push = speed * (0.6 + rand.nextDouble() * 0.6);
			world.sendParticles(effect, from.getX() + dir.x * 0.6, y + dir.y * 0.6,
					from.getZ() + dir.z * 0.6, 0, dir.x, dir.y, dir.z, push);
		}
	}

	/** Processes the attribute-modifier expiry queue — driven by the ability tick. */
	static void onServerTick(net.minecraft.server.MinecraftServer server) {
		tick++;
		Iterator<PendingExpiry> it = EXPIRIES.iterator();
		while (it.hasNext()) {
			PendingExpiry e = it.next();
			if (tick < e.expireTick()) {
				continue;
			}
			it.remove();
			ServerLevel world = server.getLevel(e.world());
			Entity entity = world == null ? null : world.getEntity(e.entity());
			if (!(entity instanceof LivingEntity le)) {
				continue; // gone or unloaded — temporary modifiers die with the entity
			}
			var entry = ModAttributes.find(e.attribute());
			var instance = entry == null ? null : le.getAttribute(entry);
			if (instance != null) {
				instance.removeModifier(ModAttributes.modifierUuid(e.modifierId()));
			}
		}
	}

	private static void register(String name, AbilityVocabulary.ActionExecutor exec) {
		AbilityVocabulary.registerAction(LifepathMod.id(name), exec);
	}

	/**
	 * Removes up to {@code count} matching items across the WHOLE container —
	 * the same slot set {@code inventory_contains} counts
	 * ({@code getContainerSize} spans main + armor + offhand). A tighter
	 * scope here would let a matched stack the action can't reach satisfy
	 * the gate for free — an offhand iron nugget feeding Devour Iron
	 * forever. If a datapack says "consume a chestplate" it gets the worn
	 * one; the matcher is the author's scope control.
	 */
	static void consumeMatching(net.minecraft.world.Container inv,
			Predicate<ItemStack> match, int count) {
		int remaining = count;
		for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && match.test(stack)) {
				int take = Math.min(stack.getCount(), remaining);
				inv.removeItem(i, take);
				remaining -= take;
			}
		}
	}

	/** Feet+head must be non-colliding, with a solid floor within 4 blocks below. */
	private static boolean isSafeSpot(ServerLevel world, BlockPos pos) {
		if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
				|| !world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()) {
			return false;
		}
		for (int d = 1; d <= 4; d++) {
			BlockPos below = pos.below(d);
			var state = world.getBlockState(below);
			if (!state.getCollisionShape(world, below).isEmpty()) {
				return true;
			}
			if (!state.getFluidState().isEmpty()) {
				return false; // don't strand the caster in lava or mid-water
			}
		}
		return false;
	}

	@Nullable
	static ResourceLocation id(JsonObject params, String key) {
		return AbilityVocabulary.id(params, key);
	}

	@Nullable
	static String str(JsonObject params, String key) {
		return BuiltinConditions.str(params, key);
	}

	static double num(JsonObject params, String key, double def) {
		return AbilityVocabulary.num(params, key, def);
	}

	static boolean bool(JsonObject params, String key, boolean def) {
		return BuiltinConditions.bool(params, key, def);
	}

	static boolean hasNumber(JsonObject params, String key) {
		return BuiltinConditions.hasNumber(params, key);
	}

	/** Test hook — pairs with {@link AbilityVocabulary#resetForTests}. */
	static void resetForTests() {
		initialized = false;
		EXPIRIES.clear();
	}
}
