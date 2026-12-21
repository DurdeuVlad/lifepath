package com.dwurdy.lifepath.producer;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.event.ActivityDispatcher;
import com.dwurdy.lifepath.event.ActivityEvent;
import com.dwurdy.lifepath.event.ActivityTypes;
import com.dwurdy.lifepath.platform.Platform;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plain-Minecraft sources for the four people skills, so they can be trained
 * in any pack. Before this only First Aid, BioForge, Immersive Melodies and
 * Spell Engine fed them, and without those mods the skills stayed at zero.
 *
 * <ul>
 *   <li><b>Music</b>: note blocks, jukebox discs, goat horns.</li>
 *   <li><b>Performance</b>: fireworks set off from the ground, and playing a
 *       disc or a horn with an audience (another player or a villager).</li>
 *   <li><b>Diagnosis</b>: studying a creature through a spyglass.</li>
 *   <li><b>Treatment</b>: healing a pet or golem by hand, curing a zombie
 *       villager, and throwing healing potions on the wounded.</li>
 * </ul>
 *
 * Amounts are data ({@code xp_source/*.json}), and diminishing returns apply
 * per note block, disc or creature type like everywhere else.
 */
public final class VanillaCareProducers {
	private VanillaCareProducers() {
	}

	private static final double AUDIENCE_RADIUS = 16.0;
	private static final double SPYGLASS_RANGE = 64.0;
	private static final ResourceLocation CURED = LifepathMod.id("cured");
	private static final ResourceLocation HEALED = LifepathMod.id("healed");

	static void init() {
		Platform.get().onUseBlock((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer sp && !isAutomation(sp)) {
				onUseBlock(sp, level.getBlockState(hit.getBlockPos()), sp.getItemInHand(hand));
			}
			return InteractionResult.PASS;
		});
		Platform.get().onUseItem((player, level, hand) -> {
			ItemStack held = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp && !isAutomation(sp)
					&& !sp.getCooldowns().isOnCooldown(held.getItem())) {
				onUseItem(sp, held);
			}
			return InteractionResultHolder.pass(held);
		});
	}

	private static void onUseBlock(ServerPlayer player, BlockState state, ItemStack held) {
		if (held.getItem() instanceof FireworkRocketItem) {
			if (!player.isFallFlying()) {
				emit(player, ActivityTypes.PERFORMANCE, id(held), Set.of());
			}
			return;
		}
		if (player.isSecondaryUseActive()) {
			return; // sneaking places a block instead of using this one
		}
		if (state.is(net.minecraft.world.level.block.Blocks.NOTE_BLOCK)) {
			emit(player, ActivityTypes.MUSIC,
					BuiltInRegistries.BLOCK.getKey(state.getBlock()), Set.of());
		} else if (state.getBlock() instanceof JukeboxBlock
				&& !state.getValue(JukeboxBlock.HAS_RECORD)
				&& held.has(DataComponents.JUKEBOX_PLAYABLE)) {
			playTune(player, held);
		}
	}

	private static void onUseItem(ServerPlayer player, ItemStack held) {
		if (held.has(DataComponents.INSTRUMENT)) {
			playTune(player, held);
		} else if (held.is(Items.SPYGLASS)) {
			LivingEntity subject = lookedAt(player);
			if (subject != null) {
				emit(player, ActivityTypes.DIAGNOSIS, typeId(subject), typeTags(subject));
			}
		}
	}

	private static void playTune(ServerPlayer player, ItemStack held) {
		emit(player, ActivityTypes.MUSIC, id(held), Set.of());
		AABB room = player.getBoundingBox().inflate(AUDIENCE_RADIUS);
		boolean audience = !player.level().getEntitiesOfClass(LivingEntity.class, room,
				e -> e != player && e.isAlive()
						&& (e instanceof Player p && !p.isSpectator()
								|| e instanceof AbstractVillager)).isEmpty();
		if (audience) {
			emit(player, ActivityTypes.PERFORMANCE, id(held), Set.of());
		}
	}

	private static LivingEntity lookedAt(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 reach = player.getViewVector(1.0f).scale(SPYGLASS_RANGE);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach),
				player.getBoundingBox().expandTowards(reach).inflate(1.0),
				e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
						&& !e.isInvisible(),
				SPYGLASS_RANGE * SPYGLASS_RANGE);
		return hit != null && hit.getEntity() instanceof LivingEntity living
				&& player.hasLineOfSight(living) ? living : null;
	}

	/**
	 * After a hand interaction ({@code mixin.PlayerCareMixin}): the act was
	 * care if the patient has more health than before, or began curing.
	 */
	public static void onInteracted(ServerPlayer player, Entity target,
			float healthBefore, boolean curingBefore) {
		if (isAutomation(player) || !(target instanceof LivingEntity patient)) {
			return;
		}
		if (isCuring(target) && !curingBefore) {
			emit(player, ActivityTypes.TREATMENT, typeId(patient), Set.of(CURED));
		} else if (patient.isAlive() && patient.getHealth() > healthBefore) {
			emit(player, ActivityTypes.TREATMENT, typeId(patient), Set.of(HEALED));
		}
	}

	public static boolean isCuring(Entity entity) {
		return entity instanceof ZombieVillager zombie && zombie.isConverting();
	}

	/** Splash potion impact ({@code mixin.ThrownPotionCareMixin}), before effects land. */
	public static void onSplash(ServerPlayer thrower, Entity potion,
			Iterable<MobEffectInstance> effects) {
		if (isAutomation(thrower)) {
			return;
		}
		boolean healing = false;
		for (MobEffectInstance effect : effects) {
			healing |= effect.is(MobEffects.HEAL) || effect.is(MobEffects.REGENERATION);
		}
		if (!healing) {
			return;
		}
		// Same box vanilla splashes; undead are harmed by healing, not treated.
		AABB splash = potion.getBoundingBox().inflate(4.0, 2.0, 4.0);
		for (LivingEntity patient : potion.level().getEntitiesOfClass(LivingEntity.class, splash,
				e -> e.isAlive() && !e.isInvertedHealAndHarm()
						&& e.getHealth() < e.getMaxHealth())) {
			emit(thrower, ActivityTypes.TREATMENT, typeId(patient), Set.of(HEALED));
			return; // one throw, one act of care
		}
	}

	private static void emit(ServerPlayer player, ResourceLocation type,
			ResourceLocation subject, Set<ResourceLocation> tags) {
		ActivityDispatcher.publish(new ActivityEvent(player, type, subject, tags,
				ActivityEvent.Cause.PLAYER, System.currentTimeMillis(), Map.of()));
	}

	private static ResourceLocation id(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem());
	}

	private static ResourceLocation typeId(Entity entity) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
	}

	private static Set<ResourceLocation> typeTags(Entity entity) {
		return entity.getType().builtInRegistryHolder().tags()
				.map(TagKey::location).collect(Collectors.toUnmodifiableSet());
	}

	private static boolean isAutomation(ServerPlayer player) {
		return Platform.get().isAutomation(player);
	}
}
