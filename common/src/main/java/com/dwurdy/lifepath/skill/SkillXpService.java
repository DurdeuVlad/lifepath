package com.dwurdy.lifepath.skill;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.content.SkillDefinition;
import com.dwurdy.lifepath.event.ActivityEvent;
import com.dwurdy.lifepath.event.SkillEvents;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The authoritative XP service (TIMELINE §5, M2-2). <b>Server-side only</b>:
 * every API takes a {@link ServerPlayer} or the model — no C2S "award
 * me XP" packet exists anywhere in the mod, so clients physically cannot
 * trigger it.
 *
 * <p>Award pipeline ({@link #awardXp}): validate (known skill, finite amount
 * &gt; 0, below max) → apply the ordered {@link XpModifier} pipeline → add XP →
 * recompute level from the skill's {@link LevelCurves level curve} → update
 * {@code highestLevel}/{@code lastMeaningfulUse} → mark dirty + re-sync →
 * fire {@link SkillEvents#LEVEL_UP} when the level rose.
 *
 * <p><b>Modifier seam:</b> {@link #registerModifier} appends to an ordered
 * list applied in registration order. The built-in
 * {@code lifepath:global_multiplier} (config {@code skills.toml
 * global_xp_multiplier}) is registered first; M3 lands aptitude,
 * specialization, and diminishing-returns modifiers behind it — no refactor
 * needed. Modifier contract: deterministic, side-effect-free, returns the
 * adjusted amount; {@code <=0} or NaN suppresses the gain, +Inf saturates, and
 * a thrown exception is isolated (logged ERROR, treated as identity).
 *
 * <p><b>Threading:</b> server main thread only — same contract as
 * {@code CharacterManager}. Registration is not thread-safe; do it during init.
 *
 * <p><b>{@code lastMeaningfulUse}</b> uses wall-clock millis — it records real
 * elapsed time for later decay/inactivity systems, not tick counts, so a
 * backwards clock step merely shifts an idle-start estimate.
 */
public final class SkillXpService {
	private SkillXpService() {
	}

	/** Outcome of an award/set operation, returned for producers and tests. */
	public record XpResult(int levelsGained, int oldLevel, int newLevel,
			double xpBefore, double xpAfter, boolean applied) {
	}

	private static final Map<ResourceLocation, XpModifier> MODIFIERS = new LinkedHashMap<>();
	private static final ResourceLocation GLOBAL_MULTIPLIER = LifepathMod.id("global_multiplier");
	private static final ResourceLocation SKILLS_CONFIG = LifepathMod.id("skills");
	private static boolean initialized;

	/** Registers the built-in config-multiplier modifier. Idempotent. */
	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		registerModifier(GLOBAL_MULTIPLIER, (ctx, amount) ->
				amount * ((Number) LifepathConfig.getOrDefault(
						SKILLS_CONFIG, "global_xp_multiplier", 1.0)).doubleValue());
		// A beginner sees a level within minutes instead of hours; the boost
		// fades to nothing, so the long climb keeps its pace.
		registerModifier(LifepathMod.id("early_level_boost"), (ctx, amount) ->
				amount * earlyLevelBoost(ctx.progress().level(),
						((Number) LifepathConfig.getOrDefault(SKILLS_CONFIG,
								"early_level_boost", 1.0)).doubleValue(),
						((Number) LifepathConfig.getOrDefault(SKILLS_CONFIG,
								"early_level_boost_until", 20)).intValue()));
		// Per-skill multiplier: config key "<skill_path>_xp_multiplier" (unknown
		// skills get 1.0 via getOrDefault). Runs after the global multiplier.
		registerModifier(LifepathMod.id("per_skill_multiplier"), (ctx, amount) ->
				amount * ((Number) LifepathConfig.getOrDefault(SKILLS_CONFIG,
						ctx.skillId().getPath() + "_xp_multiplier", 1.0)).doubleValue());
		// Aptitude multiplier (M3-1): effective grade = max(species floor,
		// recorded). Runs last of the built-ins. Reads speciesId from the
		// award's own data model — applies on data-only paths too and keeps
		// the modifier side-effect-free (no lazy attachment load).
		registerModifier(LifepathMod.id("aptitude_multiplier"), (ctx, amount) ->
				amount * AptitudeTable.xpMultiplier(SkillService.effectiveAptitude(
						ctx.speciesId(), ctx.skillId(), ctx.progress())));
		// Specialization multiplier (M3-2): spec xp_modifiers[skillId], read
		// at award time off the data model — reload-safe.
		registerModifier(LifepathMod.id("specialization_multiplier"), (ctx, amount) ->
				amount * com.dwurdy.lifepath.specialization.SpecializationService
						.xpModifierFor(ctx.specializationId(), ctx.skillId()));
		// Diminishing returns (M3-4): runs LAST so the spam discount applies to
		// the fully-multiplied amount; records the action signature itself.
		registerModifier(DiminishingReturns.MODIFIER_ID, DiminishingReturns::apply);
	}

	/** {@code boost} at level 0, falling evenly to 1 at level {@code until}. */
	static double earlyLevelBoost(int level, double boost, int until) {
		if (level >= until) {
			return 1.0;
		}
		return 1.0 + (boost - 1.0) * (until - Math.max(0, level)) / until;
	}

	/** Appends {@code modifier} to the pipeline; later registrations run later. */
	public static void registerModifier(ResourceLocation id, XpModifier modifier) {
		if (MODIFIERS.putIfAbsent(id, modifier) != null) {
			LifepathMod.LOGGER.warn("duplicate xp modifier id '{}' — keeping the first", id);
		}
	}

	/** Ordered pipeline ids — the "modifiers in effect" list for {@code debug character}. */
	public static List<ResourceLocation> modifierIds() {
		return List.copyOf(MODIFIERS.keySet());
	}

	/**
	 * Awards XP to {@code player}. Returns the {@link XpResult}; {@code applied}
	 * is false when validation rejected the award (no mutation happened).
	 */
	public static XpResult awardXp(ServerPlayer player, ResourceLocation skillId,
			double amount, ActivityEvent source) {
		// Validate BEFORE touching the cache — a rejected award must not
		// lazy-load (and leak) a character entry.
		SkillDefinition def = SkillService.definition(skillId).orElse(null);
		if (def == null || SkillService.disabled(skillId)
				|| !Double.isFinite(amount) || amount <= 0) {
			return new XpResult(0, 0, 0, 0, 0, false);
		}
		PlayerCharacterData data = CharacterManager.getCharacter(player);
		XpResult result = awardXpCore(data, skillId, amount, source, player);
		if (result.applied()) {
			CharacterManager.changed(player);
			if (result.levelsGained() > 0) {
				SkillEvents.LEVEL_UP.invoker().onLevelUp(player, skillId,
						result.oldLevel(), result.newLevel(), source);
			}
		}
		return result;
	}

	/**
	 * Data-path award for engine services (ability actions, admin tooling)
	 * that operate on a character model directly. Mutates {@code data};
	 * callers mark dirty/sync when a player is attached.
	 */
	public static XpResult awardXp(PlayerCharacterData data, ResourceLocation skillId,
			double amount, ActivityEvent source) {
		return awardXpCore(data, skillId, amount, source, null);
	}

	/** Data-only award path used by {@link #awardXp} and unit tests (no player). */
	static XpResult awardXpCore(PlayerCharacterData data, ResourceLocation skillId,
			double amount, ActivityEvent source) {
		return awardXpCore(data, skillId, amount, source, null);
	}

	private static XpResult awardXpCore(PlayerCharacterData data, ResourceLocation skillId,
			double amount, ActivityEvent source, @Nullable ServerPlayer player) {
		SkillDefinition def = SkillService.definition(skillId).orElse(null);
		SkillProgress existing = SkillService.progress(data, skillId);
		if (def == null || SkillService.disabled(skillId)
				|| !Double.isFinite(amount) || amount <= 0) {
			// Rejected: still report real current values when progress exists.
			return existing == null
					? new XpResult(0, 0, 0, 0, 0, false)
					: new XpResult(0, existing.level(), existing.level(),
							existing.xp(), existing.xp(), false);
		}
		// Lazy decay (M3-3): charge the elapsed window for THIS skill before
		// the award stamps a fresh meaningful-use timestamp.
		SkillDecayService.applyLazy(data, skillId, System.currentTimeMillis());
		SkillProgress current = SkillService.ensureProgress(data, skillId);
		if (current == null) {
			return new XpResult(0, 0, 0, 0, 0, false);
		}
		long now = System.currentTimeMillis();
		boolean atCap = current.level() >= def.maxLevel();
		XpModifier.XpContext ctx = new XpModifier.XpContext(player, skillId, current,
				source, data.speciesId(), data.specializationId(), data);
		double modified = amount;
		for (Map.Entry<ResourceLocation, XpModifier> entry : MODIFIERS.entrySet()) {
			try {
				double out = entry.getValue().apply(ctx, modified);
				if (Double.isNaN(out)) {
					modified = 0;
					break;
				}
				// +Inf clamps to MAX_VALUE rather than wiping the award; <=0 suppresses.
				modified = out == Double.POSITIVE_INFINITY ? Double.MAX_VALUE
						: out == Double.NEGATIVE_INFINITY ? 0.0 : Math.max(0.0, out);
			} catch (Exception e) {
				// A throwing modifier is a bug, not a service failure: identity + ERROR.
				LifepathMod.LOGGER.error("xp modifier {} threw; treating as identity",
						entry.getKey(), e);
			}
		}
		double sum = current.xp() + Math.max(0.0, modified);
		// Saturate: an overflowing sum is "maxed out", never a wrapped/NaN wipe.
		double newXp = Double.isFinite(sum) ? Math.max(0.0, sum) : Double.MAX_VALUE;
		if (atCap) {
			// At cap no level can change, but with the max-level XP buffer the
			// award still banks: surplus XP is what SkillDecayService spends
			// before the level drops. Buffer disabled = the historical
			// behaviour — no XP accrues, the award only refreshes meaningful use.
			double banked = SkillDecayService.maxLevelXpBuffer() ? newXp : current.xp();
			data.setSkillProgress(skillId, SkillService.clamped(
					new SkillProgress(banked, current.level(), current.highestLevel(),
							current.protectedFloor(), current.aptitude(), now,
							Math.max(now, current.lastDecayCheckpoint())), def.maxLevel()));
			return new XpResult(0, current.level(), current.level(),
					current.xp(), banked, true);
		}
		int newLevel = Math.min(def.maxLevel(), LevelCurves.levelForSkill(def, newXp));
		SkillProgress next = SkillService.clamped(
				new SkillProgress(newXp, newLevel, Math.max(current.highestLevel(), newLevel),
						current.protectedFloor(), current.aptitude(), now,
						Math.max(now, current.lastDecayCheckpoint())), def.maxLevel());
		data.setSkillProgress(skillId, next);
		return new XpResult(Math.max(0, newLevel - current.level()), current.level(),
				newLevel, current.xp(), next.xp(), true);
	}

	/** Admin/setter path: absolute XP, clamped, level recomputed. Fires LEVEL_UP on increase. */
	public static XpResult setXp(ServerPlayer player, ResourceLocation skillId,
			double xp, ActivityEvent source) {
		PlayerCharacterData data = CharacterManager.getCharacter(player);
		XpResult result = setXpCore(data, skillId, xp);
		if (result.applied()) {
			CharacterManager.changed(player);
			if (result.levelsGained() > 0) {
				SkillEvents.LEVEL_UP.invoker().onLevelUp(player, skillId,
						result.oldLevel(), result.newLevel(), source);
			}
		}
		return result;
	}

	/** Data-only {@link #setXp} core — no dirty marking, sync, or event fire. */
	static XpResult setXpCore(PlayerCharacterData data, ResourceLocation skillId, double xp) {
		SkillDefinition def = SkillService.definition(skillId).orElse(null);
		if (def == null || !Double.isFinite(xp) || xp < 0) {
			return new XpResult(0, 0, 0, 0, 0, false);
		}
		SkillProgress current = SkillService.ensureProgress(data, skillId);
		if (current == null) {
			return new XpResult(0, 0, 0, 0, 0, false);
		}
		int newLevel = Math.min(def.maxLevel(), LevelCurves.levelForSkill(def, xp));
		SkillProgress next = SkillService.clamped(
				new SkillProgress(xp, newLevel, Math.max(current.highestLevel(), newLevel),
						current.protectedFloor(), current.aptitude(), System.currentTimeMillis(),
						Math.max(System.currentTimeMillis(), current.lastDecayCheckpoint())),
				def.maxLevel());
		data.setSkillProgress(skillId, next);
		return new XpResult(Math.max(0, newLevel - current.level()), current.level(),
				newLevel, current.xp(), xp, true);
	}

	/**
	 * Adds exactly {@code amount} XP: no multiplier and no diminishing returns
	 * change it. For rewards whose size the player was promised.
	 */
	public static XpResult addExactXp(ServerPlayer player, ResourceLocation skillId,
			double amount, ActivityEvent source) {
		PlayerCharacterData data = CharacterManager.getCharacter(player);
		SkillDecayService.applyLazy(data, skillId, System.currentTimeMillis());
		return setXp(player, skillId, plusXp(data, skillId, amount), source);
	}

	/**
	 * Raises the level by {@code levels}, at most to the highest one. XP already
	 * collected towards the next level is kept.
	 */
	public static XpResult addLevels(ServerPlayer player, ResourceLocation skillId,
			int levels, ActivityEvent source) {
		PlayerCharacterData data = CharacterManager.getCharacter(player);
		SkillDecayService.applyLazy(data, skillId, System.currentTimeMillis());
		return setXp(player, skillId, plusLevels(data, skillId, levels), source);
	}

	/** The XP total after adding {@code amount}; NaN, which {@link #setXp} refuses, for a bad amount. */
	static double plusXp(PlayerCharacterData data, ResourceLocation skillId, double amount) {
		SkillProgress progress = SkillService.progress(data, skillId);
		return Double.isFinite(amount) && amount > 0
				? (progress == null ? 0 : progress.xp()) + amount : Double.NaN;
	}

	/** The XP total {@code levels} further up; NaN, which {@link #setXp} refuses, when there is no way up. */
	static double plusLevels(PlayerCharacterData data, ResourceLocation skillId, int levels) {
		SkillDefinition def = SkillService.definition(skillId).orElse(null);
		int level = getLevel(data, skillId);
		if (def == null || levels <= 0 || level >= def.maxLevel()) {
			return Double.NaN;
		}
		ResourceLocation curve = def.levelCurve().orElse(LevelCurves.DEFAULT_ID);
		double reached = LevelCurves.xpForLevel(curve, level);
		double target = LevelCurves.xpForLevel(curve,
				(int) Math.min(def.maxLevel(), (long) level + levels));
		SkillProgress progress = SkillService.progress(data, skillId);
		double kept = progress == null ? 0 : Math.max(0, progress.xp() - reached);
		return target + kept;
	}

	/** Admin/setter path: absolute level (clamped); XP snaps to the level's threshold. */
	public static XpResult setLevel(ServerPlayer player, ResourceLocation skillId,
			int level, ActivityEvent source) {
		PlayerCharacterData data = CharacterManager.getCharacter(player);
		XpResult result = setLevelCore(data, skillId, level);
		if (result.applied()) {
			CharacterManager.changed(player);
			if (result.levelsGained() > 0) {
				SkillEvents.LEVEL_UP.invoker().onLevelUp(player, skillId,
						result.oldLevel(), result.newLevel(), source);
			}
		}
		return result;
	}

	/** Data-only {@link #setLevel} core — no dirty marking, sync, or event fire. */
	static XpResult setLevelCore(PlayerCharacterData data, ResourceLocation skillId, int level) {
		SkillDefinition def = SkillService.definition(skillId).orElse(null);
		if (def == null || level < 0) {
			return new XpResult(0, 0, 0, 0, 0, false);
		}
		double xp = LevelCurves.xpForLevel(def.levelCurve().orElse(LevelCurves.DEFAULT_ID),
				Math.min(level, def.maxLevel()));
		return setXpCore(data, skillId, xp);
	}

	public static int getLevel(PlayerCharacterData data, ResourceLocation skillId) {
		SkillProgress p = SkillService.progress(data, skillId);
		return p == null ? 0 : p.level();
	}

	@Nullable
	public static SkillProgress getProgress(PlayerCharacterData data, ResourceLocation skillId) {
		return SkillService.progress(data, skillId);
	}

	/** Test hook: resets modifier pipeline + init flag. Not for production use. */
	static void resetForTests() {
		MODIFIERS.clear();
		initialized = false;
	}
}
