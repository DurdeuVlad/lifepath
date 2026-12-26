package com.dwurdy.lifepath.selection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwurdy.lifepath.ability.CooldownService;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.dwurdy.lifepath.testsupport.TestSettings;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code selection.toml}: who may change a pick, how often and for what price. */
class ChangePolicyTest {
	private static final long HOUR = 3_600_000L;
	private static final long NOW = 1_000 * HOUR;

	@TempDir
	Path dir;

	@BeforeEach
	void setUp() {
		TestSettings.load(dir);
	}

	@AfterEach
	void tearDown() {
		LifepathConfig.resetForTests();
	}

	private static ChangePolicy.Terms player(String who, int levels, Long lastPick) {
		return ChangePolicy.terms(who, false, levels, lastPick, NOW);
	}

	@Test
	void onlyOperatorsByDefault() {
		assertFalse(player("operators", 100, null).open());
		assertTrue(ChangePolicy.terms("operators", true, 0, NOW, NOW).free());
		assertFalse(ChangePolicy.terms("nobody", true, 0, null, NOW).open());
	}

	@Test
	void everyoneWaitsBetweenChanges() {
		ChangePolicy.Terms waiting = player("everyone", 0, NOW - 20 * HOUR - 90_000);
		assertFalse(waiting.open());
		assertEquals("You can change again in 3 h 59 min.", waiting.notice().getString());
		assertTrue(player("everyone", 0, NOW - 24 * HOUR).open());
		// Characters from before 1.4.0 have no recorded pick.
		assertTrue(player("everyone", 0, null).open());
		assertFalse(player("everyone", 0, null).free());
	}

	@Test
	void clockSetBackNeverLocksForLonger() {
		assertEquals("You can change again in 24 h 0 min.",
				player("everyone", 0, NOW + 5_000 * HOUR).notice().getString());
	}

	@Test
	void priceIsNamedAndNeedsTheLevels() {
		TestSettings.set(LifepathSettings.SELECTION, "change_cost_levels", 5);
		ChangePolicy.Terms poor = player("everyone", 4, null);
		assertFalse(poor.open());
		assertEquals("A change costs 5 experience levels. You have 4.", poor.notice().getString());
		assertTrue(player("everyone", 5, null).open());
		assertEquals(5, player("everyone", 5, null).cost());
		ChangePolicy.Terms operator = ChangePolicy.terms("everyone", true, 0, NOW, NOW);
		assertEquals(0, operator.cost());
		assertNull(operator.notice());
	}

	@Test
	void pickTimesSurviveCleanups() {
		assertTrue(CooldownService.isScheduleKey(ChangePolicy.SPECIES_PICK));
		assertTrue(CooldownService.isScheduleKey(ChangePolicy.SPECIALIZATION_PICK));
	}
}
