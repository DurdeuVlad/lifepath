package com.dwurdy.lifepath.config;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.content.IdTagRef;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * Foods that {@code diets.toml} adds to a shipped diet or takes away from it.
 * The datapack tags {@code lifepath:vampire_foods} and
 * {@code lifepath:undead_foods} hold the menu itself; these lists come on top
 * and win over it.
 */
public final class FoodLists {
	/** Diet id to the word its two keys start with. */
	private static final Map<ResourceLocation, String> DIETS = Map.of(
			LifepathMod.id("blood"), "vampire",
			LifepathMod.id("necrophage"), "undead");

	static final String EXTRA = "_extra_foods";
	static final String FORBIDDEN = "_forbidden_foods";

	private static final Pattern ENTRY = Pattern.compile(
			"#([a-z0-9_.-]+:)?[a-z0-9_./-]+|([a-z0-9_.*-]+:)?[a-z0-9_./*-]+");

	/** The parsed lists for one state of the config, by key. */
	private record Snapshot(int generation, Map<String, List<Rule>> rules) {
	}

	/** One entry: a tag, or an id that may hold wildcards. */
	private record Rule(@Nullable IdTagRef tag, @Nullable Pattern id) {
		static Rule of(String entry) {
			if (entry.startsWith("#")) {
				return new Rule(IdTagRef.parse(entry), null);
			}
			String full = entry.equals("*") ? "*:*"
					: entry.contains(":") ? entry : "minecraft:" + entry;
			return new Rule(null, ContentToggles.wildcard(full));
		}

		boolean matches(ResourceLocation item, @Nullable Holder<Item> holder) {
			return tag != null ? tag.matches(item, holder, Registries.ITEM)
					: id != null && id.matcher(item.toString()).matches();
		}
	}

	private static volatile @Nullable Snapshot snapshot;

	private FoodLists() {
	}

	static boolean isEntry(String text) {
		return ENTRY.matcher(text).matches();
	}

	/** Whether the lists decide about this item: true, false, or null for "ask the diet". */
	public static @Nullable Boolean verdict(ResourceLocation diet, ResourceLocation item,
			@Nullable Holder<Item> holder) {
		String who = DIETS.get(diet);
		if (who == null) {
			return null;
		}
		if (anyMatch(who + FORBIDDEN, item, holder)) {
			return false;
		}
		return anyMatch(who + EXTRA, item, holder) ? true : null;
	}

	private static boolean anyMatch(String key, ResourceLocation item,
			@Nullable Holder<Item> holder) {
		for (Rule rule : current().rules().get(key)) {
			if (rule.matches(item, holder)) {
				return true;
			}
		}
		return false;
	}

	private static Snapshot current() {
		Snapshot now = snapshot;
		if (now == null || now.generation() != LifepathConfig.generation()) {
			int generation = LifepathConfig.generation();
			Map<String, List<Rule>> rules = new HashMap<>();
			for (String key : keys()) {
				rules.put(key, entries(key).stream().map(Rule::of).toList());
			}
			now = new Snapshot(generation, rules);
			snapshot = now;
		}
		return now;
	}

	private static List<String> keys() {
		List<String> keys = new ArrayList<>();
		for (String who : DIETS.values()) {
			keys.add(who + EXTRA);
			keys.add(who + FORBIDDEN);
		}
		return keys;
	}

	private static List<String> entries(String key) {
		return LifepathConfig.<List<?>>getOrDefault(LifepathSettings.DIETS, key, List.of())
				.stream().map(String::valueOf).toList();
	}

	/** Whether no item of this game fits {@code entry}: a typo, or a mod that is not there. */
	public static boolean matchesNothing(String entry) {
		Rule rule = Rule.of(entry);
		return BuiltInRegistries.ITEM.holders().noneMatch(
				holder -> rule.matches(holder.key().location(), holder));
	}

	/** A typo changes nothing in the game, so the log has to name it. */
	static void warnAboutUnknown() {
		for (String key : keys()) {
			for (String entry : entries(key)) {
				if (matchesNothing(entry)) {
					LifepathMod.LOGGER.warn("config diets.toml: '{}' in {} matches no item",
							entry, key);
				}
			}
		}
	}
}
