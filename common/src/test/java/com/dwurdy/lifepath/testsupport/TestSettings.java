package com.dwurdy.lifepath.testsupport;

import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;

/** Loads the mod's real settings into a test's own directory. */
public final class TestSettings {
	private TestSettings() {
	}

	public static void load(Path dir) {
		LifepathConfig.resetForTests();
		LifepathSettings.define();
		LifepathConfig.loadAll(dir);
	}

	public static void set(ResourceLocation file, String key, Object value) {
		Assertions.assertNull(LifepathConfig.update(file, key, value));
	}
}
