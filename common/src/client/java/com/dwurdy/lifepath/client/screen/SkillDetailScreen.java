package com.dwurdy.lifepath.client.screen;

import com.dwurdy.lifepath.client.icon.ClientIcons;
import com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload;
import com.dwurdy.lifepath.network.s2c.SkillsSummaryPayload.SkillCard;
import com.dwurdy.lifepath.platform.ClientOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * M6-2 skill detail — level, rank, aptitude, bonuses, next milestone, decay
 * state in plain language, and the HOW TO IMPROVE statement. Read-only.
 */
@ClientOnly
public class SkillDetailScreen extends Screen {
	private static final int TEXT = 0xFFE0E0E0;
	private static final int ACCENT = 0xFF55FFFF;
	private static final int DIM = 0xFF909090;
	private static final int PANEL = 0xC0101015;
	private static final int PANEL_EDGE = 0xFF3A3A44;
	private static final int BAR_BG = 0xFF2A2A33;
	private static final int BAR_FG = 0xFF55AA55;
	private static final int PANEL_W = 240;
	/** Body band: rows show between the title above it and the back hint below it. */
	private static final int BODY_TOP = 18;
	private static final int BODY_BOTTOM = 14;
	private static final int LINE_H = 10;
	/** Text height with its shadow. */
	private static final int TEXT_H = 9;

	private final SkillCard card;
	private final Screen parent;
	private int scroll;
	/** Screen edges of the body band, set every render pass. */
	private int bodyTop;
	private int bodyBottom;
	private final WheelSteps wheel = new WheelSteps();

	public SkillDetailScreen(SkillCard card, Screen parent) {
		super(card.display().name());
		this.card = card;
		this.parent = parent;
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
		renderBackground(context, mouseX, mouseY, delta);
		int left = width / 2 - 120;
		int panelW = PANEL_W;
		// Content-driven height: bonus rows, milestone-effect rows, and wrapped
		// hint lines all grow the layout — a fixed panel overflows.
		int panelH = Math.min(height - 16, contentHeight());
		int top = Math.max(8, height / 2 - panelH / 2);
		context.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, PANEL_EDGE);
		context.fill(left - 3, top - 3, left + panelW + 3, top + panelH + 3, PANEL);
		// M26: tooltips are captured while rows render but drawn last,
		// same contract as SkillsScreen.
		List<FormattedCharSequence> tooltip = null;

		// M12-2: skill icon sits beside the centered title — zero vertical
		// cost, and an absent icon leaves just the title.
		int titleW = font.width(card.display().name());
		ClientIcons.resolve("skill", card.display().icon())
				.ifPresent(tex -> context.blit(tex,
						width / 2 - titleW / 2 - 20, top + 1,
						0, 0, 16, 16, 16, 16));
		context.drawCenteredString(font,
				GuiText.fit(font, card.display().name(), panelW - 16),
				width / 2, top + 4, ACCENT);
		// The panel caps at height-16 but content doesn't shrink. A row draws
		// only when all of it is inside the body band, so scrolling never
		// cuts text in half or paints over the title and the back hint.
		bodyTop = top + BODY_TOP;
		bodyBottom = top + panelH - BODY_BOTTOM;
		scroll = Math.min(scroll, contentHeight() - panelH);
		int y = top + 20 - scroll;

		// Level + rank + aptitude.
		y = line(context, left, y, Component.translatable(
				"screen.lifepath.skill.level_rank", card.progress().level(),
				Component.translatable("lifepath.rank." + card.display().rankKey())),
				TEXT);
		y = line(context, left, y, Component.translatable(
				"screen.lifepath.skill.aptitude", card.display().aptitude()), DIM);

		// XP progress + hover-precision numbers.
		int barY = y;
		double frac = card.progress().xpNeed() <= 0 ? 1.0
				: Math.min(1.0, card.progress().xpIn() / card.progress().xpNeed());
		if (shows(barY, 6)) {
			context.fill(left + 6, barY, left + panelW - 6, barY + 6, BAR_BG);
			context.fill(left + 6, barY, left + 6 + (int) ((panelW - 12) * frac),
					barY + 6, BAR_FG);
		}
		y += 9;
		y = line(context, left, y, card.progress().xpNeed() <= 0
				? Component.translatable("screen.lifepath.skill.maxed")
				: Component.translatable("screen.lifepath.skill.xp",
						(int) card.progress().xpIn(), (int) card.progress().xpNeed()),
				DIM);

