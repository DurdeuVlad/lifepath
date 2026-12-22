package com.dwurdy.lifepath.hud;

import com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload.AbilityEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Orders the owned abilities for the character screen: actives first, then
 * passives with every numbered series ("Quick Draw I", "Quick Draw II")
 * folded into its highest tier. A maxed skill owns 22 perks, so listing each
 * tier buries the abilities a player is looking for.
 */
public final class AbilityTiers {
	/** Works on the localized name: tiers are roman numerals in every language. */
	private static final Pattern TIERED = Pattern.compile("^(.+) (I|II|III|IV|V|VI|VII|VIII|IX|X)$");
	private static final List<String> NUMERALS =
			List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

	/** {@code tiers} is how many entries this row stands for (1 = no series). */
	public record Row(AbilityEntry entry, int tiers) {
	}

	private AbilityTiers() {
	}

	public static List<Row> rows(Collection<AbilityEntry> owned) {
		List<Row> rows = new ArrayList<>();
		for (AbilityEntry e : owned) {
			if (e.active()) {
				rows.add(new Row(e, 1));
			}
		}
		Map<String, Integer> series = new HashMap<>();
		for (AbilityEntry e : owned) {
			if (e.active()) {
				continue;
			}
			Matcher m = TIERED.matcher(e.name().getString());
			Integer at = m.matches() ? series.putIfAbsent(m.group(1), rows.size()) : null;
			if (at == null) {
				rows.add(new Row(e, 1));
				continue;
			}
			Row held = rows.get(at);
			rows.set(at, new Row(tier(held.entry()) >= tier(e) ? held.entry() : e,
					held.tiers() + 1));
		}
		return rows;
	}

	private static int tier(AbilityEntry e) {
		Matcher m = TIERED.matcher(e.name().getString());
		return m.matches() ? NUMERALS.indexOf(m.group(2)) : -1;
	}
}
