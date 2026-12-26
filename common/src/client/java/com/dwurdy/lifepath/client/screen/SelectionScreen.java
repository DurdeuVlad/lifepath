package com.dwurdy.lifepath.client.screen;

import com.dwurdy.lifepath.client.character.ClientCharacterState;
import com.dwurdy.lifepath.client.icon.ClientIcons;
import com.dwurdy.lifepath.client.platform.ClientPlatform;
import com.dwurdy.lifepath.client.selection.ClientSelectionState;
import com.dwurdy.lifepath.network.c2s.RequestSelectionCatalogPayload;
import com.dwurdy.lifepath.network.c2s.SelectMorphFormPayload;
import com.dwurdy.lifepath.network.c2s.SelectSpecializationPayload;
import com.dwurdy.lifepath.network.c2s.SelectSpeciesPayload;
import com.dwurdy.lifepath.network.s2c.SelectionCatalogPayload;
import com.dwurdy.lifepath.network.s2c.SelectionCatalogPayload.Entry;
import java.util.ArrayList;
import java.util.List;
import com.dwurdy.lifepath.platform.ClientOnly;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * M14 selection screen — the player-facing picker for species and
 * specialization (replaces {@code /lifepath species choose}).
 *
 * <p>Guided, not command-driven: the catalog arrives already resolved
 * server-side (names, descriptions, icons, "what you get" lines, and a
 * per-entry availability that knows the player's unlocks). Cards are
 * inspect-before-commit — click one to read what it grants, then Confirm
 * sends a C2S request the server re-validates; denials arrive in chat as
 * {@code selection_denied} feedback. Confirming species chains straight into
 * the specialization step when one is still pickable (TIMELINE onboarding:
 * species → focus → play).
 *
 * <p>Locked options stay visible but dimmed with a reason ("Requires
 * unlock", "Admin-only", "Already chosen") — hidden species only surface
 * once unlocked, per the catalog the server built.
 */
@ClientOnly
public class SelectionScreen extends Screen {
	public enum Step { SPECIES, MORPH_FORM, SPECIALIZATION }

	private static final int TEXT = 0xFFE0E0E0;
	private static final int ACCENT = 0xFF55FFFF;
	private static final int DIM = 0xFF909090;
	private static final int WARN = 0xFFFFAA55;
	private static final int PANEL = 0xC0101015;
	private static final int PANEL_EDGE = 0xFF3A3A44;
	private static final int CARD_EDGE = 0xFF4A4A55;
	private static final int CARD_SEL = 0xFF55FFFF;
	private static final int CARD_W = 150;
	private static final int CARD_H = 58;
	private static final int CARD_GAP = 6;
	private static final int COLS = 2;
	private static final int PANEL_W = COLS * CARD_W + CARD_GAP + 16;
	private static final int HEADER_H = 30;
	/** Buttons + padding — the footer is always at least this tall. */
	private static final int BUTTONS_H = 24;
	/** "What you get" label + up to 4 detail rows, shown only for a
	 *  selected card that actually has details — an empty selection never
	 *  reserves this space. */
	private static final int DETAILS_H = 14 + 4 * 10;
	private static final int SCROLLBAR_W = 4;
	/** Card body text runs smaller than the title — the "+/-" consequence
	 *  lines carry real information and truncating them at full size hid
	 *  most of it ("Learns smithing 35% fas…"). */
	private static final float CARD_BODY_SCALE = 0.7f;

	private Step step;
	/** This screen already sent an animal form; the identity sync may lag. */
	private boolean formSent;
	private int scroll;
	private boolean scrollbarDrag;
	/** Selected card id — resolved against the current catalog per frame so
	 *  a refresh (unlock landed, reload) can re-lock or drop a stale pick. */
	private @Nullable String selectedId;
	private Button confirmButton;
	/** Goes to the other list once both picks are made. */
	private Button switchButton;
	/** Description of the card under the cursor this frame — consumed by the
	 *  post-loop tooltip render so the box always lands above the grid. */
	private @Nullable Component hoveredDesc;
	private List<Component> hoveredDetails = List.of();
	/** True once Confirm fired for the final outstanding step — lets
	 *  {@link #onClose} pass while the server round-trip lands. A catalog
	 *  refresh (accepted or denied) resets it. */
	private boolean confirmPending;
	/** Last observed catalog instance — a new one means the server answered. */
	private @Nullable SelectionCatalogPayload lastCatalog;
	/** Frames left to flash the hint — set when Esc is blocked by a
	 *  mandatory pick. */
	private int blockedHintTicks;

	public SelectionScreen(Step step) {
		super(Component.translatable(switch (step) {
			case SPECIES -> "screen.lifepath.selection.species_title";
			case MORPH_FORM -> "screen.lifepath.selection.morph_title";
			case SPECIALIZATION -> "screen.lifepath.selection.spec_title";
		}));
		this.step = step;
	}

	@Override
	protected void init() {
		// Freshness at the moment of choice: the join push can be stale after
		// datapack reloads or mid-session unlocks — ask for a rebuild.
		if (minecraft != null && minecraft.player != null) {
			ClientPlatform.get().sendToServer(new RequestSelectionCatalogPayload());
		}
		// Reopening with a morph-capable species picked but no form lands
		// straight on the form step — the pick is still outstanding and the
		// species grid would only show locked cards.
		if (step != Step.MORPH_FORM && morphFormOwed()) {
			step = Step.MORPH_FORM;
		}
		skipMissingSpecies();
		int buttonY = panelTop() + panelHeight() - 24;
		confirmButton = addRenderableWidget(Button.builder(
				Component.translatable("screen.lifepath.selection.confirm"),
				b -> confirm())
				.bounds(width / 2 - 50, buttonY, 100, 18)
				.build());
		confirmButton.active = false;
		switchButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			step = step == Step.SPECIES ? Step.SPECIALIZATION : Step.SPECIES;
			selectedId = null;
			scroll = 0;
		}).bounds(width / 2 - PANEL_W / 2 + 6, buttonY, 96, 18).build());
		updateSwitchButton(buttonY);
	}

	/** A server without species starts at the specializations. */
	private void skipMissingSpecies() {
		SelectionCatalogPayload catalog = ClientSelectionState.catalog();
		if (step == Step.SPECIES && catalog.species().isEmpty()
				&& !catalog.specializations().isEmpty()) {
			step = Step.SPECIALIZATION;
		}
	}

	private void updateSwitchButton(int y) {
		SelectionCatalogPayload catalog = ClientSelectionState.catalog();
		switchButton.setY(y);
		switchButton.visible = step != Step.MORPH_FORM && !specOwed()
				&& !ClientCharacterState.identity().identity().speciesId().isEmpty()
				&& !catalog.species().isEmpty() && !catalog.specializations().isEmpty();
		switchButton.setMessage(Component.translatable(step == Step.SPECIES
				? "screen.lifepath.selection.show_specializations"
				: "screen.lifepath.selection.show_species"));
	}

	private static boolean specOwed() {
		return ClientCharacterState.identity().identity().specId().isEmpty();
	}

	/** Whether the flow goes on to the specializations after this step. */
	private static boolean specPickable() {
		return specOwed() && ClientSelectionState.catalog().specializations()
				.stream().anyMatch(e -> e.availability() == Entry.AVAILABLE);
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
		renderBackground(context, mouseX, mouseY, delta);
		// A fresh catalog means the server answered the last request — a
		// denial re-arms the close gate, an accepted pick clears it via the
		// outstanding check itself.
		SelectionCatalogPayload catalog = ClientSelectionState.catalog();
		if (catalog != lastCatalog) {
			lastCatalog = catalog;
			confirmPending = false;
			// init() ran before the fresh catalog landed — if the owed
			// form pick only shows now, jump to the step the same way.
			// Not after this screen sent a form: the catalog answers before
			// the identity sync does, and jumping back would strand the
			// player on a grid of "Already chosen" cards.
			if (step != Step.MORPH_FORM && !formSent && morphFormOwed()) {
				step = Step.MORPH_FORM;
				selectedId = null;
				scroll = 0;
			}
			skipMissingSpecies();
		}
		if (blockedHintTicks > 0) {
			blockedHintTicks--;
		}
		int left = width / 2 - PANEL_W / 2;
		int top = panelTop();
		int panelH = panelHeight();
		context.fill(left - 4, top - 4, left + PANEL_W + 4, top + panelH + 4, PANEL_EDGE);
		context.fill(left - 3, top - 3, left + PANEL_W + 3, top + panelH + 3, PANEL);

		context.drawCenteredString(font, stepTitle(), width / 2, top + 6, ACCENT);
		context.drawCenteredString(font,
				GuiText.fit(font, Component.translatable(
						"screen.lifepath.selection.pick_hint"), PANEL_W - 20),
				width / 2, top + 17, blockedHintTicks > 0 ? WARN : DIM);

		List<Entry> entries = entries();
		int gridTop = top + HEADER_H;
		int gridBottom = top + panelH - footerHeight(entries);
		if (entries.isEmpty()) {
			context.drawCenteredString(font, Component.translatable(
					"screen.lifepath.selection.empty"),
					width / 2, gridTop + (gridBottom - gridTop) / 2, DIM);
		} else {
			renderGrid(context, entries, left + 8, gridTop, gridBottom,
					mouseX, mouseY);
			renderScrollbar(context, left, gridTop, gridBottom);
		}

		renderFooter(context, left, gridBottom, entries, mouseX, mouseY);
		// Buttons ride the panel bottom so the collapsing footer never
		// leaves them floating over empty space.
		int buttonY = top + panelH - 22;
		confirmButton.setY(buttonY);
		// Widgets draw last — Confirm must sit above the panel/footer.
		// Rendered explicitly rather than via super.render: Screen.render
		// calls renderBackground again, and the framebuffer blur pass would
		// smear everything drawn so far (cards, title, footer) under it.
		confirmButton.render(context, mouseX, mouseY, delta);
		updateSwitchButton(buttonY);
		switchButton.render(context, mouseX, mouseY, delta);
	}

	/** Card grid: scrollable, scissored; locked entries dim with a reason line. */
	private void renderGrid(GuiGraphics context, List<Entry> entries, int gridLeft,
			int gridTop, int gridBottom, int mouseX, int mouseY) {
		hoveredDesc = null;
		hoveredDetails = List.of();
		context.enableScissor(0, gridTop, width, gridBottom);
		for (int i = 0; i < entries.size(); i++) {
			Entry e = entries.get(i);
			int x = gridLeft + (i % COLS) * (CARD_W + CARD_GAP);
			int y = gridTop + (i / COLS) * (CARD_H + CARD_GAP) - scroll;
			if (y + CARD_H <= gridTop || y >= gridBottom) {
				continue;
			}
			boolean available = e.availability() == Entry.AVAILABLE;
			boolean isSelected = e.id().equals(selectedId);
			boolean hovered = mouseX >= x && mouseX < x + CARD_W
					&& mouseY >= Math.max(y, gridTop) && mouseY < Math.min(y + CARD_H, gridBottom);
			int edge = isSelected ? CARD_SEL
					: available ? (hovered ? 0xFF8A8A9A : CARD_EDGE) : 0xFF2E2E36;
			context.fill(x - 1, y - 1, x + CARD_W + 1, y + CARD_H + 1, edge);
			context.fill(x, y, x + CARD_W, y + CARD_H, available ? PANEL : 0xC008080C);

			ClientIcons.resolve(domain(), e.icon())
					.ifPresent(tex -> context.blit(tex, x + 4, y + 4,
							0, 0, 16, 16, 16, 16));
			context.drawString(font,
					GuiText.fit(font, e.name(), CARD_W - 28),
					x + 24, y + 8, available ? TEXT : DIM);
			// Word-wrap (never mid-word) then cap at 4 rows; a clipped tail
			// gets "…" and the full text stays readable on hover.
			String descText = e.description().getString();
			List<String> desc = wrapPlain(descText, smallWidth());
			int dy = y + 20;
			// Locked cards paint a status line at the card's bottom edge —
			// a fourth body row would collide with it.
			int maxRows = available ? 4 : 3;
			if (descText.isEmpty()) {
				// No description (specializations) — the colored "+/-"
				// pros/cons ARE the card body, so the trade-off is visible
				// before the card is even selected.
				for (int i2 = 0; i2 < Math.min(maxRows, e.details().size()); i2++) {
					drawSmall(context,
							GuiText.fit(font, e.details().get(i2),
									smallWidth()),
							x + 5, dy, available ? DIM : 0xFF606068);
					dy += 8;
				}
			} else {
				for (int i2 = 0; i2 < Math.min(maxRows, desc.size()); i2++) {
					String row = desc.get(i2);
					if (i2 == maxRows - 1 && desc.size() > maxRows) {
						row = font.plainSubstrByWidth(row,
								smallWidth() - font.width("…")) + "…";
					}
					drawSmall(context, row, x + 5, dy,
							available ? DIM : 0xFF606068);
					dy += 8;
				}
			}
			if (!available) {
				context.drawString(font,
						GuiText.fit(font, Component.translatable(statusKey(e)),
								CARD_W - 10),
						x + 5, y + CARD_H - 11, WARN);
			}
			// The picked card is explained in the panel below, which its own
			// tooltip would cover.
			if (hovered && !isSelected) {
				hoveredDesc = e.description();
				hoveredDetails = e.details();
			}
		}
		context.disableScissor();
		// Tooltip drawn after the loop + scissor: rendering it mid-loop let
		// later cards paint their icon/text over it, and the grid scissor
		// clipped the tooltip frame (right-column hovers flip it onto
		// neighbouring cards, which is where the bleed-through showed).
		if (hoveredDesc != null && !hoveredDesc.getString().isEmpty()) {
			context.renderTooltip(font, font.split(hoveredDesc, 240),
					mouseX, mouseY);
		} else if (!hoveredDetails.isEmpty()) {
			// Spec cards have no description; a clipped "+/-" line would hide
			// part of the trade-off for good — hover shows the full list.
			context.renderTooltip(font,
					hoveredDetails.stream()
							.map(Component::getVisualOrderText).toList(),
					mouseX, mouseY);
		}
	}

	/** Text width budget for card body rows at {@link #CARD_BODY_SCALE}. */
	private int smallWidth() {
		return (int) ((CARD_W - 10) / CARD_BODY_SCALE);
	}

	private void drawSmall(GuiGraphics context,
			FormattedCharSequence text, int x, int y, int color) {
		context.pose().pushPose();
		context.pose().translate(x, y, 0);
		context.pose().scale(CARD_BODY_SCALE, CARD_BODY_SCALE, 1f);
		context.drawString(font, text, 0, 0, color);
		context.pose().popPose();
	}

	private void drawSmall(GuiGraphics context, Component text, int x, int y,
			int color) {
		context.pose().pushPose();
		context.pose().translate(x, y, 0);
		context.pose().scale(CARD_BODY_SCALE, CARD_BODY_SCALE, 1f);
		context.drawString(font, text, 0, 0, color);
		context.pose().popPose();
	}

	private void drawSmall(GuiGraphics context, String text, int x, int y,
			int color) {
		context.pose().pushPose();
		context.pose().translate(x, y, 0);
		context.pose().scale(CARD_BODY_SCALE, CARD_BODY_SCALE, 1f);
		context.drawString(font, text, 0, 0, color);
		context.pose().popPose();
	}

	/**
	 * The consequence strip: what the SELECTED card grants (green "+"
	 * strengths / red "-" weaknesses from the catalog, then ability lines),
	 * plus the spec permanence warning. Selection-gated rather than
	 * hover-gated — hover would resize the panel under the cursor — and the
	 * whole strip collapses when nothing is selected, so no empty region is
	 * ever reserved (M6-4 zero-confusion: consequences before commitment).
	 */
	private void renderFooter(GuiGraphics context, int left, int footerTop,
			List<Entry> entries, int mouseX, int mouseY) {
		Entry sel = selected(entries);
		int dy = footerTop + 4;
		if (sel != null && !sel.details().isEmpty()) {
			context.drawString(font, Component.translatable(
					"screen.lifepath.selection.details"), left + 8, dy, ACCENT);
			dy += 12;
			for (int i = 0; i < Math.min(4, sel.details().size()); i++) {
				context.drawString(font,
						GuiText.fit(font, sel.details().get(i), PANEL_W - 16),
						left + 8, dy, DIM);
				dy += 10;
			}
			if (sel.details().size() > 4) {
				context.drawString(font, Component.translatable(
						"screen.lifepath.selection.more", sel.details().size() - 4),
						left + 8, dy, DIM);
				dy += 10;
			}
			if (mouseX >= left && mouseX < left + PANEL_W
					&& mouseY >= footerTop && mouseY < dy) {
				List<FormattedCharSequence> all = new ArrayList<>(
						font.split(sel.description(), 240));
				sel.details().forEach(d -> all.addAll(font.split(d, 240)));
				context.renderTooltip(font, all, mouseX, mouseY);
			}
		}
		if (showsSpecWarning()) {
			// Directly under the details — the last thing read before
			// committing a one-time pick. Wrapped so longer translations
			// stay inside the panel instead of bleeding out.
			for (var line : font.split(Component.translatable(
					"screen.lifepath.selection.spec_warning"), PANEL_W - 16)) {
				context.drawCenteredString(font, line, width / 2, dy, WARN);
				dy += 10;
			}
		}
		confirmButton.active = sel != null && sel.availability() == Entry.AVAILABLE;
	}

	/** Only where the server really makes the pick permanent. */
	private boolean showsSpecWarning() {
		return step == Step.SPECIALIZATION && !ClientSelectionState.catalog()
				.morphSpecies().contains(SelectionCatalogPayload.SPEC_CAN_CHANGE);
	}

	/** Track + proportional thumb on the grid's right edge, only when the
	 *  list actually overflows — communicates both position and range. */
	private void renderScrollbar(GuiGraphics context, int left, int gridTop,
			int gridBottom) {
		int max = maxScroll(gridBottom - gridTop);
		if (max <= 0) {
			return;
		}
		int trackX = left + PANEL_W - 3 - SCROLLBAR_W;
		int gridH = gridBottom - gridTop;
		int contentH = gridH + max;
		int thumbH = Math.max(14, gridH * gridH / contentH);
		int thumbY = gridTop + (gridH - thumbH) * scroll / max;
		context.fill(trackX, gridTop, trackX + SCROLLBAR_W, gridBottom, 0x30FFFFFF);
		context.fill(trackX, thumbY, trackX + SCROLLBAR_W, thumbY + thumbH,
				scrollbarDrag ? 0xFFB0B0C0 : 0xFF7A7A8A);
	}

	/** The selected card resolved against the current catalog — null if the
	 *  refreshed list dropped it. */
	private @Nullable Entry selected(List<Entry> entries) {
		if (selectedId == null) {
			return null;
		}
		for (Entry e : entries) {
			if (e.id().equals(selectedId)) {
				return e;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0) {
			int gridTop = panelTop() + HEADER_H;
			int gridBottom = gridBottom();
			// Scrollbar grab wins over card hits — it lives in the grid's
			// right gutter.
			if (scrollbarHit(mouseX, mouseY, gridTop, gridBottom)) {
				scrollbarDrag = true;
				scrollTo(mouseY, gridTop, gridBottom);
				return true;
			}
			if (mouseY >= gridTop && mouseY < gridBottom) {
				int idx = cardIndexAt(mouseX, mouseY);
				List<Entry> entries = entries();
				if (idx >= 0 && idx < entries.size()) {
					Entry e = entries.get(idx);
					if (e.availability() == Entry.AVAILABLE) {
						selectedId = e.id();
					}
					return true;
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button,
			double dragX, double dragY) {
		if (scrollbarDrag) {
			scrollTo(mouseY, panelTop() + HEADER_H, gridBottom());
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		scrollbarDrag = false;
		return super.mouseReleased(mouseX, mouseY, button);
	}

	private boolean scrollbarHit(double mouseX, double mouseY, int gridTop,
			int gridBottom) {
		if (maxScroll(gridBottom - gridTop) <= 0
				|| mouseY < gridTop || mouseY >= gridBottom) {
			return false;
		}
		int trackX = width / 2 - PANEL_W / 2 + PANEL_W - 3 - SCROLLBAR_W;
		return mouseX >= trackX - 2 && mouseX < trackX + SCROLLBAR_W + 2;
	}

	/** Absolute cursor y → scroll offset, keeping the grabbed point of the
	 *  thumb under the cursor. */
	private void scrollTo(double mouseY, int gridTop, int gridBottom) {
		int gridH = gridBottom - gridTop;
		int max = maxScroll(gridH);
		if (max <= 0) {
			return;
		}
		int thumbH = Math.max(14, gridH * gridH / (gridH + max));
		scroll = (int) Math.max(0, Math.min(max,
				Math.round((mouseY - gridTop - thumbH / 2.0)
						* max / (gridH - thumbH))));
	}

	private int cardIndexAt(double mouseX, double mouseY) {
		int gridLeft = width / 2 - PANEL_W / 2 + 8;
		double relX = mouseX - gridLeft;
		int col = (int) (relX / (CARD_W + CARD_GAP));
		if (col < 0 || col >= COLS || relX - col * (CARD_W + CARD_GAP) >= CARD_W) {
			return -1;
		}
		int row = (int) ((mouseY - (panelTop() + HEADER_H) + scroll)
				/ (CARD_H + CARD_GAP));
		if (row < 0 || (mouseY - (panelTop() + HEADER_H) + scroll)
				- row * (CARD_H + CARD_GAP) >= CARD_H) {
			return -1;
		}
		return row * COLS + col;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
			double horizontalAmount, double verticalAmount) {
		int max = maxScroll(gridBottom() - (panelTop() + HEADER_H));
		scroll = (int) Math.max(0, Math.min(max, scroll - verticalAmount * 20));
		return true;
	}

	/**
	 * Sends the pick, then continues the guided flow: a species confirm
	 * chains into the specialization step while a spec is still pickable;
	 * otherwise the screen is done. Success feedback (species_assigned /
	 * spec_assigned) arrives via the sync diff — no optimistic state here.
	 */
	private void confirm() {
		Entry sel = selected(entries());
		if (sel == null || sel.availability() != Entry.AVAILABLE) {
			return;
		}
		ResourceLocation id = ResourceLocation.tryParse(sel.id());
		if (id == null) {
			return;
		}
		if (step == Step.SPECIES) {
			ClientPlatform.get().sendToServer(new SelectSpeciesPayload(id));
			// Morph-capable species get a second step: the one-time form
			// pick, using the same card grid (M-2).
			if (morphStepPending(sel)) {
				step = Step.MORPH_FORM;
				selectedId = null;
				scroll = 0;
				return;
			}
			if (specPickable()) {
				step = Step.SPECIALIZATION;
				selectedId = null;
				scroll = 0;
				return;
			}
		} else if (step == Step.MORPH_FORM) {
			ClientPlatform.get().sendToServer(new SelectMorphFormPayload(id));
			formSent = true;
			if (specPickable()) {
				step = Step.SPECIALIZATION;
				selectedId = null;
				scroll = 0;
				return;
			}
		} else {
			ClientPlatform.get().sendToServer(new SelectSpecializationPayload(id));
		}
		// Confirm counts as picking — let the closing pass while the server
		// round-trip resolves. A denial pushes a fresh catalog, which
		// re-arms the gate via the catalog watch in render().
		confirmPending = true;
		onClose();
	}

	/** The pick for the current step is still owed and the catalog actually
	 *  offers a pickable card — otherwise closing is allowed (nothing to
	 *  pick, or already picked). */
	private boolean pickOutstanding() {
		var core = ClientCharacterState.identity().identity();
		boolean unset = switch (step) {
			case SPECIES -> core.speciesId().isEmpty();
			case MORPH_FORM -> morphFormOwed();
			case SPECIALIZATION -> core.specId().isEmpty();
		};
		return unset && entries().stream()
				.anyMatch(e -> e.availability() == Entry.AVAILABLE);
	}

	/**
	 * True while the character's picked species is morph-capable but no
	 * form is locked in — the state that owns the MORPH_FORM step. The
	 * catalog's {@code morphSpecies} set carries the capability answer
	 * (server-resolved); the identity payload carries the picked form.
	 */
	private boolean morphFormOwed() {
		var identity = ClientCharacterState.identity();
		String speciesId = identity.identity().speciesId();
		return !speciesId.isEmpty()
				&& identity.morph().formId().isEmpty()
				&& ClientSelectionState.catalog().morphSpecies().contains(speciesId);
	}

	/** Just-confirmed species needs a form pick before the spec chain. */
	private boolean morphStepPending(Entry species) {
		SelectionCatalogPayload catalog = ClientSelectionState.catalog();
		return catalog.morphSpecies().contains(species.id())
				&& catalog.morphForms().stream()
						.anyMatch(e -> e.availability() == Entry.AVAILABLE);
	}

	@Override
	public void onClose() {
		// Mandatory onboarding: no "decide later" — while a pick is owed the
		// screen stays up; Esc flashes the hint instead of closing.
		if (pickOutstanding() && !confirmPending) {
			blockedHintTicks = 40;
			return;
		}
		minecraft.setScreen(null);
	}

	private List<Entry> entries() {
		SelectionCatalogPayload catalog = ClientSelectionState.catalog();
		return switch (step) {
			case SPECIES -> catalog.species();
			case MORPH_FORM -> catalog.morphForms();
			case SPECIALIZATION -> catalog.specializations();
		};
	}

	private String domain() {
		return switch (step) {
			case SPECIES -> "species";
			case MORPH_FORM -> "morph";
			case SPECIALIZATION -> "specialization";
		};
	}

	private Component stepTitle() {
		return Component.translatable(switch (step) {
			case SPECIES -> "screen.lifepath.selection.species_title";
			case MORPH_FORM -> "screen.lifepath.selection.morph_title";
			case SPECIALIZATION -> "screen.lifepath.selection.spec_title";
		});
	}

	/** Greedy word wrap on plain text. font.split can't be used here: it
	 *  returns FormattedCharSequence rows which can't be re-measured as
	 *  strings to mark a capped tail with "…". */
	private List<String> wrapPlain(String text, int width) {
		List<String> out = new java.util.ArrayList<>();
		for (String para : text.split("\n")) {
			String rest = para.strip();
			while (!rest.isEmpty()) {
				int idx = font.getSplitter().plainIndexAtWidth(rest, width,
						net.minecraft.network.chat.Style.EMPTY);
				String head;
				if (idx <= 0) {
					head = font.plainSubstrByWidth(rest, width);
				} else {
					head = rest.substring(0, idx);
					// plainIndexAtWidth is char-precise, not word-aware —
					// back off to the last space so a word never splits.
					if (idx < rest.length() && !Character.isWhitespace(
							rest.charAt(idx))) {
						int space = head.lastIndexOf(' ');
						if (space > 0) {
							head = head.substring(0, space);
						}
					}
				}
				if (head.isEmpty()) {
					break;
				}
				out.add(head.strip());
				rest = rest.substring(head.length()).strip();
			}
		}
		return out;
	}

	private String statusKey(Entry e) {
		return switch (e.availability()) {
			case Entry.NEEDS_UNLOCK -> "screen.lifepath.selection.locked_unlock";
			case Entry.ADMIN_ONLY -> "screen.lifepath.selection.locked_admin";
			case Entry.ALREADY_CHOSEN -> "screen.lifepath.selection.locked_chosen";
			default -> "screen.lifepath.selection.locked_unavailable";
		};
	}

	/** Footer height is content-driven: buttons always, the details strip
	 *  only when a selected card has lines, the permanence warning only on
	 *  the spec step — an empty selection never reserves space for it. */
	private int footerHeight(List<Entry> entries) {
		int h = BUTTONS_H;
		Entry sel = selected(entries);
		if (sel != null && !sel.details().isEmpty()) {
			h += 12 + Math.min(4, sel.details().size()) * 10
					+ (sel.details().size() > 4 ? 10 : 0) + 4;
		}
		if (showsSpecWarning()) {
			h += font.split(Component.translatable(
					"screen.lifepath.selection.spec_warning"),
					PANEL_W - 16).size() * 10 + 4;
		}
		return h;
	}

	private int gridBottom() {
		return panelTop() + panelHeight() - footerHeight(entries());
	}

	private int maxScroll(int gridH) {
		int rows = (entries().size() + COLS - 1) / COLS;
		return Math.max(0, rows * (CARD_H + CARD_GAP) - CARD_GAP - gridH);
	}

	private int panelHeight() {
		return Math.min(height - 16, HEADER_H + 3 * (CARD_H + CARD_GAP)
				+ footerHeight(entries()));
	}

	private int panelTop() {
		return Math.max(8, (height - panelHeight()) / 2);
	}
}