		// M26: the numbers behind the current band — yield, quality, botch
		// chance, anvil cost — exactly what testers needed to verify, and
		// what players need to see the grind is worth it.
		SkillCard.BandStat cur = bandAt(card.details().bands(),
				card.details().bandThresholds(), card.progress().level());
		if (cur != null) {
			y = section(context, left, y + 4,
					Component.translatable("screen.lifepath.skill.odds"));
			y = oddsLines(context, left, y, cur);
		}
		if (!card.details().bonuses().isEmpty()) {
			y = section(context, left, y + 4,
					Component.translatable("screen.lifepath.skill.bonuses"));
			for (IdentitySummaryPayload.Entry b : card.details().bonuses()) {
				entryRow(context, left + 6, y, b, TEXT);
				// Bonus rows carry the same Entry payload as the roadmap —
				// hovering shows what the ability actually does.
				if (hovers(mouseX, mouseY, left, y)) {
					tooltip = entryTooltip(b);
				}
				y += 10;
			}
		}

		// Next milestone.
		if (card.details().nextMilestoneLevel() > 0) {
			y = section(context, left, y + 4,
					Component.translatable("screen.lifepath.skill.next_milestone"));
			String descKey = card.details().nextMilestoneText();
			Component milestone = descKey.isEmpty()
					? Component.translatable("screen.lifepath.skill.milestone_level",
							card.details().nextMilestoneLevel())
					: Component.translatable("screen.lifepath.skill.milestone",
							card.details().nextMilestoneLevel(),
							Component.translatable(descKey));
			y = line(context, left, y, milestone, TEXT);
			// M16: show WHAT the milestone unlocks — resolved names + icons,
			// same rendering contract as the bonuses block above.
			for (IdentitySummaryPayload.Entry effect : card.details()
					.nextMilestoneEffects()) {
				entryRow(context, left + 10, y, effect, DIM);
				if (hovers(mouseX, mouseY, left, y)) {
					tooltip = entryTooltip(effect);
				}
				y += 10;
			}
		}

		// M26: the level ladder — every milestone as a hoverable row. Reached
		// rows read plain, the next one glows, future rows dim; hovering any
		// row shows the band odds + unlocks + XP cost at that level.
		if (!card.details().roadmap().isEmpty()) {
			y = section(context, left, y + 4,
					Component.translatable("screen.lifepath.skill.roadmap"));
			for (SkillCard.MilestoneRow row : card.details().roadmap()) {
				boolean reached = row.level() <= card.progress().level();
				boolean isNext = row.level()
						== card.details().nextMilestoneLevel();
				int color = reached ? TEXT : isNext ? ACCENT : DIM;
				Component label = row.descKey().isEmpty()
						? Component.translatable(
								"screen.lifepath.skill.milestone_level",
								row.level())
						: Component.translatable(
								"screen.lifepath.skill.milestone", row.level(),
								Component.translatable(row.descKey()));
				text(context, GuiText.fit(font, label, panelW - 12), left + 6, y,
						color);
				if (hovers(mouseX, mouseY, left, y)) {
					tooltip = roadmapTooltip(row);
				}
				y += 10;
			}
		}

		// Decay in friendly terms.
		y = section(context, left, y + 4,
				Component.translatable("screen.lifepath.skill.decay"));
		y = line(context, left, y, decayText(card.progress()), DIM);

		// HOW TO IMPROVE — the load-bearing plain-language statement.
		y = section(context, left, y + 4,
				Component.translatable("screen.lifepath.skill.how_to_improve"));
		Component hint = card.display().improveHint();
		for (var wrapped : font.split(
				hint.getString().isEmpty()
						? Component.translatable("screen.lifepath.skill.no_hint")
						: hint,
				panelW - 12)) {
			text(context, wrapped, left + 6, y, TEXT);
			y += 10;
		}

