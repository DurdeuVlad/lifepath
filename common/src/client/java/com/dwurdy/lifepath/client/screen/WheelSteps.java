package com.dwurdy.lifepath.client.screen;

import com.dwurdy.lifepath.platform.ClientOnly;
import net.minecraft.Util;

/**
 * Turns mouse wheel movement into whole rows. A wheel notch is one row; the
 * small amounts a touchpad sends are saved up until they make a row, so slow
 * scrolling still moves the list.
 */
@ClientOnly
final class WheelSteps {
	/** Tooltips wait this long after the last step, or they flash past under a still mouse. */
	private static final long SETTLE_MS = 250;

	private double pending;
	private long movedAt = -SETTLE_MS;

	/** Rows to move for this wheel event; positive is up. */
	int steps(double amount) {
		if (amount * pending < 0) {
			pending = 0;
		}
		pending += amount;
		int whole = (int) pending;
		pending -= whole;
		movedAt = Util.getMillis();
		return whole;
	}

	/** True while the list is still being scrolled. */
	boolean justMoved() {
		return Util.getMillis() - movedAt < SETTLE_MS;
	}
}
