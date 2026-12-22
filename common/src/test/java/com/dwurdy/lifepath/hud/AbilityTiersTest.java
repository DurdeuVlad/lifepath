package com.dwurdy.lifepath.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload.AbilityEntry;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class AbilityTiersTest {
	private static AbilityEntry entry(String name, boolean active) {
		return new AbilityEntry("t:" + name, Component.literal(name), "", active,
				Component.empty());
	}

	private static List<String> names(AbilityEntry... owned) {
		return AbilityTiers.rows(List.of(owned)).stream()
				.map(r -> r.entry().name().getString() + "/" + r.tiers()).toList();
	}

	@Test
	void seriesFoldsIntoItsHighestTierInPlace() {
		assertEquals(List.of("Quick Draw IX/3", "High Noon/1"),
				names(entry("Quick Draw V", false), entry("High Noon", false),
						entry("Quick Draw IX", false), entry("Quick Draw IV", false)));
	}

	@Test
	void activesLeadAndNeverFold() {
		assertEquals(List.of("Smite I/1", "Smite II/1", "Stone Skin I/1"),
				names(entry("Stone Skin I", false), entry("Smite I", true),
						entry("Smite II", true)));
	}

	@Test
	void differentSeriesStayApart() {
		assertEquals(List.of("Quick Draw I/1", "Swift Stance I/1"),
				names(entry("Quick Draw I", false), entry("Swift Stance I", false)));
	}
}