		int maxScroll = contentHeight() - panelH;
		if (maxScroll > 0) {
			int trackH = bodyBottom - bodyTop;
			int thumbH = Math.max(10, trackH * panelH / contentHeight());
			int thumbY = bodyTop + (trackH - thumbH) * scroll / maxScroll;
			context.fill(left + panelW + 1, bodyTop, left + panelW + 3,
					bodyBottom, 0xFF2E2E36);
			context.fill(left + panelW + 1, thumbY, left + panelW + 3,
					thumbY + thumbH, 0xFF8A8A9A);
		}
		context.drawCenteredString(font,
				GuiText.fit(font, Component.translatable(
						"screen.lifepath.skill.back_hint"), panelW - 16),
				width / 2, top + panelH - 10, DIM);
		if (tooltip != null && !wheel.justMoved()) {
			context.renderTooltip(font, tooltip, mouseX, mouseY);
		}
	}

	/**
	 * Mirrors {@link #render}'s row math so the panel wraps the actual
	 * content — a fixed 190px overflows once bonuses and milestone-effect
	 * rows stack up.
	 */
	private int contentHeight() {
		int h = 20;                        // title band (rows start at top+20)
		h += 20;                           // level/rank + aptitude
		h += 9 + 10;                       // xp bar + caption
		if (bandAt(card.details().bands(), card.details().bandThresholds(),
				card.progress().level()) != null) {
			h += 15 + 10 * oddsLineCount(bandAt(card.details().bands(),
					card.details().bandThresholds(), card.progress().level()));
		}
		if (!card.details().bonuses().isEmpty()) {
			h += 15 + 10 * card.details().bonuses().size();
		}
		if (card.details().nextMilestoneLevel() > 0) {
			h += 15 + 10 + 10 * card.details().nextMilestoneEffects().size();
		}
		if (!card.details().roadmap().isEmpty()) {
			h += 15 + 10 * card.details().roadmap().size();
		}
		h += 15 + 10;                      // decay section + line
		h += 15;                           // how-to-improve header
		Component hint = card.display().improveHint();
		h += 10 * font.split(hint.getString().isEmpty()
				? Component.translatable("screen.lifepath.skill.no_hint")
				: hint, PANEL_W - 12).size();
		return h + BODY_BOTTOM;            // back-hint row + bottom padding
	}

	private Component decayText(SkillCard.Progress p) {
		long graceEnd = p.graceEndsEpochMs();
		if (graceEnd == com.dwurdy.lifepath.skill.SkillSummary.DECAY_DISABLED) {
			return Component.translatable("screen.lifepath.skill.decay_off");
		}
		if (p.level() == 0 || graceEnd == com.dwurdy.lifepath.skill
				.SkillSummary.NEVER_PRACTICED) {
			return Component.translatable("screen.lifepath.skill.decay_none");
		}
		if (p.protectedFloor() >= p.level()) {
			return Component.translatable("screen.lifepath.skill.decay_floored",
					p.protectedFloor());
		}
		long now = System.currentTimeMillis();
		if (now < graceEnd) {
			long hours = (graceEnd - now) / 3_600_000L;
			if (hours >= 48) {
				return Component.translatable("screen.lifepath.skill.decay_protected_days",
						hours / 24);
			}
			return Component.translatable("screen.lifepath.skill.decay_protected_hours",
					Math.max(1, hours));
		}
		return Component.translatable("screen.lifepath.skill.decay_active",
				p.protectedFloor());
	}

	/**
	 * The band stat row whose {@code [firstLevel, nextFirstLevel)} window
	 * contains {@code level}; null when the skill has no outcome rule.
	 */
	private static SkillCard.BandStat bandAt(List<SkillCard.BandStat> bands,
			List<Integer> thresholds, int level) {
		if (bands.isEmpty()) {
			return null;
		}
		// Band order is the fixed RankBands enum order; bandThresholds[i] is
		// the first level of bands[i].
		int idx = 0;
		for (int i = 0; i < thresholds.size() && i < bands.size(); i++) {
			if (level >= thresholds.get(i)) {
				idx = i;
			}
		}
		return bands.get(idx);
	}

	/** Count of odds lines {@link #oddsLines} will emit for {@code b}. */
	private static int oddsLineCount(SkillCard.BandStat b) {
		int n = 1;                                   // yield
		if (!b.qualityTier().isEmpty()) n++;
		if (b.failChance() > 0) n++;
		if (b.anvilCostMult() != 1.0) n++;
		if (b.signItems()) n++;
		if (b.junkChance() > 0) n++;
		return n;
	}

	/** Renders one band's odds as compact lines; returns the next y. */
	private int oddsLines(GuiGraphics context, int left, int y,
			SkillCard.BandStat b) {
		y = line(context, left, y, Component.translatable(
				"screen.lifepath.skill.odds.yield", fmt(b.outputMult())), DIM);
		if (!b.qualityTier().isEmpty()) {
			y = line(context, left, y, Component.translatable(
					"screen.lifepath.skill.odds.quality",
					Component.translatable("lifepath.quality." + b.qualityTier())),
					DIM);
		}
		if (b.failChance() > 0) {
			y = line(context, left, y, Component.translatable(
					"screen.lifepath.skill.odds.fail",
					(int) Math.round(b.failChance() * 100)), DIM);
		}
		if (b.anvilCostMult() != 1.0) {
			y = line(context, left, y, Component.translatable(
					"screen.lifepath.skill.odds.anvil", fmt(b.anvilCostMult())),
					DIM);
		}
		if (b.signItems()) {
			y = line(context, left, y, Component.translatable(
					"screen.lifepath.skill.odds.sign"), DIM);
		}
		if (b.junkChance() > 0) {
			y = line(context, left, y, Component.translatable(
					"screen.lifepath.skill.odds.junk",
					(int) Math.round(b.junkChance() * 100)), DIM);
		}
		return y;
	}

	/** Full transparency tooltip for a roadmap row (M26). */
	private List<FormattedCharSequence> roadmapTooltip(SkillCard.MilestoneRow row) {
		List<Component> lines = new ArrayList<>();
		boolean reached = row.level() <= card.progress().level();
		// Header: level + band name at that level.
		lines.add(Component.translatable("screen.lifepath.skill.tip.level",
				row.level(),
				Component.translatable("lifepath.rank."
						+ bandKeyAt(row.level()))));
		lines.add(reached
				? Component.translatable("screen.lifepath.skill.tip.reached",
						(int) Math.round(row.xpTotal()))
				: Component.translatable("screen.lifepath.skill.tip.xp",
						(int) Math.round(row.xpTotal()),
						(int) Math.max(0, Math.round(row.xpTotal()
								- card.progress().xpTotal()))));
		SkillCard.BandStat b = bandAt(card.details().bands(),
				card.details().bandThresholds(), row.level());
		if (b != null) {
			lines.add(Component.translatable("screen.lifepath.skill.odds.yield",
					fmt(b.outputMult())));
			if (!b.qualityTier().isEmpty()) {
				lines.add(Component.translatable(
						"screen.lifepath.skill.odds.quality",
						Component.translatable("lifepath.quality."
								+ b.qualityTier())));
			}
			if (b.failChance() > 0) {
				lines.add(Component.translatable(
						"screen.lifepath.skill.odds.fail",
						(int) Math.round(b.failChance() * 100)));
			}
			if (b.anvilCostMult() != 1.0) {
				lines.add(Component.translatable(
						"screen.lifepath.skill.odds.anvil",
						fmt(b.anvilCostMult())));
			}
			if (b.signItems()) {
				lines.add(Component.translatable(
						"screen.lifepath.skill.odds.sign"));
			}
		}
		List<FormattedCharSequence> out = new ArrayList<>();
		for (Component c : lines) {
			out.add(c.getVisualOrderText());
		}
		if (!row.effects().isEmpty()) {
			out.add(Component.translatable(
					"screen.lifepath.skill.tip.unlocks").getVisualOrderText());
			FormattedCharSequence indent = Component.literal("  ")
					.getVisualOrderText();
			for (IdentitySummaryPayload.Entry e : row.effects()) {
				out.add(Component.literal("· ").append(e.name())
						.getVisualOrderText());
				// Beta-10: the unlock's actual effect text — a milestone
				// name alone ("Stone Skin I") never said what it grants.
				if (!e.description().getString().isEmpty()) {
					for (var wrapped : font.split(e.description().copy()
							.withStyle(ChatFormatting.GRAY), 190)) {
						out.add(FormattedCharSequence.composite(indent,
								wrapped));
					}
				}
			}
		}
		return out;
	}

	/**
	 * Tooltip for a named effect row (Current bonuses, Next-milestone
	 * effects): bold name plus the entry's synced description — the same
	 * payload the roadmap tooltip renders under each unlock.
	 */
	private List<FormattedCharSequence> entryTooltip(
			IdentitySummaryPayload.Entry e) {
		List<FormattedCharSequence> out = new ArrayList<>();
		out.add(e.name().copy().withStyle(ChatFormatting.BOLD)
				.getVisualOrderText());
		if (!e.description().getString().isEmpty()) {
			out.addAll(font.split(e.description().copy()
					.withStyle(ChatFormatting.GRAY), 190));
		}
		return out;
	}

	/** Band translation key at {@code level} using server-sent thresholds. */
	private String bandKeyAt(int level) {
		String[] keys = {"untrained", "novice", "apprentice", "skilled",
				"expert", "master", "legendary"};
		List<Integer> t = card.details().bandThresholds();
		int idx = 0;
		for (int i = 0; i < t.size() && i < keys.length; i++) {
			if (level >= t.get(i)) {
				idx = i;
			}
		}
		return keys[idx];
	}

	private static String fmt(double v) {
		return v == Math.floor(v) ? Integer.toString((int) v)
				: String.format(java.util.Locale.ROOT, "%.2f", v)
						.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	/** True when a row of this height is fully inside the body band. */
	private boolean shows(int y, int h) {
		return y >= bodyTop && y + h <= bodyBottom;
	}

	/** True when the mouse is over a row the player can actually see. */
	private boolean hovers(int mouseX, int mouseY, int left, int y) {
		return shows(y, LINE_H) && mouseX >= left && mouseX <= left + PANEL_W
				&& mouseY >= y && mouseY < y + LINE_H;
	}

	private void text(GuiGraphics context, FormattedCharSequence text, int x,
			int y, int color) {
		if (shows(y, TEXT_H)) {
			context.drawString(font, text, x, y, color);
		}
	}

	/**
	 * One bonus or milestone unlock: its badge icon when the entry declares
	 * one, a bullet when not, so rows without art never look broken.
	 */
	private void entryRow(GuiGraphics context, int x, int y,
			IdentitySummaryPayload.Entry entry, int color) {
		int room = PANEL_W - 6 - x + (width / 2 - PANEL_W / 2);
		var icon = ClientIcons.resolve("ability", entry.icon());
		if (icon.isEmpty()) {
			text(context, GuiText.fit(font,
					Component.literal("· ").append(entry.name()), room),
					x, y + 1, color);
			return;
		}
		if (shows(y, LINE_H)) {
			// 9-arg form: 8x8 box sampling the full 16x16 sprite.
			context.blit(icon.get(), x, y + 1, 8, 8, 0, 0, 16, 16, 16, 16);
		}
		text(context, GuiText.fit(font, entry.name(), room - 11),
				x + 11, y + 1, color);
	}

	private int section(GuiGraphics context, int x, int y, Component label) {
		text(context, label.getVisualOrderText(), x, y, ACCENT);
		return y + 11;
	}

	private int line(GuiGraphics context, int x, int y, Component text, int color) {
		text(context, GuiText.fit(font, text, PANEL_W - 8), x + 6, y, color);
		return y + 10;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
			double horizontalAmount, double verticalAmount) {
		// Content beyond the panel scrolls; the panel itself never moves.
		int panelH = Math.min(height - 16, contentHeight());
		int max = Math.max(0, contentHeight() - panelH);
		if (max > 0) {
			scroll = Math.max(0, Math.min(max,
					scroll - wheel.steps(verticalAmount) * LINE_H));
		}
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		return GuiText.closesOnCharacterKey(this, keyCode, scanCode)
				|| super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
