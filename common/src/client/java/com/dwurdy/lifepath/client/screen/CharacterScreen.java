package com.dwurdy.lifepath.client.screen;

import com.dwurdy.lifepath.client.ability.ClientAbilityState;
import com.dwurdy.lifepath.client.character.ClientCharacterState;
import com.dwurdy.lifepath.client.icon.ClientIcons;
import com.dwurdy.lifepath.character.IdentitySummary;
import com.dwurdy.lifepath.client.selection.ClientSelectionState;
import com.dwurdy.lifepath.hud.AbilityTiers;
import com.dwurdy.lifepath.network.s2c.IdentitySummaryPayload;
import java.util.ArrayList;
import java.util.List;
import com.dwurdy.lifepath.platform.ClientOnly;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * M6-1 character screen — the identity hub ("what am I?"). Pure read model:
 * renders {@link ClientCharacterState}'s synced snapshot + resolved identity
 * summary; it sends nothing and mutates nothing (there is no C2S channel for
 * character state).
 *
 * <p>Hierarchy (TIMELINE §1.3): identity first, then abilities, then the
 * conditions, attunements and traits the character actually has.
 *
 * <p>M12-2: species/specialization render as icon + name hero rows and every
 * significant id (conditions/attunements/traits) carries its badge icon —
 * {@link ClientIcons} resolves declared texture → domain placeholder →
 * none, so rows keep working while final art is pending. Names stay visible
 * (icons augment, never replace); the species description moved to a hover
 * tooltip over its hero row to keep the default view identity-at-a-glance.
 *
 * <p>Abilities section: every owned ability renders with its icon; rows
 * whose trigger kind is ACTIVE are clickable and bind the ability key —
 * pressing it with nothing picked sends the server-side AUTO pick instead.
 * Passives render dimmed and are never offered as targets.
 */
@ClientOnly
public class CharacterScreen extends Screen {
	private static final int TEXT = 0xFFE0E0E0;
	private static final int ACCENT = 0xFF55FFFF;
	private static final int DIM = 0xFF909090;
	private static final int PANEL = 0xC0101015;
	private static final int PANEL_EDGE = 0xFF3A3A44;
	private static final int PANEL_W = 220;
	private static final int LINE_H = 11;
	/** Text height with its shadow. */
	private static final int TEXT_H = 9;

	/** Clickable active-ability rows, rebuilt every render pass. */
	private final List<AbilityRow> abilityRows = new ArrayList<>();
	/** Ability row under the cursor this frame — its tooltip renders after
	 *  all content so the box always lands on top. */
	private @Nullable AbilityTiers.Row hoveredAbility;
	/** Body scroll offset — content taller than the viewport scrolls under
	 *  the fixed title/key-hint chrome (Beta-10: the panel used to grow past
	 *  the screen and push the Skills tab off the bottom). */
	private int scroll;
	/** Screen edges of the scrolling body, set every render pass. */
	private int bodyTop;
	private int bodyBottom;
	private final WheelSteps wheel = new WheelSteps();

	/** The skills entry point — re-anchored under the panel each render so
	 *  growing/shrinking content never leaves it stranded or overlapped. */
	private net.minecraft.client.gui.components.Button skillsButton;

	/** M14: the selection picker's manual entry point — label follows the
	 *  still-outstanding choice (species → specialization → re-pick). */
	private net.minecraft.client.gui.components.Button selectionButton;

	/** Opens the player's own settings for HUD and messages. */
	private net.minecraft.client.gui.components.Button optionsButton;

	/** Hit rect for one clickable ability row (screen coordinates). */
	private record AbilityRow(String id, int x, int y, int w, int h) {}

	public CharacterScreen() {
		super(Component.translatable("screen.lifepath.character.title"));
	}

