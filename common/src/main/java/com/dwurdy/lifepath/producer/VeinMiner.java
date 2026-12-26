package com.dwurdy.lifepath.producer;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.character.CharacterManager;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.skill.SkillService;
import com.dwurdy.lifepath.skill.SkillXpService;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Level-banded vein-mining: when a player breaks a {@code lifepath:vein_mineable}
 * block with a correct tool, connected same-block ores are flood-filled
 * (26-neighborhood — real ore veins snake diagonally) and broken up to a cap
 * set by mining level ({@code skills.toml vein_mining_sizes}). By default:
 * below 20 none, from 20 on 4, from 40 on 8, from 60 on 16, from 80 on 32.
 *
 * <p>Economy invariants preserved:
 * <ul>
 *   <li>Player-placed blocks are skipped (origin and vein members) — the
 *       re-mine exploit guard is the same one the XP path uses.</li>
 *   <li>Extra drops go through {@code Block.getDrops} with the player as
 *       entity — {@code BlockDropOutcomeMixin} scales them by mining band
 *       exactly like the primary block's drops.</li>
 *   <li>Tool durability pays 1 per extra block; breaking the tool ends the
 *       vein.</li>
 *   <li>Blocks the tool can't harvest (stone-level pick on diamond ore)
 *       yield nothing — {@code getDrops} loot conditions already enforce it,
 *       and the whole pass is gated on the primary break being harvestable.</li>
 * </ul>
 *
 * <p>XP: vein members emit no extra activity — one attended break = one
 * mining event; the yield difference is outcome-side as designed.
 */
public final class VeinMiner {

	private VeinMiner() {
	}

	private static final TagKey<Block> VEIN_MINEABLE =
			TagKey.create(Registries.BLOCK, LifepathMod.id("vein_mineable"));
	private static final ResourceLocation MINING = LifepathMod.id("mining");
	private static final int MAX_SCAN = 512;
	/** True while a vein is being broken: the break checks below re-enter us. */
	private static boolean breaking;

	/** Whether the current break event is one of ours, not the player's own. */
	static boolean isBreaking() {
		return breaking;
	}

	private static final int MAX_LEVEL = 100;
	private static final int MAX_BLOCKS = 256;
	/** Blocks looked at for each block found: a block and its 26 neighbours. */
	private static final int SCAN_PER_BLOCK = 27;
	private static final Pattern SIZE = Pattern.compile("(\\d{1,3}):(\\d{1,3})");
	private static final List<String> DEFAULT_SIZES = List.of("20:4", "40:8", "60:16", "80:32");

	/** Whether {@code text} is a valid {@code level:blocks} entry of {@code vein_mining_sizes}. */
	public static boolean isSize(String text) {
		Matcher size = SIZE.matcher(text);
		return size.matches() && Integer.parseInt(size.group(1)) <= MAX_LEVEL
				&& Integer.parseInt(size.group(2)) <= MAX_BLOCKS;
	}

	/** Extra blocks at {@code level}: the entry with the highest level reached decides. */
	static int capForLevel(int level) {
		int best = -1;
		int cap = 0;
		for (Object entry : LifepathConfig.<List<?>>getOrDefault(LifepathSettings.SKILLS,
				"vein_mining_sizes", DEFAULT_SIZES)) {
			Matcher size = SIZE.matcher(String.valueOf(entry));
			if (!size.matches()) {
				continue;
			}
			int from = Integer.parseInt(size.group(1));
			if (from <= level && from > best) {
				best = from;
				cap = Integer.parseInt(size.group(2));
			}
		}
		return cap;
	}

	/** Whether {@code vein_mining_when} lets a player in this pose take the vein. */
	static boolean poseAllows(boolean sneaking) {
		return switch (LifepathConfig.getOrDefault(LifepathSettings.SKILLS,
				"vein_mining_when", "standing")) {
			case "always" -> true;
			case "sneaking" -> sneaking;
			default -> !sneaking;
		};
	}

	public static void onBlockBroken(ServerPlayer player, ServerLevel level,
			BlockPos origin, BlockState originState, boolean originWasPlayerPlaced) {
		if (breaking || !poseAllows(player.isSecondaryUseActive())
				|| !LifepathConfig.getOrDefault(LifepathSettings.SKILLS,
						"vein_mining_enabled", Boolean.TRUE)
				|| SkillService.disabled(MINING)) {
			return;
		}
		if (originWasPlayerPlaced || !originState.is(VEIN_MINEABLE)
				|| !player.hasCorrectToolForDrops(originState)) {
			return;
		}
		int cap;
		try {
			cap = capForLevel(SkillXpService.getLevel(
					CharacterManager.getCharacter(player), MINING));
		} catch (Throwable t) {
			return;
		}
		if (cap <= 0) {
			return;
		}
		Block veinBlock = originState.getBlock();
		ItemStack tool = player.getMainHandItem();
		List<BlockPos> vein = collectVein(level, origin, veinBlock, cap);
		breaking = true;
		try {
			breakVein(player, level, veinBlock, tool, vein);
		} finally {
			breaking = false;
		}
	}

	private static void breakVein(ServerPlayer player, ServerLevel level,
			Block veinBlock, ItemStack tool, List<BlockPos> vein) {
		for (BlockPos pos : vein) {
			BlockState veinState = level.getBlockState(pos);
			if (!veinState.is(veinBlock) || PlacedBlockTracker.contains(level, pos)
					|| !level.mayInteract(player, pos)
					|| !com.dwurdy.lifepath.platform.Platform.get()
							.mayBreakBlock(player, level, pos, veinState)) {
				continue;
			}
			BlockEntity be = level.getBlockEntity(pos);
			List<ItemStack> drops = Block.getDrops(veinState, level, pos, be, player, tool);
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
			for (ItemStack drop : drops) {
				Block.popResource(level, pos, drop);
			}
			veinState.spawnAfterBreak(level, pos, tool, true);
			tool.hurtAndBreak(1, player,
					p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
			if (tool.isEmpty()) {
				break;
			}
		}
	}

	private static List<BlockPos> collectVein(ServerLevel level, BlockPos origin,
			Block veinBlock, int cap) {
		List<BlockPos> found = new ArrayList<>(cap);
		Set<BlockPos> visited = new HashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>();
		queue.add(origin);
		visited.add(origin);
		int maxScan = Math.max(MAX_SCAN, cap * SCAN_PER_BLOCK);
		while (!queue.isEmpty() && found.size() < cap && visited.size() < maxScan) {
			BlockPos cur = queue.poll();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}
						BlockPos next = cur.offset(dx, dy, dz);
						if (!visited.add(next)) {
							continue;
						}
						if (found.size() < cap && level.getBlockState(next).is(veinBlock)) {
							found.add(next);
							queue.add(next);
						}
					}
				}
			}
		}
		return found;
	}
}
