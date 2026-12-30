package com.dwurdy.lifepath.platform;

/** A loader that stores the current hit separately from the actuallyHurt argument. */
public interface IncomingDamage {
	float lifepath$getIncomingDamage();
	void lifepath$setIncomingDamage(float amount);
}