	@Override
	protected void init() {
		// Three buttons of 96, 96 and 34 with gaps of 6, centered.
		int rowLeft = width / 2 - 119;
		// M6-2: Skills entry point — the identity hub links to the skills list.
		skillsButton = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
				Component.translatable("screen.lifepath.character.skills_button"),
				b -> minecraft.setScreen(new SkillsScreen(this)))
				.bounds(rowLeft,
						panelTop() + panelHeight(
								ClientCharacterState.identity()) + 6,
						96, 18)
				.build());
		// M14: Choose… — opens the guided selection screen at whichever pick
		// is still outstanding; the screen requests a fresh catalog on open.
		selectionButton = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
				Component.translatable("screen.lifepath.character.choose_species"),
				b -> minecraft.setScreen(new SelectionScreen(selectionStep())))
				.bounds(rowLeft + 102,
						panelTop() + panelHeight(
								ClientCharacterState.identity()) + 6,
						96, 18)
				.build());
		optionsButton = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
				Component.translatable("screen.lifepath.character.options_button"),
				b -> minecraft.setScreen(new HudOptionsScreen(this)))
				.bounds(rowLeft + 204, skillsButton.getY(), 34, 18)
				.build());
	}

	/** Servers can switch species or specializations off; then nothing here asks for one. */
	private static boolean showsSpecies(IdentitySummaryPayload.IdentityCore core) {
		return !core.speciesName().getString().isEmpty()
				|| !ClientSelectionState.catalog().species().isEmpty();
	}

	private static boolean showsSpecialization(IdentitySummaryPayload.IdentityCore core) {
		return !core.specName().getString().isEmpty()
				|| !ClientSelectionState.catalog().specializations().isEmpty();
	}

	/** Which pick the Choose button should open on, in identity state. */
	private SelectionScreen.Step selectionStep() {
		IdentitySummaryPayload.IdentityCore core =
				ClientCharacterState.identity().identity();
		if (!showsSpecies(core)) {
			return SelectionScreen.Step.SPECIALIZATION;
		}
		return !core.speciesName().getString().isEmpty() && showsSpecialization(core)
				&& core.specName().getString().isEmpty()
				? SelectionScreen.Step.SPECIALIZATION
				: SelectionScreen.Step.SPECIES;
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
		renderBackground(context, mouseX, mouseY, delta);
		int left = width / 2 - 110;
		int panelW = PANEL_W;
		IdentitySummaryPayload id = ClientCharacterState.identity();
		IdentitySummaryPayload.IdentityCore core = id.identity();
		// The panel wraps measured content, but never past the viewport —
		// the Skills/Choose row below the panel must stay on screen, so
		// reserve its 24px strip. Excess content scrolls inside the body.
		int panelH = Math.min(height - 44, panelHeight(id));
		int top = Math.max(6, (height - 26 - panelH) / 2);
		scroll = Math.max(0, Math.min(scroll, panelHeight(id) - panelH));
		if (skillsButton != null) {
			skillsButton.setY(top + panelH + 6);
		}
		if (selectionButton != null) {
			selectionButton.setY(top + panelH + 6);
			selectionButton.visible = showsSpecies(core) || showsSpecialization(core);
			boolean specStep = selectionStep() == SelectionScreen.Step.SPECIALIZATION;
			selectionButton.setMessage(Component.translatable(specStep
					? core.specName().getString().isEmpty()
							? "screen.lifepath.character.choose_focus"
							: "screen.lifepath.character.view_focus"
					: core.speciesName().getString().isEmpty()
							? "screen.lifepath.character.choose_species"
							: "screen.lifepath.character.change_species"));
		}
		if (optionsButton != null) {
			optionsButton.setY(top + panelH + 6);
		}
		context.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, PANEL_EDGE);
		context.fill(left - 3, top - 3, left + panelW + 3, top + panelH + 3, PANEL);

		context.drawCenteredString(font,
				Component.translatable("screen.lifepath.character.title"),
				width / 2, top + 4, ACCENT);

		// Title band and key hint stay fixed while the body scrolls. A row
		// draws only when all of it is inside the body, so scrolling never
		// cuts text in half. Tooltips are captured while rows render and
		// drawn last.
		List<net.minecraft.util.FormattedCharSequence> deferredTip = null;
		int y = top + 22 - scroll;
		bodyTop = top + 16;
		bodyBottom = top + panelH - 16;

		// --- Species (the identity hero line) ---
		if (showsSpecies(core)) {
			y = section(context, left, y,
					Component.translatable("screen.lifepath.character.species"));
		}
		if (!showsSpecies(core)) {
			y -= 4; // no gap above the next section either
		} else if (core.speciesName().getString().isEmpty()) {
			y = line(context, left, y,
					Component.translatable("screen.lifepath.character.no_species"), DIM);
		} else {
			int rowTop = y;
			heroRow(context, left, rowTop, "species", core.speciesIcon(),
					core.speciesName());
			y = rowTop + 18;
			// M12-2: the description is displaced from the default view —
			// hover the hero row to read it (name stays always-on).
			if (!core.speciesDescription().getString().isEmpty() && mouseX >= left
					&& mouseX <= left + panelW && mouseY >= rowTop - 2
					&& mouseY <= rowTop + 16 && shows(rowTop - 1, 16)) {
				deferredTip = font.split(
						core.speciesDescription(), panelW - 8);
			}
			// The authored kit in the same "+"/"-" style as the selection
			// card — a species' non-ability rules (diet, mob neutrality)
			// otherwise read as "nothing" once the picker closes.
			for (Component kitLine : core.speciesKit()) {
				for (var wrapped : font.split(kitLine, panelW - 14)) {
					text(context, wrapped, left + 8, y, TEXT);
					y += 10;
				}
			}
		}

		// --- Specialization + starting focus ---
		boolean spec = showsSpecialization(core);
		if (spec) {
			y = section(context, left, y + 4,
					Component.translatable("screen.lifepath.character.specialization"));
		}
		if (!spec) {
			// Nothing to say about specializations on this server.
		} else if (core.specName().getString().isEmpty()) {
			y = line(context, left, y,
					Component.translatable("screen.lifepath.character.no_specialization"), DIM);
		} else {
			heroRow(context, left, y, "specialization", core.specIcon(),
					core.specName());
			y += 18;
			if (!id.specFocus().isEmpty()) {
				String focusNames = id.specFocus().stream()
						.map(e -> e.name().getString())
						.collect(java.util.stream.Collectors.joining(", "));
				y = line(context, left, y, Component.translatable(
						"screen.lifepath.character.focus", focusNames), DIM);
			}
		}
		// Before the pick only: a spec choice must never read as a lockout.
		if (spec && core.specName().getString().isEmpty()) {
			for (var wrapped : font.split(Component.translatable(
					"screen.lifepath.character.spec_note"), panelW - 8)) {
				text(context, wrapped, left + 6, y, DIM);
				y += 10;
			}
		}

		// --- Abilities: click an ACTIVE row to bind the ability key ---
		abilityRows.clear();
		hoveredAbility = null;
		if (!id.abilities().isEmpty()) {
			ResourceLocation selected = ClientAbilityState.selected();
			y = section(context, left, y + 4,
					Component.translatable("screen.lifepath.character.abilities"));
			int abilityIndex = 0;
			for (AbilityTiers.Row row : AbilityTiers.rows(id.abilities().values())) {
				IdentitySummaryPayload.AbilityEntry e = row.entry();
				// Nothing picked: the key fires the first active, so mark that.
				boolean sel = e.active() && (selected == null ? abilityIndex == 0
						: e.id().equals(selected.toString()));
				abilityIndex++;
				final int rowY = y;
				Component label = e.active()
						? (sel ? Component.literal("> ").append(e.name())
								: e.name())
						: Component.translatable(
								"screen.lifepath.character.ability_passive",
								e.name());
				iconRow(context, left, rowY, "ability", e.icon(), label,
						sel ? ACCENT : (e.active() ? TEXT : DIM));
				// Only visible rows are clickable/hoverable — a scrolled-out
				// row's screen rect would otherwise eat clicks meant for the
				// buttons below the panel.
				boolean rowVisible = shows(rowY, LINE_H);
				if (e.active() && rowVisible) {
					abilityRows.add(new AbilityRow(e.id(), left, rowY, panelW, 11));
				}
				if (rowVisible && mouseX >= left && mouseX < left + panelW
						&& mouseY >= rowY && mouseY < rowY + 11) {
					hoveredAbility = row;
				}
				y += 11;
			}
			if (showAbilitiesHint(id)) {
				// Wrapped, not clipped — a truncated hint teaches nothing.
				for (var wrapped : font.split(abilitiesHint(), panelW - 8)) {
					text(context, wrapped, left + 6, y, DIM);
					y += 10;
				}
			}
		}

		// --- Significant ids: conditions / attunements / traits ---
		y = listSection(context, left, y,
				"screen.lifepath.character.conditions", "condition",
				id.sections().getOrDefault(IdentitySummary.SECTION_CONDITIONS, List.of()));
		y = listSection(context, left, y,
				"screen.lifepath.character.attunements", "attunement",
				id.sections().getOrDefault(IdentitySummary.SECTION_ATTUNEMENTS, List.of()));
		y = listSection(context, left, y,
				"screen.lifepath.character.traits", "trait",
				id.sections().getOrDefault(IdentitySummary.SECTION_TRAITS, List.of()));

		// Scroll affordance — a 2px track + thumb on the panel edge, only
		// when content actually overflows.
		int contentH = panelHeight(id);
		if (contentH > panelH) {
			int trackTop = top + 16, trackH = panelH - 32;
			int thumbH = Math.max(10, trackH * panelH / contentH);
			int thumbY = trackTop + (trackH - thumbH) * scroll
					/ Math.max(1, contentH - panelH);
			context.fill(left + panelW + 1, trackTop, left + panelW + 3,
					trackTop + trackH, 0xFF2E2E36);
			context.fill(left + panelW + 1, thumbY, left + panelW + 3,
					thumbY + thumbH, 0xFF8A8A9A);
		}
		if (deferredTip != null && !wheel.justMoved()) {
			context.renderTooltip(font, deferredTip, mouseX, mouseY);
		}

		// M6-4: visible keybind hints — the ability key is never discoverable
		// otherwise. Shows the ACTUAL bound key, not a hardcoded letter.
		if (com.dwurdy.lifepath.client.LifepathClient.abilityKey != null
				&& activeCount(id) > 0) {
			context.drawCenteredString(font,
					GuiText.fit(font, Component.translatable(
							"screen.lifepath.character.key_hint",
							com.dwurdy.lifepath.client.LifepathClient
									.abilityKey.getTranslatedKeyMessage()),
							panelW - 8),
					width / 2, top + panelH - 14, DIM);
		}
		// Widgets draw last — Skills/Choose must sit above the panel.
		// Rendered explicitly rather than via super.render: Screen.render
		// calls renderBackground again, and the framebuffer blur pass would
		// smear everything drawn so far under it.
		skillsButton.render(context, mouseX, mouseY, delta);
		selectionButton.render(context, mouseX, mouseY, delta);
		optionsButton.render(context, mouseX, mouseY, delta);
		// Ability tooltip last of all — it must float above widgets too.
		if (hoveredAbility != null && !wheel.justMoved()) {
			renderAbilityTooltip(context, hoveredAbility, mouseX, mouseY);
		}
	}

	/** Hover card for an owned ability: bold name, kind tag, wrapped
	 *  description (empty for content that doesn't author one). */
	private void renderAbilityTooltip(GuiGraphics context,
			AbilityTiers.Row row, int mouseX, int mouseY) {
		IdentitySummaryPayload.AbilityEntry e = row.entry();
		List<net.minecraft.util.FormattedCharSequence> lines = new ArrayList<>();
		lines.add(e.name().copy().withStyle(ChatFormatting.BOLD)
				.getVisualOrderText());
		lines.add(Component.translatable(e.active()
						? "screen.lifepath.character.ability_kind.active"
						: "screen.lifepath.character.ability_kind.passive")
				.withStyle(ChatFormatting.GRAY).getVisualOrderText());
		if (!e.description().getString().isEmpty()) {
			lines.addAll(font.split(e.description(), 220));
		}
		if (row.tiers() > 1) {
			lines.addAll(font.split(Component.translatable(
					"screen.lifepath.character.ability_tiers", row.tiers() - 1)
					.withStyle(ChatFormatting.GRAY), 220));
		}
		context.renderTooltip(font, lines, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0) {
			for (AbilityRow row : abilityRows) {
				if (mouseY < panelTop() + viewHeight() - 16
						&& mouseX >= row.x() && mouseX < row.x() + row.w()
						&& mouseY >= row.y() && mouseY < row.y() + row.h()) {
					ResourceLocation picked = ResourceLocation.tryParse(row.id());
					if (picked != null) {
						ClientAbilityState.select(picked);
						return true;
					}
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
			double horizontalAmount, double verticalAmount) {
		// Content beyond the panel scrolls; the panel itself never moves.
		int panelH = Math.min(height - 44, panelHeight(ClientCharacterState.identity()));
		int max = Math.max(0, panelHeight(ClientCharacterState.identity()) - panelH);
		if (max > 0) {
			scroll = Math.max(0, Math.min(max,
					scroll - wheel.steps(verticalAmount) * LINE_H));
		}
		return true;
	}

	private int panelTop() {
		return Math.max(6, (height - 26 - Math.min(height - 44,
				panelHeight(ClientCharacterState.identity()))) / 2);
	}

	/**
	 * Measured content height so the panel wraps whatever sections exist —
	 * a fixed height either clipped rows or left the key hint floating over
	 * text. Mirrors the render flow line-for-line.
	 */
	private int panelHeight(IdentitySummaryPayload id) {
		IdentitySummaryPayload.IdentityCore core = id.identity();
		int h = 22;                              // title gap
		h += !showsSpecies(core) ? -4
				: 11 + (core.speciesName().getString().isEmpty() ? 11 : 18);
		// Kit lines wrap under the hero row — same wrap width as render.
		if (!core.speciesName().getString().isEmpty()) {
			for (Component kitLine : core.speciesKit()) {
				h += 10 * font.split(kitLine, PANEL_W - 14).size();
			}
		}
		if (showsSpecialization(core)) {
			h += 4 + 11 + (core.specName().getString().isEmpty() ? 11 : 18);
		}
		if (!core.specName().getString().isEmpty() && !id.specFocus().isEmpty()) {
			h += 11;
		}
		if (showsSpecialization(core) && core.specName().getString().isEmpty()) {
			h += 10 * font.split(Component.translatable(
					"screen.lifepath.character.spec_note"), PANEL_W - 8).size();
		}
		h += listHeight(id.sections().getOrDefault(
				IdentitySummary.SECTION_CONDITIONS, List.of()));
		h += listHeight(id.sections().getOrDefault(
				IdentitySummary.SECTION_ATTUNEMENTS, List.of()));
		h += listHeight(id.sections().getOrDefault(
				IdentitySummary.SECTION_TRAITS, List.of()));
		if (!id.abilities().isEmpty()) {
			h += 4 + 11 + 11 * AbilityTiers.rows(id.abilities().values()).size();
			if (showAbilitiesHint(id)) {
				// Mirrors the wrapped hint above — the panel must grow
				// with it or the key hint lands on the last rows.
				h += 10 * font.split(abilitiesHint(), PANEL_W - 8).size();
			}
		}
		return h + 28;                           // key hint + bottom pad
	}

	/** The part of the panel that fits on screen; the rest scrolls. */
	private int viewHeight() {
		return Math.min(height - 44, panelHeight(ClientCharacterState.identity()));
	}

	private static long activeCount(IdentitySummaryPayload id) {
		return id.abilities().values().stream()
				.filter(IdentitySummaryPayload.AbilityEntry::active).count();
	}

	/** How to choose only matters while there is a choice. */
	private static boolean showAbilitiesHint(IdentitySummaryPayload id) {
		return activeCount(id) > 1
				&& com.dwurdy.lifepath.client.LifepathClient.nextAbilityKey != null;
	}

	private static Component abilitiesHint() {
		return Component.translatable("screen.lifepath.character.abilities_hint",
				com.dwurdy.lifepath.client.LifepathClient.nextAbilityKey
						.getTranslatedKeyMessage());
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		return GuiText.closesOnCharacterKey(this, keyCode, scanCode)
				|| super.keyPressed(keyCode, scanCode, modifiers);
	}

	private static int listHeight(List<?> entries) {
		return entries.isEmpty() ? 0 : 4 + 11 + 11 * entries.size();
	}

	/** True when a row of this height is fully inside the scrolling body. */
	private boolean shows(int y, int h) {
		return y >= bodyTop && y + h <= bodyBottom;
	}

	private void text(GuiGraphics context, net.minecraft.util.FormattedCharSequence text,
			int x, int y, int color) {
		if (shows(y, TEXT_H)) {
			context.drawString(font, text, x, y, color);
		}
	}

	/** Species or specialization: a full-size icon with the name beside it. */
	private void heroRow(GuiGraphics context, int x, int y, String domain,
			String icon, Component name) {
		if (!shows(y - 1, 16)) {
			return;
		}
		ClientIcons.resolve(domain, icon).ifPresent(tex -> context.blit(tex,
				x + 6, y - 1, 0, 0, 16, 16, 16, 16));
		text(context, GuiText.fit(font, name, PANEL_W - 32), x + 26, y + 4, TEXT);
	}

	/** Ability, condition, attunement or trait: a small icon with its name. */
	private void iconRow(GuiGraphics context, int x, int y, String domain,
			String icon, Component name, int color) {
		if (!shows(y, LINE_H)) {
			return;
		}
		// 9-arg overload: draw box 10x10 sampling the whole 16x16 sprite
		// (the 8-arg form would crop, not scale).
		ClientIcons.resolve(domain, icon).ifPresent(tex -> context.blit(tex,
				x + 6, y, 10, 10, 0, 0, 16, 16, 16, 16));
		text(context, GuiText.fit(font, name, PANEL_W - 25), x + 19, y + 1, color);
	}

	private int section(GuiGraphics context, int x, int y, Component label) {
		text(context, label.getVisualOrderText(), x, y, ACCENT);
		return y + 11;
	}

	private int line(GuiGraphics context, int x, int y, Component text, int color) {
		text(context, GuiText.fit(font, text, PANEL_W - 8), x + 6, y, color);
		return y + 11;
	}

	private int listSection(GuiGraphics context, int x, int y, String key,
			String domain, List<IdentitySummaryPayload.Entry> entries) {
		if (entries.isEmpty()) {
			return y; // most characters have none: three "None" lines say nothing
		}
		y = section(context, x, y + 4, Component.translatable(key));
		for (IdentitySummaryPayload.Entry e : entries) {
			iconRow(context, x, y, domain, e.icon(), e.name(), TEXT);
			y += 11;
		}
		return y;
	}
}
