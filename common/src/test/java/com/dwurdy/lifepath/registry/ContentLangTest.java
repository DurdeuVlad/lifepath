package com.dwurdy.lifepath.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Players read the lang file, datapack authors read the json. Both must say the
 * same: Stoneform told players 240 seconds for months while the json said 120.
 */
class ContentLangTest {
	private static final Path DATA = Path.of("src/main/resources/data/lifepath");
	private static final Path LANG = Path.of("src/main/lang");
	private static final List<String> DOMAINS = List.of("species", "specialization",
			"ability", "skill", "condition", "attunement", "resource");
	private static final Pattern LINE = Pattern.compile("^([a-z0-9_.]+): (\".*\")$");
	private static final Pattern COOLDOWN = Pattern.compile("\\((?:\\S+ )?(\\d+)s(?: cooldown)?\\)");

	private static Map<String, String> lang(String locale) throws IOException {
		Map<String, String> out = new HashMap<>();
		for (String line : Files.readAllLines(LANG.resolve(locale + ".yaml"))) {
			Matcher m = LINE.matcher(line);
			if (m.matches()) {
				out.put(m.group(1), JsonParser.parseString(m.group(2)).getAsString());
			}
		}
		return out;
	}

	private static Map<String, JsonObject> files() throws IOException {
		Map<String, JsonObject> out = new TreeMap<>();
		for (String domain : DOMAINS) {
			try (Stream<Path> files = Files.list(DATA.resolve(domain))) {
				for (Path file : files.filter(Files::isRegularFile).toList()) {
					String name = file.getFileName().toString().replace(".json", "");
					out.put("lifepath." + domain + "." + name,
							JsonParser.parseString(Files.readString(file)).getAsJsonObject());
				}
			}
		}
		assertTrue(out.size() > 400, "found only " + out.size() + " content files");
		return out;
	}

	/** Every text of the shipped datapack under the lang key that players see. */
	private static Map<String, String> texts() throws IOException {
		Map<String, String> out = new TreeMap<>();
		files().forEach((key, json) -> {
			put(out, key + ".name", json, "display_name");
			put(out, key + ".description", json, "description");
			put(out, key + ".improve_hint", json, "improve_hint");
			putAll(out, key + ".strength.", json, "strengths");
			putAll(out, key + ".weakness.", json, "weaknesses");
		});
		return out;
	}

	private static void put(Map<String, String> out, String key, JsonObject json, String field) {
		if (json.has(field)) {
			out.put(key, json.get(field).getAsString());
		}
	}

	private static void putAll(Map<String, String> out, String key, JsonObject json, String field) {
		JsonArray lines = json.has(field) ? json.getAsJsonArray(field) : new JsonArray();
		for (int i = 0; i < lines.size(); i++) {
			out.put(key + i, lines.get(i).getAsString());
		}
	}

	@Test
	void englishSaysWhatTheDatapackSays() throws IOException {
		Map<String, String> english = lang("en_us");
		Map<String, String> shown = new TreeMap<>();
		Map<String, String> texts = texts();
		texts.keySet().forEach(key -> shown.put(key, String.valueOf(english.get(key))));
		assertEquals(texts, shown);
	}

	@Test
	void romanianCoversEveryText() throws IOException {
		Map<String, String> romanian = lang("ro_ro");
		assertEquals(List.of(), texts().keySet().stream()
				.filter(key -> !romanian.containsKey(key)).toList());
	}

	@Test
	void cooldownsInTheTextsAreTheRealOnes() throws IOException {
		int checked = 0;
		for (String locale : List.of("en_us", "ro_ro")) {
			Map<String, String> lang = lang(locale);
			for (var file : files().entrySet()) {
				Matcher m = COOLDOWN.matcher(lang.getOrDefault(file.getKey() + ".description", ""));
				if (m.find()) {
					assertEquals(file.getValue().getAsJsonObject("cooldown").get("seconds").getAsInt(),
							Integer.parseInt(m.group(1)), locale + " " + file.getKey());
					checked++;
				}
			}
		}
		assertTrue(checked > 20, "checked only " + checked);
	}
}
