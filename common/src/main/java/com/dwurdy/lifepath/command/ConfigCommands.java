package com.dwurdy.lifepath.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.config.ConfigSpec;
import com.dwurdy.lifepath.config.ContentToggles;
import com.dwurdy.lifepath.config.FoodLists;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.config.LifepathSettings;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /lifepath config}: every server setting by command, saved to its file
 * at once. A key is {@code <file>.<key>}, such as
 * {@code skills.mining_xp_multiplier}. Works from the console and from command
 * blocks. {@code client.toml} is left out: each player has their own.
 */
public final class ConfigCommands {
	private static final String KEY = "key";
	private static final String VALUE = "value";
	private static final String ENTRY = "entry";
	private static final String FILE = "file";

	private static boolean initialized;

	private ConfigCommands() {
	}

	/** One setting: its file and its declaration. */
	private record Setting(ResourceLocation file, ConfigSpec.Entry entry) {
		String name() {
			return file.getPath() + "." + entry.key();
		}

		Object value() {
			return LifepathConfig.values(file).getOrDefault(entry.key(),
					LifepathConfig.defaultOf(entry));
		}

		boolean changed() {
			return !value().equals(LifepathConfig.defaultOf(entry));
		}

		boolean isList() {
			return entry.defaultValue() instanceof List;
		}
	}

