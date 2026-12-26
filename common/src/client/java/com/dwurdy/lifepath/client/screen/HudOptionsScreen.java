package com.dwurdy.lifepath.client.screen;

import com.dwurdy.lifepath.LifepathMod;
import com.dwurdy.lifepath.config.LifepathConfig;
import com.dwurdy.lifepath.platform.ClientOnly;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Every {@code client.toml} setting as a button or slider, so a player never
 * has to open a file. Changes are saved and applied at once.
 */
@ClientOnly
public class HudOptionsScreen extends Screen {
	private static final String LANG = "screen.lifepath.options.";
	private static final int TITLE_COLOR = 0xFFFFFFFF;
	private static final int WIDGET_W = 150;
	private static final int WIDGET_H = 20;
	private static final int GAP = 8;
	private static final int ROW_H = 24;
	private static final int COLUMNS = 2;
	private static final double MIN_SCALE = 0.5;
	private static final double MAX_SCALE = 2.0;
	private static final double SCALE_STEP = 0.05;
	private static final int MAX_MARGIN = 200;

	private final @Nullable Screen parent;
	/** Slider positions not written yet; dragging must not save on every pixel. */
	private final Map<String, Object> unsaved = new HashMap<>();
	private int widgets;

	public HudOptionsScreen(@Nullable Screen parent) {
		super(Component.translatable(LANG + "title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		widgets = 0;
		toggle("hud_enabled");
		choice("hud_position", List.of("top_left", "top_right", "bottom_left", "bottom_right"));
		slider("hud_scale", MIN_SCALE, MAX_SCALE, SCALE_STEP);
		choice("skill_messages", List.of("chat", "action_bar", "off"));
		slider("hud_margin_x", 0, MAX_MARGIN, 1);
		slider("hud_margin_y", 0, MAX_MARGIN, 1);
		toggle("onboarding_auto_open");
		place(Button.builder(Component.translatable(LANG + "reset"), button -> reset())
				.size(WIDGET_W, WIDGET_H).build());
		int rows = (widgets + COLUMNS - 1) / COLUMNS;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(width / 2 - WIDGET_W / 2, top() + rows * ROW_H + GAP, WIDGET_W, WIDGET_H)
				.build());
	}

	private int top() {
		return Math.max(30, height / 6 + 10);
	}

	private void place(AbstractWidget widget) {
		int column = widgets % COLUMNS;
		widget.setX(width / 2 + (column == 0 ? -WIDGET_W - GAP / 2 : GAP / 2));
		widget.setY(top() + widgets / COLUMNS * ROW_H);
		widgets++;
		addRenderableWidget(widget);
	}

	private void toggle(String key) {
		CycleButton<Boolean> button = CycleButton
				.onOffBuilder(LifepathConfig.getBoolean(LifepathConfig.CLIENT, key))
				.create(0, 0, WIDGET_W, WIDGET_H, name(key), (widget, value) -> save(key, value));
		button.setTooltip(tooltip(key));
		place(button);
	}

	private void choice(String key, List<String> options) {
		CycleButton<String> button = CycleButton
				.<String>builder(option -> Component.translatable(LANG + key + "." + option))
				.withValues(options)
				.withInitialValue(LifepathConfig.getString(LifepathConfig.CLIENT, key))
				.create(0, 0, WIDGET_W, WIDGET_H, name(key), (widget, value) -> save(key, value));
		button.setTooltip(tooltip(key));
		place(button);
	}

	private void slider(String key, double min, double max, double step) {
		StepSlider slider = new StepSlider(name(key), min, max, step,
				LifepathConfig.getDouble(LifepathConfig.CLIENT, key),
				value -> unsaved.put(key, value));
		slider.setTooltip(tooltip(key));
		place(slider);
	}

	private static Component name(String key) {
		return Component.translatable(LANG + key);
	}

	private static Tooltip tooltip(String key) {
		return Tooltip.create(Component.translatable(LANG + key + ".tooltip"));
	}

	private static void save(String key, @Nullable Object value) {
		String problem = LifepathConfig.update(LifepathConfig.CLIENT, key, value);
		if (problem != null) {
			LifepathMod.LOGGER.warn("could not save client.toml {}: {}", key, problem);
		}
	}

	private void saveSliders() {
		unsaved.forEach(HudOptionsScreen::save);
		unsaved.clear();
	}

	private void reset() {
		unsaved.clear();
		LifepathConfig.specs().get(LifepathConfig.CLIENT).entries()
				.forEach(entry -> save(entry.key(), null));
		rebuildWidgets();
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		boolean handled = super.mouseReleased(mouseX, mouseY, button);
		saveSliders();
		return handled;
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
		renderBackground(context);
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredString(font, title, width / 2, top() - 18, TITLE_COLOR);
	}

	/** Also covers sliders moved with the arrow keys. */
	@Override
	public void removed() {
		saveSliders();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	/** A slider that stops at round values and shows them. */
	private static final class StepSlider extends AbstractSliderButton {
		private final Component name;
		private final double min;
		private final double max;
		private final double step;
		private final Consumer<Double> moved;

		StepSlider(Component name, double min, double max, double step, double now,
				Consumer<Double> moved) {
			super(0, 0, WIDGET_W, WIDGET_H, Component.empty(),
					Math.max(0, Math.min(1, (now - min) / (max - min))));
			this.name = name;
			this.min = min;
			this.max = max;
			this.step = step;
			this.moved = moved;
			updateMessage();
		}

		private double current() {
			double steps = Math.round((min + value * (max - min)) / step);
			// Dividing keeps 1.05 from turning into 1.0500000000000003 in the file.
			return Math.round(steps * step * 100) / 100.0;
		}

		@Override
		protected void updateMessage() {
			setMessage(CommonComponents.optionNameValue(name, Component.literal(
					step < 1 ? String.format(Locale.ROOT, "%.2f", current())
							: Long.toString(Math.round(current())))));
		}

		@Override
		protected void applyValue() {
			moved.accept(current());
		}
	}
}
