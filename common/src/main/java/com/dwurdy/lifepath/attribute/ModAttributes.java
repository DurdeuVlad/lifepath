package com.dwurdy.lifepath.attribute;

import com.dwurdy.lifepath.platform.Platform;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Player attributes that vanilla gained in 1.20.5 and 1.21, which many
 * Lifepath perks use. Each constant is read by the mixin named in its
 * comment. Datapacks keep the 1.21 ids ({@code minecraft:generic.gravity});
 * {@link #find} maps them to the attribute that does the job here: the
 * loader's own one where it has it (Forge: gravity and reach), else ours.
 *
 * <p>Vanilla's attribute defaults are built before mods register anything, so
 * this class must not touch registries or Lifepath's own state when it loads.
 */
public final class ModAttributes {
	private static final Map<String, Attribute> BY_VANILLA_PATH = new LinkedHashMap<>();

	/** {@code ProtectionEnchantmentMixin}: how long the player burns. */
	public static final Attribute BURNING_TIME =
			add("generic.burning_time", 1.0, 0.0, 1024.0);
	/** {@code ProtectionEnchantmentMixin}: 1 = explosions do not push. */
	public static final Attribute EXPLOSION_KNOCKBACK_RESISTANCE =
			add("generic.explosion_knockback_resistance", 0.0, 0.0, 1.0);
	/** {@code LivingAttributesMixin}. */
	public static final Attribute FALL_DAMAGE_MULTIPLIER =
			add("generic.fall_damage_multiplier", 1.0, 0.0, 100.0);
	/** {@code LivingAttributesMixin}: blocks fallen before damage starts. */
	public static final Attribute SAFE_FALL_DISTANCE =
			add("generic.safe_fall_distance", 3.0, -1024.0, 1024.0);
	/** {@code LivingAttributesMixin}: 1 = soul sand and honey do not slow. */
	public static final Attribute MOVEMENT_EFFICIENCY =
			add("generic.movement_efficiency", 0.0, 0.0, 1.0);
	/** {@code LivingAttributesMixin}: higher = breath lasts longer. */
	public static final Attribute OXYGEN_BONUS =
			add("generic.oxygen_bonus", 0.0, 0.0, 1024.0);
	/** {@code LivingAttributesMixin}. */
	public static final Attribute STEP_HEIGHT =
			add("generic.step_height", 0.6, 0.0, 10.0);
	/** {@code LivingAttributesMixin}: 1 = as fast in water as Depth Strider III. */
	public static final Attribute WATER_MOVEMENT_EFFICIENCY =
			add("generic.water_movement_efficiency", 0.0, 0.0, 1.0);
	/** {@code PlayerMorphDimensionsMixin}: size of the player's body. */
	public static final Attribute SCALE =
			add("generic.scale", 1.0, 0.0625, 16.0);
	/** {@link #miningFactor}. */
	public static final Attribute BLOCK_BREAK_SPEED =
			add("player.block_break_speed", 1.0, 0.0, 1024.0);
	/** {@link #miningFactor}. */
	public static final Attribute MINING_EFFICIENCY =
			add("player.mining_efficiency", 0.0, 0.0, 1024.0);
	/** {@link #miningFactor}. */
	public static final Attribute SUBMERGED_MINING_SPEED =
			add("player.submerged_mining_speed", 0.2, 0.0, 20.0);
	/** {@code EnchantmentHelperMixin}. */
	public static final Attribute SNEAKING_SPEED =
			add("player.sneaking_speed", 0.3, 0.0, 1.0);
	/** {@code EnchantmentHelperMixin}. */
	public static final Attribute SWEEPING_DAMAGE_RATIO =
			add("player.sweeping_damage_ratio", 0.0, 0.0, 1.0);
	/** Fabric's {@code GravityMixin}; Forge has its own. */
	public static final Attribute GRAVITY =
			add("generic.gravity", 0.08, -1.0, 1.0);
	/** Fabric's reach mixins; Forge has its own. */
	public static final Attribute BLOCK_INTERACTION_RANGE =
			add("player.block_interaction_range", 4.5, 0.0, 64.0);
	/** Fabric's reach mixins; Forge has its own. */
	public static final Attribute ENTITY_INTERACTION_RANGE =
			add("player.entity_interaction_range", 3.0, 0.0, 64.0);

	private ModAttributes() {
	}

	private static Attribute add(String path, double base, double min, double max) {
		// Mining, sneaking, stepping and reach are all predicted by the client.
		Attribute attribute = new RangedAttribute("attribute.name.lifepath." + path,
				base, min, max).setSyncable(true);
		BY_VANILLA_PATH.put(path, attribute);
		return attribute;
	}

	/** Every attribute by the path to register it under in {@code lifepath}. */
	public static Map<String, Attribute> all() {
		return java.util.Collections.unmodifiableMap(BY_VANILLA_PATH);
	}

	/** Gives players all of them ({@code PlayerAttributesMixin}). */
	public static void addTo(AttributeSupplier.Builder player) {
		BY_VANILLA_PATH.values().forEach(player::add);
	}

	/** The attribute a datapack id means on 1.20.1, or null if there is none. */
	@Nullable
	public static Attribute find(ResourceLocation id) {
		Attribute registered = BuiltInRegistries.ATTRIBUTE.getOptional(id).orElse(null);
		if (registered != null || !id.getNamespace().equals("minecraft")) {
			return registered;
		}
		Attribute fromLoader = Platform.isInitialized()
				? Platform.get().loaderAttribute(id) : null;
		return fromLoader != null ? fromLoader : BY_VANILLA_PATH.get(id.getPath());
	}

	/**
	 * The attribute's value, or {@code absent} for an entity without it. Also
	 * safe inside the entity constructor, where the attribute map is not there
	 * yet.
	 */
	public static double value(LivingEntity entity, Attribute attribute, double absent) {
		var attributes = entity.getAttributes();
		if (attributes == null) {
			return absent;
		}
		AttributeInstance instance = attributes.getInstance(attribute);
		return instance == null ? absent : instance.getValue();
	}

	/**
	 * What the three mining attributes multiply vanilla's finished mining
	 * speed by. {@code tool} is the held item's own speed for the block and
	 * {@code efficiency} its Efficiency level; the efficiency attribute adds
	 * to those two, the others multiply.
	 */
	public static float miningFactor(LivingEntity player, float tool, int efficiency,
			boolean eyesInWater) {
		double factor = value(player, BLOCK_BREAK_SPEED, 1.0);
		if (tool > 1.0f) {
			double vanilla = tool + (efficiency > 0 ? efficiency * efficiency + 1 : 0);
			factor *= (vanilla + value(player, MINING_EFFICIENCY, 0.0)) / vanilla;
		}
		if (eyesInWater) {
			factor *= value(player, SUBMERGED_MINING_SPEED, 0.2) / 0.2;
		}
		return (float) factor;
	}

	/** {@link #miningFactor(LivingEntity, float, int, boolean)} for the held item. */
	public static float miningFactor(Player player, BlockState state) {
		// Aqua Affinity already lifts the whole underwater penalty.
		boolean slowedByWater = player.isEyeInFluid(FluidTags.WATER)
				&& !EnchantmentHelper.hasAquaAffinity(player);
		return miningFactor(player, player.getInventory().getDestroySpeed(state),
				EnchantmentHelper.getBlockEfficiency(player), slowedByWater);
	}

	/** 1.20.1 tells modifiers apart by UUID: always the same one per id. */
	public static UUID modifierUuid(ResourceLocation id) {
		return UUID.nameUUIDFromBytes(id.toString().getBytes(StandardCharsets.UTF_8));
	}

	/** A modifier named after {@code id}, as 1.21 identifies them. */
	public static AttributeModifier modifier(ResourceLocation id, double amount,
			AttributeModifier.Operation operation) {
		return new AttributeModifier(modifierUuid(id), id.toString(), amount, operation);
	}
}