	/** Contributes the {@code config} subcommand tree. Idempotent. */
	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		LifepathCommands.register(tree());
	}

	static LiteralArgumentBuilder<CommandSourceStack> tree() {
		return literal("config")
				.requires(LifepathPermissions.CONFIG)
				.executes(ctx -> overview(ctx.getSource()))
				.then(literal("list")
						.executes(ctx -> overview(ctx.getSource()))
						.then(argument(FILE, StringArgumentType.word())
								.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
										files().stream().map(ResourceLocation::getPath), builder))
								.executes(ctx -> list(ctx.getSource(),
										StringArgumentType.getString(ctx, FILE)))))
				.then(literal("get").then(key(false)
						.executes(ctx -> with(ctx, ConfigCommands::get))))
				.then(literal("set").then(key(false)
						.then(argument(VALUE, StringArgumentType.greedyString())
								.suggests(VALUES)
								.executes(ctx -> with(ctx, ConfigCommands::set)))))
				.then(literal("reset").then(key(false)
						.executes(ctx -> with(ctx, (source, setting, ignored) ->
								save(source, setting, null)))))
				.then(literal("add").then(key(true)
						.then(argument(ENTRY, StringArgumentType.greedyString())
								.suggests(ADDABLE)
								.executes(ctx -> with(ctx, ConfigCommands::add)))))
				.then(literal("remove").then(key(true)
						.then(argument(ENTRY, StringArgumentType.greedyString())
								.suggests(REMOVABLE)
								.executes(ctx -> with(ctx, ConfigCommands::remove)))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> key(boolean listsOnly) {
		return argument(KEY, StringArgumentType.word()).suggests((ctx, builder) ->
				SharedSuggestionProvider.suggest(files().stream()
						.flatMap(file -> settings(file).stream())
						.filter(setting -> !listsOnly || setting.isList())
						.map(Setting::name), builder));
	}

	private static final SuggestionProvider<CommandSourceStack> VALUES = (ctx, builder) -> {
		Setting setting = find(StringArgumentType.getString(ctx, KEY));
		if (setting == null) {
			return builder.buildFuture();
		}
		TreeSet<String> values = new TreeSet<>(setting.entry().options());
		if (values.isEmpty()) {
			values.add(typed(setting.value()));
			values.add(typed(LifepathConfig.defaultOf(setting.entry())));
			values.remove("");
		}
		return SharedSuggestionProvider.suggest(values, builder);
	};

	private static final SuggestionProvider<CommandSourceStack> ADDABLE = (ctx, builder) -> {
		Setting setting = find(StringArgumentType.getString(ctx, KEY));
		ContentToggles.Kind kind = setting == null ? null
				: ContentToggles.Kind.of(setting.file(), setting.entry().key());
		if (setting != null && setting.file().equals(LifepathSettings.DIETS)) {
			return SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.stream()
					.filter(item -> item.components().has(DataComponents.FOOD))
					.map(BuiltInRegistries.ITEM::getKey), builder);
		}
		return kind == null ? builder.buildFuture()
				: SharedSuggestionProvider.suggest(kind.loaded().stream()
						.map(ResourceLocation::toString), builder);
	};

	private static final SuggestionProvider<CommandSourceStack> REMOVABLE = (ctx, builder) -> {
		Setting setting = find(StringArgumentType.getString(ctx, KEY));
		return setting == null || !setting.isList() ? builder.buildFuture()
				: SharedSuggestionProvider.suggest(entries(setting), builder);
	};

	/** What a subcommand does once its key is known; {@code text} is the value or entry typed. */
	private interface Action {
		int run(CommandSourceStack source, Setting setting, String text);
	}

	private static int with(CommandContext<CommandSourceStack> ctx, Action action) {
		String name = StringArgumentType.getString(ctx, KEY);
		Setting setting = find(name);
		if (setting == null) {
			ctx.getSource().sendFailure(Component.literal("There is no setting " + name
					+ ". /lifepath config list shows them all."));
			return 0;
		}
		String text = ctx.getNodes().stream()
				.anyMatch(node -> node.getNode().getName().equals(VALUE))
						? StringArgumentType.getString(ctx, VALUE)
				: ctx.getNodes().stream().anyMatch(node -> node.getNode().getName().equals(ENTRY))
						? StringArgumentType.getString(ctx, ENTRY) : "";
		return action.run(ctx.getSource(), setting, text.strip());
	}

	// ---- reading ----

	private static int overview(CommandSourceStack source) {
		long changed = files().stream().flatMap(file -> settings(file).stream())
				.filter(Setting::changed).count();
		source.sendSuccess(() -> Component.literal("Lifepath settings, " + changed
				+ " changed from the default. /lifepath config list <file> shows a file.")
				.withStyle(ChatFormatting.AQUA), false);
		for (ResourceLocation file : files()) {
			List<Setting> settings = settings(file);
			long own = settings.stream().filter(Setting::changed).count();
			String command = "/lifepath config list " + file.getPath();
			source.sendSuccess(() -> Component.literal("  " + file.getPath())
					.withStyle(style -> style
							.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
							.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
									Component.literal(command))))
					.append(Component.literal(": " + settings.size()
							+ (settings.size() == 1 ? " setting" : " settings")
							+ (own == 0 ? "" : ", " + own + " changed"))
							.withStyle(own == 0 ? ChatFormatting.GRAY : ChatFormatting.YELLOW)), false);
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int list(CommandSourceStack source, String name) {
		ResourceLocation file = files().stream()
				.filter(id -> id.getPath().equals(name)).findFirst().orElse(null);
		if (file == null) {
			source.sendFailure(Component.literal("There is no settings file " + name + ". Files: "
					+ String.join(", ", files().stream().map(ResourceLocation::getPath).toList())));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("config/lifepath/" + name + ".toml")
				.withStyle(ChatFormatting.AQUA), false);
		for (Setting setting : settings(file)) {
			source.sendSuccess(() -> line(setting), false);
		}
		return Command.SINGLE_SUCCESS;
	}

	/** One setting as a line: click to edit it, hover to read what it does. */
	private static MutableComponent line(Setting setting) {
		ConfigSpec.Entry entry = setting.entry();
		MutableComponent line = Component.literal("  " + setting.name() + " = "
				+ ConfigSpec.show(setting.value()))
				.withStyle(setting.changed() ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
		if (setting.changed()) {
			line.append(Component.literal(" (default "
					+ ConfigSpec.show(LifepathConfig.defaultOf(entry)) + ")")
					.withStyle(ChatFormatting.DARK_GRAY));
		}
		return line.withStyle(style -> style
				.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
						"/lifepath config set " + setting.name() + " " + typed(setting.value())))
				.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
						Component.literal(entry.comment() + "\nAllowed: " + entry.allowed()))));
	}

	private static int get(CommandSourceStack source, Setting setting, String ignored) {
		ConfigSpec.Entry entry = setting.entry();
		source.sendSuccess(() -> line(setting), false);
		source.sendSuccess(() -> Component.literal(entry.comment()), false);
		source.sendSuccess(() -> Component.literal("Allowed: " + entry.allowed() + ". Default: "
				+ ConfigSpec.show(LifepathConfig.defaultOf(entry)) + "."), false);
		return Command.SINGLE_SUCCESS;
	}

	// ---- writing ----

	private static int set(CommandSourceStack source, Setting setting, String text) {
		Object value = parse(text, setting.entry().defaultValue());
		if (value == null) {
			return refuse(source, setting, "'" + text + "' does not fit, allowed: "
					+ setting.entry().allowed());
		}
		return save(source, setting, value);
	}

	private static int add(CommandSourceStack source, Setting setting, String text) {
		if (!setting.isList()) {
			return refuse(source, setting, "it is not a list, use /lifepath config set");
		}
		List<String> entries = new ArrayList<>(entries(setting));
		if (entries.contains(text)) {
			return refuse(source, setting, "it already has " + text);
		}
		entries.add(text);
		return save(source, setting, entries);
	}

	private static int remove(CommandSourceStack source, Setting setting, String text) {
		if (!setting.isList()) {
			return refuse(source, setting, "it is not a list, use /lifepath config set");
		}
		List<String> entries = new ArrayList<>(entries(setting));
		if (!entries.remove(text)) {
			return refuse(source, setting, "it does not have " + text + ". It has: "
					+ ConfigSpec.show(entries));
		}
		return save(source, setting, entries);
	}

	/** Saves and answers. {@code value} null means the default. */
	private static int save(CommandSourceStack source, Setting setting, @Nullable Object value) {
		String before = ConfigSpec.show(setting.value());
		String problem = LifepathConfig.update(setting.file(), setting.entry().key(), value);
		if (problem != null) {
			return refuse(source, setting, problem);
		}
		String now = ConfigSpec.show(setting.value());
		LifepathMod.LOGGER.info("admin action: {} set config {} from {} to {}",
				source.getTextName(), setting.name(), before, now);
		source.sendSuccess(() -> Component.literal(setting.name() + " is now " + now
				+ " (was " + before + "). It applies at once and is saved in config/lifepath/"
				+ setting.file().getPath() + ".toml."), true);
		if (setting.file().equals(LifepathConfig.GENERAL)
				&& setting.entry().key().equals(LifepathConfig.PROFILE) && !now.equals(before)) {
			source.sendSuccess(() -> Component.literal("All settings that differ between the"
					+ " profiles were rewritten for " + now + "."), true);
		}
		warnAboutUnknown(source, setting);
		return Command.SINGLE_SUCCESS;
	}

	private static int refuse(CommandSourceStack source, Setting setting, String reason) {
		source.sendFailure(Component.literal(setting.name() + " was not changed: " + reason));
		return 0;
	}

	private static void warnAboutUnknown(CommandSourceStack source, Setting setting) {
		ContentToggles.Kind kind = ContentToggles.Kind.of(setting.file(), setting.entry().key());
		List<String> unknown = kind != null
				? entries(setting).stream().filter(entry -> kind.matching(entry).isEmpty()).toList()
				: setting.file().equals(LifepathSettings.DIETS)
						? entries(setting).stream().filter(FoodLists::matchesNothing).toList()
				: LifepathSettings.isUnknownSkill(setting.entry().key())
						? List.of(setting.entry().key()) : List.of();
		if (!unknown.isEmpty()) {
			source.sendSuccess(() -> Component.literal("Nothing that is loaded matches: "
					+ String.join(", ", unknown)).withStyle(ChatFormatting.GOLD), false);
		}
	}

	// ---- keys and values ----

	private static List<ResourceLocation> files() {
		return LifepathConfig.specs().keySet().stream()
				.filter(id -> !id.equals(LifepathConfig.CLIENT)).toList();
	}

	/** Declared settings of a file, then lines that only a suffix declares. */
	private static List<Setting> settings(ResourceLocation file) {
		ConfigSpec spec = LifepathConfig.specs().get(file);
		List<Setting> settings = new ArrayList<>();
		for (ConfigSpec.Entry entry : spec.entries()) {
			if (!entry.internal()) {
				settings.add(new Setting(file, entry));
			}
		}
		for (Map.Entry<String, Object> line : LifepathConfig.values(file).entrySet()) {
			if (spec.inFamily(line.getKey())) {
				settings.add(new Setting(file, spec.entry(line.getKey())));
			}
		}
		return settings;
	}

	private static @Nullable Setting find(String name) {
		int dot = name.indexOf('.');
		if (dot < 0) {
			return null;
		}
		for (ResourceLocation file : files()) {
			if (file.getPath().equals(name.substring(0, dot))) {
				ConfigSpec.Entry entry = LifepathConfig.specs().get(file)
						.entry(name.substring(dot + 1));
				return entry == null || entry.internal() ? null : new Setting(file, entry);
			}
		}
		return null;
	}

	private static List<String> entries(Setting setting) {
		return ((List<?>) setting.value()).stream().map(String::valueOf).toList();
	}

	/** A value the way {@code set} reads it back. */
	private static String typed(Object value) {
		return value instanceof List<?> list ? list.isEmpty() ? "none"
				: String.join(", ", list.stream().map(String::valueOf).toList())
				: String.valueOf(value);
	}

	/** Reads {@code text} as the type of {@code like}; null when it is not one. */
	static @Nullable Object parse(String text, Object like) {
		if (like instanceof Boolean) {
			return text.equals("true") ? Boolean.TRUE : text.equals("false") ? Boolean.FALSE : null;
		}
		if (like instanceof List) {
			String inner = text.replaceAll("[\\[\\]\"]", " ").strip();
			return inner.isEmpty() || inner.equals("none") ? List.of()
					: Arrays.stream(inner.split("[,\\s]+")).filter(entry -> !entry.isEmpty())
							.distinct().toList();
		}
		if (like instanceof Number) {
			try {
				return like instanceof Integer ? (Object) Integer.valueOf(text)
						: (Object) Double.valueOf(text);
			} catch (NumberFormatException e) {
				return null;
			}
		}
		return text;
	}

	/** Test hook. */
	static void resetForTests() {
		initialized = false;
	}
}
