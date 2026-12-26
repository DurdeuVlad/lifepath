package com.dwurdy.lifepath.skill;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.content.GateDefinition;
import com.dwurdy.lifepath.network.LifepathNetworking;
import com.dwurdy.lifepath.network.s2c.GateSyncPayload;
import com.dwurdy.lifepath.platform.Platform;
import com.dwurdy.lifepath.registry.LifepathContent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Skill-unlock gate check shared by the vanilla action seams (block break,
 * item use, attack damage, entity interact). Each
 * {@code data/<ns>/gate/*.json} file binds registry tag ids to a minimum
 * level in the file's skill; an action on a tagged target is denied while
 * the player's level in that skill is below the gate. An untagged target is
 * always free — as are creative/spectator players and players whose
 * character can't be resolved.
 *
 * <p>The server is authoritative. Client calls resolve the synced character
 * snapshot via the source installed by
 * {@link #setClientCharacterSource} purely to PREVIEW the denial —
 * {@link #breakSpeedFactor} feeds the client's own mining-speed math so
 * feedback doesn't lag a round-trip; the server re-checks every action.
 */
public final class SkillGates {

	private SkillGates() {
	}

	/** {@code gates.toml}: master switch, per-action switches, level scale. */
	public static final ResourceLocation CONFIG = LifepathMod.id("gates");

	/** The gates a remote server told this client about (see GateSyncPayload). */
	private static volatile List<GateDefinition> clientGates = List.of();
	/** What each online player was last sent, so a config or datapack reload re-sends. */
	private static List<GateDefinition> lastSent;

	/** Registers the client preview sync and per-session cleanup. */
	public static void init() {
		var platform = Platform.get();
		platform.onPlayerJoin(player -> send(player, effectiveGates()));
		platform.onPlayerDisconnect(player -> denyMessageTicks.remove(player.getUUID()));
		platform.onServerStopped(server -> {
			denyMessageTicks.clear();
			lastSent = null;
		});
		platform.onEndServerTick(server -> {
			if (server.getTickCount() % 100 != 0) {
				return;
			}
			List<GateDefinition> now = effectiveGates();
			if (lastSent != null && !lastSent.equals(now)) {
				server.getPlayerList().getPlayers().forEach(player -> send(player, now));
			}
			lastSent = now;
		});
	}

	private static void send(ServerPlayer player, List<GateDefinition> gates) {
		try {
			LifepathNetworking.sendTo(player, new GateSyncPayload(gates));
		} catch (Exception e) {
			LifepathMod.LOGGER.error("failed to send gates to {}", player.getUUID(), e);
		}
	}

	public static void setClientGates(List<GateDefinition> gates) {
		float speed = DEFAULT_BREAK_SPEED;
		for (GateDefinition gate : gates) {
			if (gate.id().equals(MINING_SPEED)) {
				speed = gate.breakGates().getOrDefault(MINING_SPEED,
						Math.round(DEFAULT_BREAK_SPEED * 1000)) / 1000f;
			}
		}
		clientBreakSpeed = speed;
		clientGates = gates.stream().filter(gate -> !gate.id().equals(MINING_SPEED)).toList();
	}

	/** Whether {@code action} is gated at all. Unloaded config (tests) means yes. */
	static boolean enabled(String action) {
		return LifepathConfig.getOrDefault(CONFIG, "enabled", Boolean.TRUE)
				&& LifepathConfig.getOrDefault(CONFIG, action, Boolean.TRUE);
	}

	/** A gate file's level after {@code level_multiplier}, kept inside [0,100]. */
	static int scaledLevel(int level) {
		double scale = LifepathConfig.getOrDefault(CONFIG, "level_multiplier", 1.0);
		return (int) Math.max(0, Math.min(100, Math.round(level * scale)));
	}

	/** The shipped gates as the config leaves them — what clients should preview. */
	static List<GateDefinition> effectiveGates() {
		if (!enabled("enabled")) {
			return List.of();
		}
		List<GateDefinition> gates = new ArrayList<>(LifepathContent.gates().all().values().stream()
				.filter(g -> !SkillService.disabled(g.skill()))
				.map(g -> new GateDefinition(g.id(), g.skill(),
						effective("break", g.breakGates()), effective("use", g.useGates()),
						effective("attack", g.attackGates()),
						effective("interact", g.interactGates()),
						effective("equip", g.equipGates())))
				.toList());
		if (deniedBreakSpeed() != DEFAULT_BREAK_SPEED) {
			gates.add(new GateDefinition(MINING_SPEED, MINING_SPEED,
					Map.of(MINING_SPEED, Math.round(deniedBreakSpeed() * 1000)),
					Map.of(), Map.of(), Map.of(), Map.of()));
		}
		return List.copyOf(gates);
	}

	private static Map<ResourceLocation, Integer> effective(String action,
			Map<ResourceLocation, Integer> gates) {
		if (!enabled(action)) {
			return Map.of();
		}
		Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
		gates.forEach((tag, level) -> out.put(tag, scaledLevel(level)));
		return out;
	}

	/**
	 * A failed gate: the skill the file demands, the level it requires, and
	 * which action was checked ({@code "break"}, {@code "use"},
	 * {@code "attack"}, {@code "interact"}).
	 */
	public record Denial(ResourceLocation skill, int requiredLevel, String action) {
	}

	private static final float DEFAULT_BREAK_SPEED = 0.35f;
	/**
	 * Id of a made-up gate, and of the one made-up tag in it, that tells a
	 * client the configured mining speed in thousandths. No block carries the
	 * tag, so clients before 1.4.0 can keep it in their list without effect.
	 */
	private static final ResourceLocation MINING_SPEED = LifepathMod.id("engine/mining_speed");
	private static volatile float clientBreakSpeed = DEFAULT_BREAK_SPEED;

	/** Mining-speed multiplier while a {@code break} gate denies the block. */
	private static float deniedBreakSpeed() {
		return ((Number) LifepathConfig.getOrDefault(CONFIG, "low_level_mining_speed",
				(double) DEFAULT_BREAK_SPEED)).floatValue();
	}

	/** Damage cap for a swing whose weapon an {@code attack} gate denies. */
	public static double lowLevelDamage() {
		return LifepathConfig.getOrDefault(CONFIG, "low_level_damage", 1.0);
	}

	/** The first {@code break} gate this block fails, or {@code null} when
	 * mining it is allowed (untagged block, sufficient level, or nothing to
	 * enforce against). */
	@Nullable
	public static Denial denialForBreak(@Nullable Player player, @Nullable BlockState state) {
		return state == null ? null
				: scan(player, "break", GateDefinition::breakGates,
						tag -> state.is(TagKey.create(Registries.BLOCK, tag)));
	}

	/** The configured {@code low_level_mining_speed} while a break gate applies, else 1.0. */
	public static float breakSpeedFactor(@Nullable Player player, @Nullable BlockState state) {
		if (denialForBreak(player, state) == null) {
			return 1.0f;
		}
		return player.level().isClientSide() ? clientBreakSpeed : deniedBreakSpeed();
	}

	/** The first {@code use} gate this stack fails, or {@code null} when the
	 * use is allowed. */
	@Nullable
	public static Denial denialForUse(@Nullable Player player, @Nullable ItemStack stack) {
		return stack == null || stack.isEmpty() ? null
				: scan(player, "use", GateDefinition::useGates,
						tag -> stack.is(TagKey.create(Registries.ITEM, tag)));
	}

	/** The first {@code attack} gate this stack fails, or {@code null} when
	 * the swing lands normally — the caller clamps the damage to
	 * {@link #lowLevelDamage()} on a denial. */
	@Nullable
	public static Denial denialForAttack(@Nullable Player player, @Nullable ItemStack stack) {
		return stack == null || stack.isEmpty() ? null
				: scan(player, "attack", GateDefinition::attackGates,
						tag -> stack.is(TagKey.create(Registries.ITEM, tag)));
	}

	/** The first {@code interact} gate this entity type fails, or
	 * {@code null} when the interaction is allowed. */
	@Nullable
	public static Denial denialForInteract(@Nullable Player player, @Nullable Entity target) {
		return target == null ? null
				: scan(player, "interact", GateDefinition::interactGates,
						tag -> target.getType().builtInRegistryHolder()
								.is(TagKey.create(Registries.ENTITY_TYPE, tag)));
	}

	/** The first {@code equip} gate this stack fails, or {@code null} when
	 * slot placement is allowed. Right-click-equip is a separate path —
	 * datapacks should also list armour tags under {@code use}. */
	@Nullable
	public static Denial denialForEquip(@Nullable Player player, @Nullable ItemStack stack) {
		return stack == null || stack.isEmpty() ? null
				: scan(player, "equip", GateDefinition::equipGates,
						tag -> stack.is(TagKey.create(Registries.ITEM, tag)));
	}

	/**
	 * First-match-wins scan over every registered gate file's {@code map}:
	 * the first tag the target matches resolves the player's level in that
	 * file's skill — below it, the denial lands; at or above it, the action
	 * is allowed (same contract as {@code MaterialGates}: a sufficient
	 * level licenses the action, later gates are never consulted).
	 */
	@Nullable
	private static Denial scan(@Nullable Player player, String action,
			Function<GateDefinition, Map<ResourceLocation, Integer>> map,
			Predicate<ResourceLocation> tagHit) {
		if (player == null) {
			return null;
		}
		// The client works from what the server sent, already config-adjusted.
		boolean preview = player.level().isClientSide();
		if (!preview && !enabled(action) || unenforceable(player)) {
			return null;
		}
		for (GateDefinition gate : preview ? clientGates
				: LifepathContent.gates().all().values()) {
			if (!preview && SkillService.disabled(gate.skill())) {
				continue;
			}
			for (var entry : map.apply(gate).entrySet()) {
				if (tagHit.test(entry.getKey())) {
					int required = preview ? entry.getValue() : scaledLevel(entry.getValue());
					return levelOf(player, gate.skill()) < required
							? new Denial(gate.skill(), required, action) : null;
				}
			}
		}
		return null;
	}

	/** The character's level in {@code skill}; absent progress is level 0. */
	private static int levelOf(Player player, ResourceLocation skill) {
		PlayerCharacterData data = characterFor(player);
		if (data == null) {
			return 0;
		}
		SkillProgress progress = SkillService.progress(data, skill);
		return progress == null ? 0 : progress.level();
	}

	/**
	 * The player's character data, or {@code null} when none resolves:
	 * server players read the live model via {@link CharacterManager};
	 * client players read the synced snapshot mirror (once wired by the
	 * client bootstrap); anything else — a non-ServerPlayer on the server,
	 * an automation actor — is unresolvable.
	 */
	@Nullable
	private static PlayerCharacterData characterFor(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			// Machines have no skills to check; gating them would stop every
			// deployer and turtle in the pack.
			return Platform.get().isAutomation(serverPlayer) ? null
					: CharacterManager.getCharacter(serverPlayer);
		}
		if (player.level().isClientSide()) {
			return clientCharacter.get();
		}
		return null;
	}

	/** Gates never apply to no player, to creative/spectator mode, or to a
	 * character that can't be resolved — fail-open, the server re-checks. */
	private static boolean unenforceable(@Nullable Player player) {
		return player == null || player.isCreative() || player.isSpectator()
				|| characterFor(player) == null;
	}

	/**
	 * Client-side character source: main can't see the client sourceset's
	 * synced snapshot, so the client bootstrap installs it — wired once to
	 * {@code ClientCharacterState::snapshot}. Unset (dedicated server) it
	 * resolves nothing, and client-side checks are simply never gated.
	 */
	private static volatile Supplier<PlayerCharacterData> clientCharacter = () -> null;

	public static void setClientCharacterSource(Supplier<PlayerCharacterData> source) {
		clientCharacter = source;
	}

	private static final long DENY_MESSAGE_COOLDOWN_TICKS = 40;
	private static final Map<UUID, Long> denyMessageTicks = new HashMap<>();

	/** Rate-limited per player so per-tick checks — hold-to-mine, repeated
	 * swings — can't spam the actionbar. */
	public static void notifyDenied(ServerPlayer player, Denial denial) {
		long now = player.level().getGameTime();
		Long last = denyMessageTicks.get(player.getUUID());
		if (last != null && Math.abs(now - last) < DENY_MESSAGE_COOLDOWN_TICKS) {
			return;
		}
		if (denyMessageTicks.size() > 256) {
			denyMessageTicks.clear();
		}
		denyMessageTicks.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable("lifepath.gate.denied",
				denial.skill().getPath(), denial.requiredLevel(), denial.action()), true);
	}
}
