package com.dwurdy.lifepath;

import com.dwurdy.lifepath.character.CharacterAttachments;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.command.CharacterCommands;
import com.dwurdy.lifepath.command.ConfigCommands;
import com.dwurdy.lifepath.command.LifepathCommands;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.config.LiveSettings;
import com.dwurdy.lifepath.network.LifepathNetworking;
import com.dwurdy.lifepath.network.s2c.CharacterSyncPayload;
import com.dwurdy.lifepath.producer.VanillaGameplayProducers;
import com.dwurdy.lifepath.registry.LifepathContent;
import com.dwurdy.lifepath.registry.RegistryBootstrap;
import com.dwurdy.lifepath.reload.ReloadManager;
import com.dwurdy.lifepath.skill.SkillDecayService;
import com.dwurdy.lifepath.skill.SkillGates;
import com.dwurdy.lifepath.skill.SkillXpService;
import com.dwurdy.lifepath.skill.XpSourceRouter;

import com.dwurdy.lifepath.platform.Platform;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LifepathMod {
	public static final String MOD_ID = "lifepath";

	private LifepathMod() {
	}

	/**
	 * Schema version of persisted Lifepath character data. Bump whenever the
	 * serialized shape changes; M1 migration code reads this to upgrade old saves.
	 */
	/** v2: conditions become a condition-id → stage-state map (M9-1).
	 *  v3: optional {@code morph} state record added (morph feature M-1). */
	public static final int DATA_VERSION = 3;

	/**
	 * Single engine logger (name {@code Lifepath}). Conventions: INFO for
	 * lifecycle events, WARN for recoverable problems, ERROR for failures.
	 * Never use {@code System.out}.
	 */
	public static final Logger LOGGER = LoggerFactory.getLogger("Lifepath");

	/// Bootstrap. Called by the loader entrypoint after Platform.init.
	public static void init() {
		LOGGER.info("Lifepath initializing (version {}, data version {})", modVersion(), DATA_VERSION);

		LifepathSettings.define();

		ReloadManager.register(id("engine_config"), LifepathConfig::reload);
		ReloadManager.init();
		LifepathConfig.loadAll();

		LifepathCommands.init();
		ConfigCommands.init();
		CharacterCommands.init();
		com.dwurdy.lifepath.command.SpecializationCommands.init();
		com.dwurdy.lifepath.command.SpeciesCommands.init();
		com.dwurdy.lifepath.command.MorphCommands.init();
		com.dwurdy.lifepath.command.DebugCommands.init();
		com.dwurdy.lifepath.command.ConditionCommands.init();
		com.dwurdy.lifepath.command.AttunementCommands.init();
		com.dwurdy.lifepath.command.UnlockCommands.init();
		com.dwurdy.lifepath.encumbrance.EncumbranceService.init();

		RegistryBootstrap.register(id("character_attachments"), CharacterAttachments::init);
		RegistryBootstrap.bootstrap();

		LifepathContent.init();
		LifepathNetworking.registerS2C(CharacterSyncPayload.ID, CharacterSyncPayload.PACKET_CODEC);
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload.ID,
				com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload.PACKET_CODEC);
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.SkillsSummaryPayload.ID,
				com.dwurdy.lifepath.network.s2c.SkillsSummaryPayload.PACKET_CODEC);
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.HighlightEntitiesPayload.ID,
				com.dwurdy.lifepath.network.s2c.HighlightEntitiesPayload.PACKET_CODEC);
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.CooldownUpdatePayload.ID,
				com.dwurdy.lifepath.network.s2c.CooldownUpdatePayload.PACKET_CODEC);
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.ResourceUpdatePayload.ID,
				com.dwurdy.lifepath.network.s2c.ResourceUpdatePayload.PACKET_CODEC);
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.GateSyncPayload.ID,
				com.dwurdy.lifepath.network.s2c.GateSyncPayload.PACKET_CODEC);
		CharacterManager.init();
		SkillGates.init();
		LiveSettings.init();
		SkillXpService.init();
		SkillDecayService.init();
		com.dwurdy.lifepath.skill.SkillMilestoneService.init();
		// Payload type must register before AbilityEngine.init() installs its
		// receiver (onC2S rejects unregistered types).
		LifepathNetworking.registerC2S(
				com.dwurdy.lifepath.network.c2s.ActivateAbilityPayload.ID,
				com.dwurdy.lifepath.network.c2s.ActivateAbilityPayload.PACKET_CODEC);
		com.dwurdy.lifepath.ability.AbilityEngine.init();
		// M-3 (morph): join/respawn re-apply of the active form's stat profile —
		// registered after CharacterManager so the character cache is warm.
		com.dwurdy.lifepath.morph.MorphService.init();
		com.dwurdy.lifepath.species.SpeciesScaleService.init();
		com.dwurdy.lifepath.resource.ResourceService.init();
		com.dwurdy.lifepath.feedback.FeedbackService.init();
		// M14: GUI-first identity onboarding — per-player selection catalog +
		// server-validated select requests. Types register before the service
		// installs receivers (onC2S rejects unregistered types), and the
		// service inits after CharacterManager so its join listener runs with
		// the character cache already populated.
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.SelectionCatalogPayload.ID,
				com.dwurdy.lifepath.network.s2c.SelectionCatalogPayload.PACKET_CODEC);
		LifepathNetworking.registerC2S(
				com.dwurdy.lifepath.network.c2s.RequestSelectionCatalogPayload.ID,
				com.dwurdy.lifepath.network.c2s.RequestSelectionCatalogPayload.PACKET_CODEC);
		LifepathNetworking.registerC2S(
				com.dwurdy.lifepath.network.c2s.SelectSpeciesPayload.ID,
				com.dwurdy.lifepath.network.c2s.SelectSpeciesPayload.PACKET_CODEC);
		LifepathNetworking.registerC2S(
				com.dwurdy.lifepath.network.c2s.SelectSpecializationPayload.ID,
				com.dwurdy.lifepath.network.c2s.SelectSpecializationPayload.PACKET_CODEC);
		// M-2: the form pick rides the same GUI request path as species/spec.
		LifepathNetworking.registerC2S(
				com.dwurdy.lifepath.network.c2s.SelectMorphFormPayload.ID,
				com.dwurdy.lifepath.network.c2s.SelectMorphFormPayload.PACKET_CODEC);
		com.dwurdy.lifepath.selection.SelectionService.init();
		LifepathNetworking.registerS2C(
				com.dwurdy.lifepath.network.s2c.FeedbackPayload.ID,
				com.dwurdy.lifepath.network.s2c.FeedbackPayload.PACKET_CODEC);
		XpSourceRouter.init();
		VanillaGameplayProducers.init();
		// M7-1: adapters arrive via the lifepath:adapter entrypoint seam —
		// core never names an external mod (grep-clean compat boundary).
		com.dwurdy.lifepath.compat.ExternalAdapterRegistry.init();
		// SpellEngine SPELL_CAST → performance activity; reflective bridge,
		// inert when spell_engine is absent (RPG-series bard casts).
		com.dwurdy.lifepath.compat.spellengine.SpellEngineCastBridge.init();
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	public static String modVersion() {
		return Platform.get().modVersion(MOD_ID).orElse("dev");
	}
}
