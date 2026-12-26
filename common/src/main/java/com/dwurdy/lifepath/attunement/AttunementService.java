package com.dwurdy.lifepath.attunement;

import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.character.PlayerCharacterData;
import com.dwurdy.lifepath.config.ContentToggles;
import com.dwurdy.lifepath.content.AttunementDefinition;
import com.dwurdy.lifepath.event.ActivityEvent;
import com.dwurdy.lifepath.registry.LifepathContent;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Runtime service for attunements (M9-2) — flat acquired affinities. Owns
 * all mutation of {@code PlayerCharacterData.attunements()} plus the
 * gameplay seams that evaluate acquisition/removal rules:
 * <ul>
 *   <li>{@link #onUseItem} — {@code type:item} acquisition (ritual
 *       right-click) and {@code type:item} removal.
 *   <li>{@link #onDamaged} — {@code type:damage} rules (matches the damage
 *       source type, e.g. a lightning strike with no attacker) and
 *       {@code type:attack} rules (matches the attacker entity).
 *   <li>{@link #onActivity} — {@code type:event} rules roll {@code chance}
 *       per matching activity event.
 * </ul>
 *
 * <p>Fail-closed throughout: unknown attunement ids, missing rules, or
 * absent content are no-ops — never throw for data problems.
 */
public final class AttunementService {
	private AttunementService() {
	}

	/** The definition of an attunement in effect: null when unknown or switched off. */
	private static @Nullable AttunementDefinition definition(ResourceLocation attunementId) {
		return ContentToggles.disabled(ContentToggles.Kind.ATTUNEMENT, attunementId) ? null
				: LifepathContent.attunements().get(attunementId);
	}

	/** Grants the attunement. Idempotent; false on unknown id or already held. */
	public static boolean attune(PlayerCharacterData data, @Nullable ServerPlayer player,
			ResourceLocation attunementId) {
		if (definition(attunementId) == null
				|| data.attunements().contains(attunementId)) {
			return false;
		}
		data.addId(PlayerCharacterData.ListKind.ATTUNEMENTS, attunementId);
		mark(player);
		return true;
	}

	/** Removes the attunement. False on unknown id or not held. */
	public static boolean unattune(PlayerCharacterData data, @Nullable ServerPlayer player,
			ResourceLocation attunementId) {
		if (LifepathContent.attunements().get(attunementId) == null
				|| !data.attunements().contains(attunementId)) {
			return false;
		}
		data.removeId(PlayerCharacterData.ListKind.ATTUNEMENTS, attunementId);
		mark(player);
		return true;
	}

	/** Every ability id the held attunements grant. */
	public static List<ResourceLocation> activeAbilities(PlayerCharacterData data) {
		List<ResourceLocation> out = new java.util.ArrayList<>();
		for (ResourceLocation id : data.attunements()) {
			AttunementDefinition def = definition(id);
			if (def != null) { // unloaded content — held id survives a reload
				out.addAll(def.abilities());
			}
		}
		return out;
	}

	/**
	 * {@code type:item} rules on a used (right-clicked) stack: removal first
	 * for held attunements, then acquisition for un-held ones. {@code
	 * consume} decrements the stack on a successful acquisition only.
	 */
	public static void onUseItem(ServerPlayer player, ItemStack stack,
			long nowMs) {
		PlayerCharacterData data = CharacterManager.getCharacter(player);
		if (data == null || stack.isEmpty()) {
			return;
		}
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		for (ResourceLocation id : List.copyOf(data.attunements())) {
			AttunementDefinition def = definition(id);
			if (def != null && def.removal().stream().anyMatch(r ->
					"item".equals(r.type()) && r.item().map(itemId::equals).orElse(false))) {
				unattune(data, player, id);
			}
		}
		for (AttunementDefinition def : LifepathContent.attunements().all().values()) {
			if (data.attunements().contains(def.id()) || definition(def.id()) == null) {
				continue;
			}
			for (AttunementDefinition.AcquisitionRule rule : def.acquisition()) {
				if (!"item".equals(rule.type())
						|| !rule.item().map(itemId::equals).orElse(false)) {
					continue;
				}
				if (attune(data, player, def.id()) && rule.consume()) {
					stack.shrink(1);
				}
				break;
			}
		}
	}

	/**
	 * Damage-source rules: {@code type:damage} matches the source type (id or
	 * {@code #tag} — covers attacker-less sources like lightning), then
	 * {@code type:attack} matches a living attacker's entity id/tag.
	 */
	public static void onDamaged(ServerPlayer victim, DamageSource source,
			RandomSource random, long nowMs) {
		PlayerCharacterData data = CharacterManager.getCharacter(victim);
		if (data == null) {
			return;
		}
		Entity attacker = source.getEntity();
		for (AttunementDefinition def : LifepathContent.attunements().all().values()) {
			if (data.attunements().contains(def.id()) || definition(def.id()) == null) {
				continue;
			}
			for (AttunementDefinition.AcquisitionRule rule : def.acquisition()) {
				boolean hit = switch (rule.type()) {
					case "damage" -> rule.damageType().isPresent()
							&& damageMatches(source, rule.damageType().get());
					case "attack" -> rule.entity().isPresent()
							&& attacker instanceof LivingEntity
							&& entityMatches(attacker, rule.entity().get());
					default -> false;
				};
				if (hit && random.nextDouble() < rule.chance()) {
					attune(data, victim, def.id());
					break;
				}
			}
		}
	}

	/** {@code type:event} rules — each matching activity event rolls chance. */
	public static void onActivity(PlayerCharacterData data, @Nullable ServerPlayer player,
			ActivityEvent event, long nowMs) {
		for (AttunementDefinition def : LifepathContent.attunements().all().values()) {
			if (data.attunements().contains(def.id()) || definition(def.id()) == null) {
				continue;
			}
			for (AttunementDefinition.AcquisitionRule rule : def.acquisition()) {
				if ("event".equals(rule.type())
						&& rule.event().map(event.type()::equals).orElse(false)) {
					RandomSource random = player != null ? player.level().getRandom()
							: RandomSource.create();
					if (random.nextDouble() < rule.chance()) {
						attune(data, player, def.id());
					}
					break;
				}
			}
		}
	}

	private static boolean damageMatches(DamageSource source, String idOrTag) {
		if (idOrTag.startsWith("#")) {
			ResourceLocation tagId = ResourceLocation.tryParse(idOrTag.substring(1));
			return tagId != null && source.is(
					TagKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, tagId));
		}
		ResourceLocation id = ResourceLocation.tryParse(idOrTag);
		return id != null && source.typeHolder().is(id);
	}

	private static boolean entityMatches(Entity entity, String idOrTag) {
		if (idOrTag.startsWith("#")) {
			ResourceLocation tagId = ResourceLocation.tryParse(idOrTag.substring(1));
			return tagId != null && entity.getType().builtInRegistryHolder()
					.is(TagKey.create(BuiltInRegistries.ENTITY_TYPE.key(), tagId));
		}
		ResourceLocation id = ResourceLocation.tryParse(idOrTag);
		return id != null && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(id);
	}

	private static void mark(@Nullable ServerPlayer player) {
		if (player != null) {
			CharacterManager.changed(player);
		}
	}
}
