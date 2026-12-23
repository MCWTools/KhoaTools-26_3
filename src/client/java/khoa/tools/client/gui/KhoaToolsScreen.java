package khoa.tools.client.gui;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import com.mojang.blaze3d.platform.InputConstants;

import khoa.tools.client.KhoaApiStatus;
import khoa.tools.KhoaTools;
import khoa.tools.api.KhoaGuiTheme;
import khoa.tools.client.config.KhoaCategories;
import khoa.tools.client.config.KhoaCommandBinds;
import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.config.KhoaKeybinds;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.client.feature.KhoaFeatures;
import khoa.tools.client.gui.picker.ItemPickerScreen;
import khoa.tools.setting.Setting;

/**
 * /khoatools GUI: two tabs (ClientsideTools / ServersideTools), a search bar and a 2-column grid of cards.
 * Click a card = activate the feature (green while active). Click its Config button = description + settings.
 * Everything is generic: it only reads {@link KhoaFeature}, so new modules show up by
 * themselves once they are registered in KhoaFeatures.
 * The background is fully transparent and the game keeps running behind it. Esc closes the whole GUI.
 */
public final class KhoaToolsScreen extends Screen {
	private static final int GAP = 6;
	private static final int TAB_Y = 28; // room above the tabs for the KhoaTools title
	private static final int TAB_H = 20;
	private static final int TAB_W = 112;

	/** Colours and painting of the GUI, refreshed every frame (an addon may change them). */
	private KhoaGuiTheme theme = KhoaGuiTheme.current();

	private enum Tab {
		CLIENT("ClientsideTools");

		final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	/** One entry in the grid, built from either kind of feature. */
	private record Card(String id, String name, String description, List<Setting> settings, Runnable click, BooleanSupplier active, boolean cheat) {
		boolean matches(String query) {
			return query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)
				|| id.toLowerCase(Locale.ROOT).contains(query) || description.toLowerCase(Locale.ROOT).contains(query);
		}
	}

	private record Row(Setting setting, int y, int height, EditBox box, EditBox box2) {
	}

	/** Config screen: the DROPDOWN row whose list is currently open (null = none). */
	private Row openDropdown;

	/** When the GUI was opened, for the open animation (see {@link GuiAnim}). */
	private final long openedAt = System.currentTimeMillis();

	private Tab tab = Tab.CLIENT;
	private String searchText = "";
	private double scroll;
	/** Config screen: how far the settings are scrolled, the top of the scrolling area and the full height of the settings. */
	private double configScroll;
	private int cfgTop;
	private int configContentH;
	private Card configCard;
	/** Config screen: the Keybind button was clicked and the next key press is the new keybind (Esc = None). */
	private boolean waitingKey;
	/** Config screen: a KEYBIND row waiting for its key (Esc = None). */
	private Row waitingRow;
	private int keybindY;
	/** Config screen: Command row (extra /command for this feature). pendingCommand != null = typed but not applied yet. */
	private int commandY;
	private EditBox commandBox;
	private String pendingCommand;
	private int pendingTicks;

	private EditBox search;
	private final List<Row> rows = new ArrayList<>();

	/** Number boxes apply their value when they lose focus (click away, Enter, tab change or closing), not on every keystroke. */
	private static final class IntField {
		final EditBox box;
		final Setting setting;
		String text;
		boolean dirty;

		IntField(EditBox box, Setting setting) {
			this.box = box;
			this.setting = setting;
		}
	}

	private final List<IntField> intFields = new ArrayList<>();

	private void commitInts(boolean force) {
		for (IntField f : intFields) {
			if (f.dirty && (force || !f.box.isFocused())) {
				f.dirty = false;
				try {
					f.setting.setInt(Integer.parseInt(f.text));
				} catch (NumberFormatException ignored) {
					// empty, just "-" or too long: keep the previous value
				}
			}
		}
	}

	private int frameW;
	private int frameX;
	private int listTop;
	private int listBottom;

	public KhoaToolsScreen() {
		super(Component.literal("KhoaTools"));
	}

	/** Passive: standing in a nether portal normally closes every screen; this one may be opened and stays open. */
	@Override
	public boolean isAllowedInPortal() {
		return true;
	}

	// ------------------------------------------------------------------ data

	private List<Card> cards() {
		List<Card> out = new ArrayList<>();
		String query = searchText.trim().toLowerCase(Locale.ROOT);
		for (KhoaFeature f : KhoaFeatures.visible()) {
			Card card = new Card(f.id(), f.displayName(), f.description(), f.settings(), () -> f.activate(this.minecraft), f::isActive, f.isIllegal());
			if (card.matches(query)) {
				out.add(card);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ pins

	private static final String PIN_KEY = "pinned";
	private static final int HEADER_H = 14;

	/** Pinned feature ids, the most recently pinned first. Loaded once, written on every change. */
	private final List<String> pinned = new ArrayList<>(KhoaConfig.getStringList(GuiAnim.SECTION, PIN_KEY));

	/** An item of the list: a card or a section header, at its resting place (x relative to the frame, y inside the scrolled content). */
	private record Placed(Card card, String key, String label, int index, int x, int y) {
	}

	private record Layout(List<Placed> items, int height) {
	}

	/** Where each item is drawn right now (it eases towards its resting place, which is what makes a pinned card fly). */
	private final java.util.Map<String, float[]> animPos = new java.util.HashMap<>();
	private long lastAnimNs;

	private void togglePin(String id) {
		if (!pinned.remove(id)) {
			pinned.add(0, id);
		}
		KhoaConfig.putStringList(GuiAnim.SECTION, PIN_KEY, pinned);
	}

	/**
	 * Pinned cards first (newest pin first) under a "Pinned" header, then the others under "Not Pinned". The headers only exist
	 * while something is pinned (and, for "Not Pinned", while something is not).
	 */
	private Layout buildLayout() {
		List<Card> all = cards();
		List<Card> top = new ArrayList<>();
		for (String id : pinned) {
			for (Card c : all) {
				if (c.id().equals(id)) {
					top.add(c);
					break;
				}
			}
		}
		List<Card> rest = new ArrayList<>(all);
		rest.removeAll(top);
		List<Placed> items = new ArrayList<>();
		int[] index = { 0 };
		int y = 0;
		if (!top.isEmpty()) {
			y = section(items, "h:pinned", "Pinned", top, y, index);
			if (!rest.isEmpty()) {
				items.add(new Placed(null, "h:rest", "Not Pinned", -1, 0, y));
				y += HEADER_H;
			}
		}
		List<Card> fixed = new ArrayList<>(); // the Gui and Setting cards stay first whatever the sort
		for (Card c : rest) {
			if (c.id().equals("gui") || c.id().equals("setting")) {
				fixed.add(c);
			}
		}
		rest.removeAll(fixed);
		y = section(items, null, null, fixed, y, index);
		Comparator<Card> byName = Comparator.comparing(c -> c.name().toLowerCase(Locale.ROOT));
		switch (GuiSort.get()) {
			case GuiSort.NAME_AZ -> {
				rest.sort(byName);
				y = section(items, null, null, rest, y, index);
			}
			case GuiSort.NAME_ZA -> {
				rest.sort(byName.reversed());
				y = section(items, null, null, rest, y, index);
			}
			case GuiSort.LEGIT_FIRST, GuiSort.CHEAT_FIRST -> {
				List<Card> legit = new ArrayList<>();
				List<Card> cheat = new ArrayList<>();
				for (Card c : rest) {
					(c.cheat() ? cheat : legit).add(c);
				}
				cheat.sort(byName); // cheat tools ignore the user's categories: one "Cheat" group, by name
				if (GuiSort.get() == GuiSort.LEGIT_FIRST) {
					y = categorySections(items, legit, y, index);
					y = section(items, "h:cheat", "Cheat", cheat, y, index);
				} else {
					y = section(items, "h:cheat", "Cheat", cheat, y, index);
					y = categorySections(items, legit, y, index);
				}
			}
			default -> y = categorySections(items, rest, y, index);
		}
		return new Layout(items, Math.max(0, y - GAP));
	}

	/** One header (when {@code label} is not null) and the cards under it. */
	private int section(List<Placed> items, String key, String label, List<Card> cards, int y, int[] index) {
		if (cards.isEmpty()) {
			return y;
		}
		if (label != null) {
			items.add(new Placed(null, key, label, -1, 0, y));
			y += HEADER_H;
		}
		y = placeGrid(items, cards, y, index[0]);
		index[0] += cards.size();
		return y;
	}

	/** The user's categories in creation order, then "Other" for the rest (no headers at all while no category has a card). */
	private int categorySections(List<Placed> items, List<Card> cards, int y, int[] index) {
		List<Card> left = new ArrayList<>(cards);
		boolean any = false;
		for (String name : KhoaCategories.names()) {
			List<Card> in = new ArrayList<>();
			for (String id : KhoaCategories.ids(name)) {
				for (Card c : left) {
					if (c.id().equals(id)) {
						in.add(c);
						break;
					}
				}
			}
			if (in.isEmpty()) {
				continue;
			}
			left.removeAll(in);
			y = section(items, "h:cat:" + name, name, in, y, index);
			any = true;
		}
		return section(items, "h:other", any ? "Other" : null, left, y, index);
	}

	private int placeGrid(List<Placed> items, List<Card> cards, int startY, int firstIndex) {
		int cw = cardW();
		int ch = cardH();
		for (int k = 0; k < cards.size(); k++) {
			Card c = cards.get(k);
			items.add(new Placed(c, "c:" + c.id(), null, firstIndex + k, (k % 2) * (cw + GAP), startY + (k / 2) * (ch + GAP)));
		}
		return startY + ((cards.size() + 1) / 2) * (ch + GAP);
	}

	/** Moves every item's drawn position a step towards its resting place. */
	private void stepAnimation(Layout layout) {
		long now = System.nanoTime();
		float dt = lastAnimNs == 0 ? 0 : Math.min(0.1F, (now - lastAnimNs) / 1e9F);
		lastAnimNs = now;
		float k = 1 - (float) Math.exp(-dt * 12);
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (Placed p : layout.items()) {
			seen.add(p.key());
			float[] pos = animPos.get(p.key());
			if (pos == null) {
				animPos.put(p.key(), new float[] { p.x(), p.y() });
			} else if (!GuiAnim.enabled()) {
				pos[0] = p.x();
				pos[1] = p.y();
			} else {
				pos[0] += (p.x() - pos[0]) * k;
				pos[1] += (p.y() - pos[1]) * k;
				if (Math.abs(p.x() - pos[0]) < 0.5F && Math.abs(p.y() - pos[1]) < 0.5F) {
					pos[0] = p.x();
					pos[1] = p.y();
				}
			}
		}
		animPos.keySet().retainAll(seen); // an item that disappeared (search) starts at its place when it comes back
	}

	private boolean moving(Placed p) {
		float[] pos = animPos.get(p.key());
		return pos != null && (pos[0] != p.x() || pos[1] != p.y());
	}

	/** A small push pin (head, body, flange, needle) with its top left corner at (x, y). */
	private static void drawPin(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x + 1, y, x + 6, y + 2, color);
		g.fill(x + 2, y + 2, x + 5, y + 5, color);
		g.fill(x, y + 5, x + 7, y + 6, color);
		g.fill(x + 3, y + 6, x + 4, y + 10, 0xFFDDDDDD);
	}

	// ------------------------------------------------------------------ layout

	private int cardW() {
		return (frameW - GAP) / 2;
	}

	/** Height = 20% of the card width (never smaller than 28 so the text and the button fit). */
	private int cardH() {
		return Math.max(28, Math.round(cardW() * 0.2F));
	}

	private void layout() {
		frameW = Math.min(this.width - 24, 520);
		frameX = (this.width - frameW) / 2;
		listTop = TAB_Y + TAB_H + 8;
		listBottom = this.height - 12;
	}

	private double maxScroll() {
		return Math.max(0, buildLayout().height() - (listBottom - listTop));
	}

	// ------------------------------------------------------------------ widgets

	@Override
	protected void init() {
		commitCommand(); // typed but not applied yet (window resized)
		this.clearWidgets();
		commitInts(true); // a tab change must not lose a number that is still being edited
		this.intFields.clear();
		this.rows.clear();
		waitingRow = null;
		layout();
		commandBox = null;
		if (configCard == null) {
			int searchX = frameX + 2 * TAB_W + 2 * GAP;
			int searchW = Math.max(60, frameX + frameW - searchX);
			search = new EditBox(this.font, searchX, TAB_Y, searchW, TAB_H, Component.literal("Search"));
			search.setHint(Component.literal("Search..."));
			search.setMaxLength(48);
			search.setValue(searchText);
			search.setResponder(value -> {
				searchText = value;
				scroll = 0;
			});
			this.addRenderableWidget(search);
		} else {
			buildConfigRows();
			double max = maxConfigScroll();
			if (configScroll > max) { // the window got taller: build again at the new, smaller scroll
				configScroll = max;
				this.clearWidgets();
				this.intFields.clear();
				this.rows.clear();
				buildConfigRows();
			}
		}
	}

	private double maxConfigScroll() {
		return Math.max(0, configContentH - (this.height - 6));
	}

	private void buildConfigRows() {
		openDropdown = null;
		picking = null;
		int descLines = this.font.split(Component.literal(configCard.description()), frameW).size();
		cfgTop = TAB_Y + TAB_H + 12 + descLines * 11 + 6;
		int y = TAB_Y + TAB_H + 12 + descLines * 11 + 14 - (int) configScroll;
		int controlW = 120;
		int controlX = frameX + frameW - controlW - 8;
		keybindY = y;
		for (Setting setting : configCard.settings()) {
			if (!setting.isVisible()) {
				continue;
			}
			int labelW = controlX - frameX - 24;
			int lines = Math.max(1, Math.min(3, this.font.split(Component.literal(setting.description), labelW).size()));
			int h = Math.max(30, 14 + lines * 11 + 6);
			int textBoxY = y + 14 + lines * 11 + 4;
			if (setting.type == Setting.Type.TEXT) {
				h = 14 + lines * 11 + 4 + 70 + 6; // title + description + a 70px box
			}
			if (setting.type == Setting.Type.PAIR) {
				h = Math.max(h, 42); // room for the Yaw/Pitch captions above the two boxes
			}
			EditBox box = null;
			EditBox box2 = null;
			if (setting.type == Setting.Type.INT || setting.type == Setting.Type.STRING) {
				final Setting current = setting;
				box = new EditBox(this.font, controlX, y + (h - 18) / 2, controlW, 18, Component.literal(setting.label)) {
					@Override
					public void insertText(String text) {
						if (current.type == Setting.Type.STRING && current.pasteHook != null && current.pasteHook.test(text)) {
							KhoaToolsScreen.this.rebuildWidgets(); // the hook changed other boxes too
							return;
						}
						super.insertText(text);
					}
				};
				final EditBox field = box;
				if (setting.type == Setting.Type.INT) {
					boolean negative = setting.min < 0;
					field.setMaxLength(9);
					field.setValue(String.valueOf(setting.getInt()));
					final IntField intField = new IntField(field, setting);
					this.intFields.add(intField);
					field.setResponder(value -> {
						String clean = digitsOnly(value, negative);
						if (!clean.equals(value)) {
							field.setValue(clean); // calls this responder again with the clean text
							return;
						}
						intField.text = clean;
						intField.dirty = !clean.isEmpty() && !clean.equals("-");
					});
				} else {
					field.setMaxLength(64);
					field.setValue(setting.getString());
					field.setResponder(setting::setString);
				}
				this.addRenderableWidget(field);
			} else if (setting.type == Setting.Type.COLOR) {
				final EditBox field = new EditBox(this.font, controlX + 24, y + (h - 18) / 2, controlW - 24, 18, Component.literal(setting.label));
				field.setMaxLength(9);
				field.setValue(hex(setting.getColor()));
				field.setResponder(value -> {
					Integer argb = parseHex(value);
					if (argb != null && argb != setting.getColor()) {
						setting.setColor(argb);
					}
				});
				box = field;
				this.addRenderableWidget(field);
			} else if (setting.type == Setting.Type.DECIMAL) {
				box = decimalBox(controlX, y + (h - 18) / 2, controlW, setting.dmin < 0, setting.getDecimal(), setting::setDecimal, setting.label);
			} else if (setting.type == Setting.Type.PAIR) {
				box = decimalBox(controlX, y + 18, 56, true, setting.getDecimal(), setting::setDecimal, setting.labelA);
				box2 = decimalBox(controlX + 64, y + 18, 56, true, setting.getDecimal2(), setting::setDecimal2, setting.labelB);
			} else if (setting.type == Setting.Type.TEXT) {
				MultiLineEditBox area = MultiLineEditBox.builder().setX(frameX + 8).setY(textBoxY)
					.setPlaceholder(Component.literal("Type here...")).build(this.font, frameW - 16, 70, Component.literal(setting.label));
				area.setCharacterLimit(1000);
				area.setValue(setting.getString());
				area.setValueListener(setting::setString);
				this.addRenderableWidget(area);
			} else if (setting.type == Setting.Type.SLIDER) {
				this.addRenderableWidget(new IntSlider(controlX, y + (h - 20) / 2, controlW, 20, setting));
			}
			rows.add(new Row(setting, y, h, box, box2));
			y += h + 4;
		}
		keybindY = y; // Keybind row sits under the last setting
		commandY = keybindY + 34; // Command row sits under the Keybind row
		commandBox = new EditBox(this.font, controlX, commandY + 6, controlW, 18, Component.literal("Command"));
		commandBox.setMaxLength(48);
		commandBox.setHint(Component.literal("e.g. " + configCard.id()));
		commandBox.setValue(KhoaCommandBinds.get(configCard.id()));
		commandBox.setResponder(value -> {
			pendingCommand = value; // applied after a short pause, on Enter, on Back or when the screen closes
			pendingTicks = 0;
		});
		pendingCommand = null;
		this.addRenderableWidget(commandBox);
		configContentH = commandY + 30 + (int) configScroll + 6;
		for (GuiEventListener child : this.children()) { // widgets that are scrolled out of the area are hidden
			if (child instanceof net.minecraft.client.gui.components.AbstractWidget w) {
				boolean inView = w.getY() >= cfgTop && w.getY() + w.getHeight() <= this.height;
				w.visible = inView;
				w.active = inView && w.active;
			}
		}
	}

	/** Saves the typed command names and creates / hides the aliases right now. */
	private void commitCommand() {
		if (pendingCommand == null || configCard == null || commandBox == null) {
			return;
		}
		String text = pendingCommand;
		pendingCommand = null;
		KhoaCommandBinds.tell(KhoaCommandBinds.set(configCard.id(), text));
		String clean = KhoaCommandBinds.get(configCard.id());
		if (!clean.equals(commandBox.getValue()) && !commandBox.isFocused()) {
			commandBox.setValue(clean); // show what was really saved (lower case, valid names only)
			pendingCommand = null;
		}
	}

	@Override
	public void tick() {
		super.tick();
		commitInts(false);
		if (pendingCommand != null && ++pendingTicks >= 40) {
			commitCommand();
		}
	}

	@Override
	public void removed() {
		commitInts(true);
		commitCommand();
		super.removed();
	}

	private EditBox decimalBox(int x, int y, int w, boolean allowNegative, double initial, DoubleConsumer set, String name) {
		EditBox field = new EditBox(this.font, x, y, w, 18, Component.literal(name));
		field.setMaxLength(12);
		field.setValue(BigDecimal.valueOf(initial).stripTrailingZeros().toPlainString());
		field.setResponder(value -> {
			String clean = decimalOnly(value, allowNegative);
			if (!clean.equals(value)) {
				field.setValue(clean); // calls this responder again with the clean text
				return;
			}
			try {
				set.accept(Double.parseDouble(clean));
			} catch (NumberFormatException ignored) {
				// "", "-" or "." while typing: keep the previous value
			}
		});
		this.addRenderableWidget(field);
		return field;
	}

	/** Digits, at most one '.', and one leading '-' when allowed. */
	private static String decimalOnly(String value, boolean allowNegative) {
		StringBuilder sb = new StringBuilder();
		boolean dot = false;
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c >= '0' && c <= '9' || (c == '.' && !dot) || (allowNegative && c == '-' && sb.isEmpty())) {
				dot |= c == '.';
				sb.append(c);
			}
		}
		return sb.toString();
	}

	/** Vanilla slider widget bound to an INT/SLIDER setting (min..max, whole numbers). */
	private static final class IntSlider extends AbstractSliderButton {
		private final Setting setting;

		IntSlider(int x, int y, int w, int h, Setting setting) {
			super(x, y, w, h, Component.empty(), (setting.getInt() - setting.min) / (double) Math.max(1, setting.max - setting.min));
			this.setting = setting;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			if (setting != null) {
				setMessage(Component.literal(String.valueOf(setting.getInt())));
			}
		}

		@Override
		protected void applyValue() {
			int v = setting.min + (int) Math.round(this.value * (setting.max - setting.min));
			setting.setInt(v);
			this.value = (v - setting.min) / (double) Math.max(1, setting.max - setting.min); // snap to whole numbers
		}
	}

	/** Number boxes cannot take letters: everything but digits (and one leading '-' when allowed) is dropped. */
	private static String digitsOnly(String value, boolean allowNegative) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c >= '0' && c <= '9' || (allowNegative && c == '-' && sb.isEmpty())) {
				sb.append(c);
			}
		}
		return sb.toString();
	}

	// ------------------------------------------------------------------ render

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		theme = KhoaGuiTheme.current();
		pollKeyCapture();
		renderTitle(graphics);
		if (configCard == null) {
			renderList(graphics, mouseX, mouseY);
		} else {
			renderConfig(graphics, mouseX, mouseY);
		}
		super.extractRenderState(graphics, mouseX, mouseY, partialTick); // the EditBoxes
		if (configCard != null && picking != null) {
			graphics.nextStratum();
			renderColorPicker(graphics);
		}
		if (configCard != null && openDropdown != null) {
			graphics.nextStratum(); // draw the open list above the boxes and sliders of the rows below
			renderDropdownList(graphics, mouseX, mouseY);
		}
	}

	/** "KhoaTools" in bold green at the top left of the frame, so it is clear whose GUI this is. */
	private void renderTitle(GuiGraphicsExtractor g) {
		float top = GuiAnim.topBar(elapsed());
		if (top <= 0.02F) {
			return;
		}
		Component title = Component.literal(theme.titleText).withStyle(net.minecraft.ChatFormatting.BOLD);
		int y = (TAB_Y - 8) / 2;
		g.text(this.font, title, frameX + 1, y + 1, GuiAnim.fade(0xFF000000, top));
		g.text(this.font, title, frameX, y, GuiAnim.fade(theme.title, top));
	}

	private long elapsed() {
		return System.currentTimeMillis() - openedAt;
	}

	/** How many cards fit on screen (caps the animation delay of cards further down). */
	private int visibleCap() {
		return ((listBottom - listTop) / (cardH() + GAP) + 1) * 2;
	}

	private void renderList(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		float top = GuiAnim.topBar(elapsed());
		if (search != null) {
			search.setAlpha(top);
		}
		for (Tab t : Tab.values()) {
			int x = tabX(t);
			boolean selected = t == tab;
			boolean hover = inside(mouseX, mouseY, x, TAB_Y, TAB_W, TAB_H);
			g.fill(x, TAB_Y, x + TAB_W, TAB_Y + TAB_H, GuiAnim.fade(selected ? theme.tabSelected : (hover ? theme.tabHover : theme.tab), top));
			if (selected) {
				g.fill(x, TAB_Y + TAB_H - 2, x + TAB_W, TAB_Y + TAB_H, GuiAnim.fade(theme.accent, top));
			}
			if (top > 0.02F) {
				g.centeredText(this.font, t.label, x + TAB_W / 2, TAB_Y + (TAB_H - 8) / 2, GuiAnim.fade(selected ? theme.text : theme.textDim, top));
			}
		}

		Layout layout = buildLayout();
		scroll = Math.max(0, Math.min(scroll, Math.max(0, layout.height() - (listBottom - listTop))));
		if (layout.items().isEmpty()) {
			String message = "Nothing found.";
			g.centeredText(this.font, message, this.width / 2, listTop + 20, theme.textDim);
			return;
		}
		if (scrub && Math.abs(scrubTarget - scroll) > 0.5) {
			scroll += (scrubTarget - scroll) * 0.35; // the list glides to the category under the scroll bar
		}
		stepAnimation(layout);

		g.enableScissor(0, listTop, this.width, listBottom); // full width: cards may slide in from the sides
		for (Placed p : layout.items()) {
			if (p.card() == null) {
				float[] pos = animPos.get(p.key());
				int hy = listTop - (int) scroll + Math.round(pos[1]);
				if (hy + HEADER_H >= listTop && hy <= listBottom) {
					int tw = this.font.width(p.label());
					g.text(this.font, p.label(), frameX + 2, hy + 2, GuiAnim.fade(theme.header, top));
					g.fill(frameX + tw + 8, hy + 6, frameX + frameW, hy + 7, GuiAnim.fade(theme.headerLine, top));
				}
			}
		}
		for (int pass = 0; pass < 2; pass++) { // cards that are flying are drawn last, on top of the resting ones
			for (Placed p : layout.items()) {
				if (p.card() != null && moving(p) == (pass == 1)) {
					drawCard(g, p, mouseX, mouseY);
				}
			}
		}
		g.disableScissor();
		drawListBar(g, layout, mouseX, mouseY);
	}

	// ------------------------------------------------------------------ list scroll bar (Ctrl + drag = jump between categories)

	private static final int BAR_W = 4;
	private boolean dragBar;
	/** Ctrl was held when the bar was grabbed: dragging picks a category instead of scrolling. */
	private boolean scrub;
	private int scrubIndex;
	private double scrubTarget;
	/** 0..1: where the bar itself sits while scrubbing (it follows the mouse, it never snaps to a category). */
	private double scrubFrac;

	private int barX() {
		return frameX + frameW + 3;
	}

	/** The headers the scroll bar can jump to (not "Not Pinned": it is only a divider). */
	private List<Placed> headers(Layout layout) {
		List<Placed> out = new ArrayList<>();
		for (Placed p : layout.items()) {
			if (p.card() == null && !p.key().equals("h:rest")) {
				out.add(p);
			}
		}
		return out;
	}

	private double listMax(Layout layout) {
		return Math.max(0, layout.height() - (listBottom - listTop));
	}

	private void drawListBar(GuiGraphicsExtractor g, Layout layout, int mouseX, int mouseY) {
		double max = listMax(layout);
		if (max <= 0) {
			return;
		}
		int trackH = listBottom - listTop;
		int barH = Math.max(20, (int) (trackH * (double) trackH / (trackH + max)));
		int barY = listTop + (int) ((trackH - barH) * (scrub ? scrubFrac : Math.min(1.0, scroll / max)));
		int x = barX();
		boolean hot = dragBar || inside(mouseX, mouseY, x - 3, listTop, BAR_W + 8, trackH);
		g.fill(x, listTop, x + BAR_W, listBottom, theme.scrollTrack);
		g.fill(x, barY, x + BAR_W, barY + barH, scrub ? 0xE0FFD866 : hot ? 0xE0DDDDDD : theme.scrollThumb);
		if (!scrub) {
			return;
		}
		List<Placed> heads = headers(layout);
		int n = heads.size();
		if (n == 0) {
			return;
		}
		int widest = 0;
		for (Placed h : heads) {
			widest = Math.max(widest, this.font.width(h.label()));
		}
		int panelW = (int) (widest * 1.25F) + 10;
		g.fill(x - panelW - 4, listTop, x - 2, listBottom, 0x40000000); // thin, light backing: the cards stay readable
		for (int i = 0; i < n; i++) {
			double d = Math.abs(i - scrubIndex);
			float size = (float) (0.8 + 0.5 * Math.exp(-d * d * 0.8)); // small text; the nearest category grows, its neighbours a little
			int ly = listTop + (int) ((i + 0.5) * trackH / n);
			int color = i == scrubIndex ? 0xFFFFD866 : d == 1 ? 0xFFCCCCCC : 0xFF888888;
			g.pose().pushMatrix();
			g.pose().translate(x - 6, ly);
			g.pose().scale(size, size);
			g.text(this.font, heads.get(i).label(), -this.font.width(heads.get(i).label()), -4, color);
			g.pose().popMatrix();
		}
	}

	/** Mouse at height {@code my} on the bar: scroll proportionally, or (Ctrl) pick the category line under it. */
	private void moveBar(double my) {
		Layout layout = buildLayout();
		double max = listMax(layout);
		int trackH = listBottom - listTop;
		if (scrub) {
			List<Placed> heads = headers(layout);
			if (heads.isEmpty()) {
				return;
			}
			int n = heads.size();
			int barH = Math.max(20, (int) (trackH * (double) trackH / (trackH + max)));
			scrubFrac = Math.max(0, Math.min(1, (my - listTop - barH / 2.0) / Math.max(1, trackH - barH)));
			int best = 0; // the category line nearest to the mouse
			double bestD = Double.MAX_VALUE;
			for (int i = 0; i < n; i++) {
				double dist = Math.abs(listTop + (i + 0.5) * trackH / n - my);
				if (dist < bestD) {
					bestD = dist;
					best = i;
				}
			}
			scrubIndex = best;
			scrubTarget = Math.max(0, Math.min(max, heads.get(scrubIndex).y()));
		} else {
			int barH = Math.max(20, (int) (trackH * (double) trackH / (trackH + max)));
			double frac = (my - listTop - barH / 2.0) / Math.max(1, trackH - barH);
			scroll = Math.max(0, Math.min(max, frac * max));
		}
	}

	private void drawCard(GuiGraphicsExtractor g, Placed p, int mouseX, int mouseY) {
		Card card = p.card();
		int cw = cardW();
		int ch = cardH();
		float e = GuiAnim.card(p.index(), 2, visibleCap(), elapsed()); // a card that has not started stays invisible however the list is scrolled
		if (e <= 0.01F) {
			return;
		}
		float[] pos = animPos.get(p.key());
		int col = p.x() > 0 ? 1 : 0;
		int x = frameX + Math.round(pos[0]) + GuiAnim.offsetX(col, 2, e);
		int y = listTop - (int) scroll + Math.round(pos[1]) + GuiAnim.offsetY(col, 2, e); // follows the scroll
		if (y + ch < listTop || y > listBottom) {
			return;
		}
		boolean isPinned = pinned.contains(card.id());
		boolean active = card.active().getAsBoolean();
		boolean inList = mouseY >= listTop && mouseY < listBottom;
		boolean hover = e >= 1 && inList && inside(mouseX, mouseY, x, y, cw, ch);
		g.fill(x, y, x + cw, y + ch, GuiAnim.fade(active ? (hover ? theme.cardActiveHover : theme.cardActive) : (hover ? theme.cardHover : theme.card), e));
		theme.paintCard(g, x, y, cw, ch, e);
		border(g, x, y, x + cw, y + ch, GuiAnim.fade(active ? theme.outlineActive : theme.outline, e));

		int bw = configButtonW(cw);
		int bh = Math.min(ch - 10, 20);
		int bx = x + cw - bw - 5;
		int by = y + (ch - bh) / 2;
		boolean overButton = e >= 1 && inList && inside(mouseX, mouseY, bx, by, bw, bh);
		g.fill(bx, by, bx + bw, by + bh, GuiAnim.fade(overButton ? theme.buttonHover : theme.button, e));
		border(g, bx, by, bx + bw, by + bh, GuiAnim.fade(overButton ? theme.buttonOutlineHover : theme.buttonOutline, e));
		g.centeredText(this.font, "Config", bx + bw / 2, by + (bh - 8) / 2, GuiAnim.fade(theme.buttonText, e));

		int textX = x + 8;
		if (isPinned) {
			drawPin(g, x + 4, y + 3, GuiAnim.fade(theme.pin, e));
			textX = x + 16;
		} else if (hover && (InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT))) {
			drawPin(g, x + 4, y + 3, GuiAnim.fade(0x80FFFFFF, e)); // Shift + click would pin it
			textX = x + 16;
		}
		String name = this.font.plainSubstrByWidth(card.name(), bx - textX - 6);
		g.text(this.font, name, textX, y + (ch - 8) / 2, GuiAnim.fade(theme.text, e));
	}

	private void renderConfig(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		boolean overBack = inside(mouseX, mouseY, frameX, TAB_Y, 60, TAB_H);
		g.fill(frameX, TAB_Y, frameX + 60, TAB_Y + TAB_H, overBack ? theme.buttonHover : theme.button);
		border(g, frameX, TAB_Y, frameX + 60, TAB_Y + TAB_H, overBack ? theme.buttonOutlineHover : theme.buttonOutline);
		g.centeredText(this.font, "< Back", frameX + 30, TAB_Y + (TAB_H - 8) / 2, theme.buttonText);
		g.text(this.font, configCard.name(), frameX + 70, TAB_Y + (TAB_H - 8) / 2, configCard.active().getAsBoolean() ? theme.accent : theme.text);

		int y = TAB_Y + TAB_H + 12;
		for (FormattedCharSequence line : this.font.split(Component.literal(configCard.description()), frameW)) {
			g.text(this.font, line, frameX, y, theme.textDim);
			y += 11;
		}

		g.enableScissor(0, cfgTop, this.width, this.height);
		for (Row row : rows) {
			Setting s = row.setting();
			rowBox(g, row.y(), row.height());
			g.text(this.font, s.label, frameX + 8, row.y() + 6, theme.text);
			int controlX = frameX + frameW - 128;
			int labelW = controlX - frameX - 24;
			int dy = row.y() + 18;
			int shown = 0;
			for (FormattedCharSequence line : this.font.split(Component.literal(s.description), labelW)) {
				if (shown++ == 3) {
					break;
				}
				g.text(this.font, line, frameX + 8, dy, theme.textDim);
				dy += 11;
			}
			if (s.type == Setting.Type.COLOR) {
				int bx = controlX;
				int by = row.y() + (row.height() - 18) / 2;
				checker(g, bx, by, 18, 18);
				g.fill(bx, by, bx + 18, by + 18, s.getColor());
				border(g, bx, by, bx + 18, by + 18, picking == row ? theme.text : theme.outline);
			}
			if (s.type == Setting.Type.BOOL) {
				int bx = frameX + frameW - 8 - 16;
				int by = row.y() + (row.height() - 16) / 2;
				boolean on = s.getBool();
				g.fill(bx, by, bx + 16, by + 16, 0xA0000000);
				border(g, bx, by, bx + 16, by + 16, on ? theme.accent : 0xFF999999);
				if (on) {
					g.fill(bx + 4, by + 4, bx + 12, by + 12, theme.accent);
				}
			} else if (s.type == Setting.Type.PAIR) {
				g.text(this.font, s.labelA, controlX, row.y() + 6, theme.textDim);
				g.text(this.font, s.labelB, controlX + 64, row.y() + 6, theme.textDim);
			} else if (s.type == Setting.Type.KEYBIND) {
				int bx = frameX + frameW - 128;
				int by = row.y() + (row.height() - 18) / 2;
				boolean waiting = waitingRow == row;
				boolean hover = inside(mouseX, mouseY, bx, by, 120, 18);
				g.fill(bx, by, bx + 120, by + 18, waiting ? 0xA0806010 : (hover ? theme.cardHover : theme.card));
				border(g, bx, by, bx + 120, by + 18, waiting ? 0xFFFFCC33 : theme.outline);
				String text = waiting ? "[ Waiting ]" : "[ " + KhoaKeybinds.keyName(s.getInt()) + " ]";
				g.text(this.font, text, bx + (120 - this.font.width(text)) / 2, by + 5, theme.text);
			} else if (s.type == Setting.Type.ACTION || s.type == Setting.Type.CHOICE || s.type == Setting.Type.DROPDOWN
				|| s.type == Setting.Type.ITEM_LIST) {
				int bx = frameX + frameW - 128;
				int by = row.y() + (row.height() - 18) / 2;
				boolean dropdown = s.type == Setting.Type.DROPDOWN;
				boolean hover = inside(mouseX, mouseY, bx, by, 120, 18) && (openDropdown == null || openDropdown == row);
				g.fill(bx, by, bx + 120, by + 18, hover || (dropdown && openDropdown == row) ? theme.cardHover : theme.card);
				border(g, bx, by, bx + 120, by + 18, dropdown && openDropdown == row ? theme.text : theme.outline);
				String text = s.type == Setting.Type.ACTION ? s.getString()
					: s.type == Setting.Type.ITEM_LIST ? "Edit list (" + s.getList().size() + ")" : s.options.get(s.getChoice());
				if (dropdown) {
					text = this.font.plainSubstrByWidth(text, 120 - 22);
					g.text(this.font, text, bx + 6, by + 5, theme.text);
					g.text(this.font, openDropdown == row ? "^" : "v", bx + 120 - 12, by + 5, theme.textDim);
				} else {
					g.text(this.font, text, bx + (120 - this.font.width(text)) / 2, by + 5, theme.text);
				}
			}
		}
		renderKeybindRow(g, mouseX, mouseY);
		renderCommandRow(g);
		g.disableScissor();
		double max = maxConfigScroll();
		if (max > 0) { // scroll bar
			int trackH = this.height - cfgTop - 6;
			int barH = Math.max(20, (int) (trackH * (double) trackH / (trackH + max)));
			int barY = cfgTop + (int) ((trackH - barH) * configScroll / max);
			int bx = frameX + frameW + 3;
			g.fill(bx, cfgTop, bx + 3, cfgTop + trackH, theme.scrollTrack);
			g.fill(bx, barY, bx + 3, barY + barH, theme.scrollThumb);
		}
	}

	private static final int DROPDOWN_ITEM_H = 16;

	/** x, y, w, h of the open list of a DROPDOWN row: under its button, or above it when there is no room below. */
	private int[] dropdownRect(Row row) {
		int n = row.setting().options.size();
		int h = n * DROPDOWN_ITEM_H + 2;
		int bx = frameX + frameW - 128;
		int by = row.y() + (row.height() - 18) / 2;
		int y = by + 18;
		if (y + h > this.height - 2) {
			y = Math.max(2, by - h);
		}
		return new int[] { bx, y, 120, h };
	}

	private void renderDropdownList(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Setting s = openDropdown.setting();
		int[] r = dropdownRect(openDropdown);
		g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], theme.popup);
		border(g, r[0], r[1], r[0] + r[2], r[1] + r[3], theme.text);
		for (int i = 0; i < s.options.size(); i++) {
			int iy = r[1] + 1 + i * DROPDOWN_ITEM_H;
			boolean hover = inside(mouseX, mouseY, r[0] + 1, iy, r[2] - 2, DROPDOWN_ITEM_H);
			if (hover) {
				g.fill(r[0] + 1, iy, r[0] + r[2] - 1, iy + DROPDOWN_ITEM_H, theme.popupHover);
			}
			g.text(this.font, this.font.plainSubstrByWidth(s.options.get(i), r[2] - 12), r[0] + 6, iy + 4,
				i == s.getChoice() ? theme.accent : theme.text);
		}
	}

	/** Click while a dropdown list is open: pick the option under the mouse, or just close it. Always consumed. */
	private boolean clickOpenDropdown(double mx, double my, int button) {
		Row row = openDropdown;
		openDropdown = null;
		if (button != InputConstants.MOUSE_BUTTON_LEFT) {
			return true;
		}
		int[] r = dropdownRect(row);
		if (inside(mx, my, r[0] + 1, r[1] + 1, r[2] - 2, r[3] - 2)) {
			int index = (int) ((my - (r[1] + 1)) / DROPDOWN_ITEM_H);
			if (index >= 0 && index < row.setting().options.size()) {
				row.setting().setChoice(index);
				refreshRows();
			}
		}
		return true;
	}

	private void renderCommandRow(GuiGraphicsExtractor g) {
		int h = 30;
		rowBox(g, commandY, h);
		g.text(this.font, "Command", frameX + 8, commandY + 6, theme.text);
		g.text(this.font, "Extra /command, same arguments. Several: separate with spaces.", frameX + 8, commandY + 18, theme.textDim);
	}

	private void renderKeybindRow(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int h = 30;
		rowBox(g, keybindY, h);
		g.text(this.font, "Keybind", frameX + 8, keybindY + 6, theme.text);
		g.text(this.font, "Key that runs / toggles this feature. Esc while waiting = None.", frameX + 8, keybindY + 18, theme.textDim);
		int bx = frameX + frameW - 128;
		int by = keybindY + (h - 18) / 2;
		boolean hover = inside(mouseX, mouseY, bx, by, 120, 18);
		g.fill(bx, by, bx + 120, by + 18, waitingKey ? 0xA0806010 : (hover ? theme.cardHover : theme.card));
		border(g, bx, by, bx + 120, by + 18, waitingKey ? 0xFFFFCC33 : theme.outline);
		String text = waitingKey ? "[ Waiting ]" : "[ " + KhoaKeybinds.keyName(KhoaKeybinds.get(configCard.id())) + " ]";
		g.text(this.font, text, bx + (120 - this.font.width(text)) / 2, by + 5, theme.text);
	}

	private void rowBox(GuiGraphicsExtractor g, int y, int h) {
		g.fill(frameX, y, frameX + frameW, y + h, theme.card);
		theme.paintCard(g, frameX, y, frameW, h, 1F);
		border(g, frameX, y, frameX + frameW, y + h, theme.outline);
	}

	/** Rows that depend on another row (or show a value another row changed) are built again. */
	private void refreshRows() {
		if (configCard != null && this.minecraft.gui.screen() == this
			&& configCard.settings().stream().anyMatch(s -> s.isConditional() || s.type == Setting.Type.COLOR)) {
			this.rebuildWidgets();
		}
	}

	// ------------------------------------------------------------------ colour picker

	private static final int PICK_SIZE = 100;
	private static final int PICK_BAR = 10;
	private static final int PICK_PAD = 6;

	/** COLOR row whose picker is open (null = none). */
	private Row picking;
	/** What the mouse is dragging: 0 = saturation / brightness square, 1 = hue bar, 2 = alpha bar, -1 = nothing. */
	private int pickerDrag = -1;
	private float hue;
	private float saturation;
	private float brightness;
	private int alpha;

	private void openColorPicker(Row row) {
		picking = row;
		int argb = row.setting().getColor();
		float[] hsb = java.awt.Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
		hue = hsb[0];
		saturation = hsb[1];
		brightness = hsb[2];
		alpha = argb >>> 24;
	}

	/** x, y, w, h of the picker popup: under the row's swatch, or above it when there is no room below. */
	private int[] pickerRect() {
		int w = PICK_SIZE + 2 * (PICK_BAR + PICK_PAD) + 2 * PICK_PAD;
		int h = PICK_SIZE + 2 * PICK_PAD;
		int x = Math.min(frameX + frameW - 128, this.width - w - 2);
		int by = picking.y() + (picking.height() - 18) / 2;
		int y = by + 20;
		if (y + h > this.height - 2) {
			y = Math.max(2, by - h - 2);
		}
		return new int[] { x, y, w, h };
	}

	private void renderColorPicker(GuiGraphicsExtractor g) {
		int[] r = pickerRect();
		g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], theme.popup | 0xF0000000);
		border(g, r[0], r[1], r[0] + r[2], r[1] + r[3], theme.text);
		int sx = r[0] + PICK_PAD;
		int sy = r[1] + PICK_PAD;
		for (int i = 0; i < PICK_SIZE; i++) { // one column per saturation, shaded from full brightness down to black
			int top = 0xFF000000 | java.awt.Color.HSBtoRGB(hue, i / (PICK_SIZE - 1F), 1F);
			g.fillGradient(sx + i, sy, sx + i + 1, sy + PICK_SIZE, top, 0xFF000000);
		}
		int hx = sx + PICK_SIZE + PICK_PAD;
		int ax = hx + PICK_BAR + PICK_PAD;
		checker(g, ax, sy, PICK_BAR, PICK_SIZE);
		int rgb = java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
		for (int i = 0; i < PICK_SIZE; i++) {
			g.fill(hx, sy + i, hx + PICK_BAR, sy + i + 1, 0xFF000000 | java.awt.Color.HSBtoRGB(i / (PICK_SIZE - 1F), 1F, 1F));
			int a = Math.round(255 * (1 - i / (PICK_SIZE - 1F)));
			g.fill(ax, sy + i, ax + PICK_BAR, sy + i + 1, (a << 24) | rgb);
		}
		int cx = sx + Math.round(saturation * (PICK_SIZE - 1));
		int cy = sy + Math.round((1 - brightness) * (PICK_SIZE - 1));
		border(g, cx - 3, cy - 3, cx + 4, cy + 4, 0xFF000000);
		border(g, cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFFFFFF);
		int hueY = sy + Math.round(hue * (PICK_SIZE - 1));
		border(g, hx - 1, hueY - 1, hx + PICK_BAR + 1, hueY + 2, 0xFFFFFFFF);
		int alphaY = sy + Math.round((1 - alpha / 255F) * (PICK_SIZE - 1));
		border(g, ax - 1, alphaY - 1, ax + PICK_BAR + 1, alphaY + 2, 0xFFFFFFFF);
	}

	/** Click while the picker is open: inside = change the colour (and start dragging), outside = close. Always consumed. */
	private boolean clickColorPicker(double mx, double my) {
		int[] r = pickerRect();
		if (!inside(mx, my, r[0], r[1], r[2], r[3])) {
			picking = null;
			return true;
		}
		int sx = r[0] + PICK_PAD;
		int hx = sx + PICK_SIZE + PICK_PAD;
		int ax = hx + PICK_BAR + PICK_PAD;
		pickerDrag = mx >= ax - 2 ? 2 : mx >= hx - 2 ? 1 : 0;
		dragColorPicker(mx, my);
		return true;
	}

	private void dragColorPicker(double mx, double my) {
		int[] r = pickerRect();
		float fx = (float) Math.max(0, Math.min(1, (mx - r[0] - PICK_PAD) / (PICK_SIZE - 1)));
		float fy = (float) Math.max(0, Math.min(1, (my - r[1] - PICK_PAD) / (PICK_SIZE - 1)));
		if (pickerDrag == 0) {
			saturation = fx;
			brightness = 1 - fy;
		} else if (pickerDrag == 1) {
			hue = fy;
		} else {
			alpha = Math.round(255 * (1 - fy));
		}
		int argb = (alpha << 24) | (java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF);
		picking.setting().setColor(argb);
		picking.box().setValue(hex(argb));
	}

	private static void checker(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		for (int i = 0; i < w; i += 5) {
			for (int j = 0; j < h; j += 5) {
				g.fill(x + i, y + j, x + Math.min(w, i + 5), y + Math.min(h, j + 5), (i + j) % 10 == 0 ? 0xFF999999 : 0xFF666666);
			}
		}
	}

	private static String hex(int argb) {
		return String.format(Locale.ROOT, "#%08X", argb);
	}

	/** "#RRGGBB" (opaque) or "#AARRGGBB", the # is optional; null while incomplete or not hex. */
	private static Integer parseHex(String text) {
		String t = text.trim();
		if (t.startsWith("#")) {
			t = t.substring(1);
		}
		if (!t.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) {
			return null;
		}
		int value = (int) Long.parseLong(t, 16);
		return t.length() == 6 ? value | 0xFF000000 : value;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (configCard != null && openDropdown != null) {
			return clickOpenDropdown(event.x(), event.y(), event.button());
		}
		if (configCard != null && picking != null) {
			return clickColorPicker(event.x(), event.y());
		}
		if (super.mouseClicked(event, doubleClick)) { // an EditBox took it (focus + caret)
			return true;
		}
		this.setFocused((GuiEventListener) null);
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}
		double mx = event.x();
		double my = event.y();
		return configCard == null ? clickList(mx, my, event.hasShiftDown(), event.hasControlDown()) : clickConfig(mx, my);
	}

	private boolean clickList(double mx, double my, boolean shift, boolean ctrl) {
		for (Tab t : Tab.values()) {
			if (inside(mx, my, tabX(t), TAB_Y, TAB_W, TAB_H)) {
				if (tab != t) {
					tab = t;
					scroll = 0;
				}
				return true;
			}
		}
		if (my < listTop || my >= listBottom) {
			return false;
		}
		Layout layout = buildLayout();
		if (listMax(layout) > 0 && inside(mx, my, barX() - 4, listTop, BAR_W + 10, listBottom - listTop)) {
			dragBar = true;
			scrub = ctrl && !headers(layout).isEmpty();
			moveBar(my);
			return true;
		}
		int cw = cardW();
		int ch = cardH();
		for (Placed p : layout.items()) {
			Card card = p.card();
			float[] pos = animPos.get(p.key());
			if (card == null || pos == null) {
				continue;
			}
			int x = frameX + Math.round(pos[0]);
			int y = listTop - (int) scroll + Math.round(pos[1]);
			if (GuiAnim.card(p.index(), 2, visibleCap(), elapsed()) < 1 || !inside(mx, my, x, y, cw, ch)) {
				continue; // cards still flying in / not shown yet cannot be clicked
			}
			if (shift) {
				togglePin(card.id()); // Shift + click only pins / unpins: it neither toggles the feature nor opens its config
				return true;
			}
			int bw = configButtonW(cw);
			int bh = Math.min(ch - 10, 20);
			if (inside(mx, my, x + cw - bw - 5, y + (ch - bh) / 2, bw, bh)) {
				configCard = card;
				configScroll = 0;
				waitingKey = false;
				this.rebuildWidgets();
			} else {
				try {
					card.click().run();
				} catch (RuntimeException e) {
					KhoaTools.LOGGER.error("Feature {} failed", card.id(), e);
				}
			}
			return true;
		}
		return false;
	}

	private boolean clickConfig(double mx, double my) {
		if (inside(mx, my, frameX, TAB_Y, 60, TAB_H)) {
			waitingKey = false;
			commitCommand();
			configCard = null;
			openDropdown = null;
			this.rebuildWidgets();
			return true;
		}
		if (my < cfgTop) {
			return false; // the settings scroll under the header: only the area below it takes clicks
		}
		if (inside(mx, my, frameX + frameW - 128, keybindY + (30 - 18) / 2, 120, 18)) {
			waitingKey = !waitingKey;
			waitingRow = null;
			return true;
		}
		Row wasWaiting = waitingRow;
		waitingRow = null; // any other click cancels waiting
		for (Row row : rows) {
			if (row.setting().type == Setting.Type.KEYBIND
				&& inside(mx, my, frameX + frameW - 128, row.y() + (row.height() - 18) / 2, 120, 18)) {
				waitingRow = wasWaiting == row ? null : row;
				waitingKey = false;
				return true;
			}
		}
		waitingKey = false; // any other click cancels waiting
		if (inside(mx, my, frameX, TAB_Y, 60, TAB_H)) {
			commitCommand();
			configCard = null;
			openDropdown = null;
			this.rebuildWidgets();
			return true;
		}
		for (Row row : rows) {
			if (row.setting().type == Setting.Type.COLOR && inside(mx, my, frameX + frameW - 128, row.y() + (row.height() - 18) / 2, 18, 18)) {
				openColorPicker(row);
				return true;
			}
		}
		for (Row row : rows) {
			if ((row.setting().type == Setting.Type.ACTION || row.setting().type == Setting.Type.CHOICE
				|| row.setting().type == Setting.Type.DROPDOWN || row.setting().type == Setting.Type.ITEM_LIST)
				&& inside(mx, my, frameX + frameW - 128, row.y() + (row.height() - 18) / 2, 120, 18)) {
				if (row.setting().type == Setting.Type.ACTION) {
					row.setting().run();
					refreshRows();
				} else if (row.setting().type == Setting.Type.ITEM_LIST) {
					commitInts(true);
					commitCommand();
					if (KhoaApiStatus.usable()) { // the item / block picker is part of KhoaAPILibs
						this.minecraft.gui.setScreen(new ItemPickerScreen(this, row.setting())); // Esc there comes back here
					} else if (this.minecraft.player != null) {
						this.minecraft.player.sendSystemMessage(net.minecraft.network.chat.Component
							.literal("[KhoaTools] " + KhoaApiStatus.featureMessage() + ".").withStyle(net.minecraft.ChatFormatting.RED));
					}
				} else if (row.setting().type == Setting.Type.DROPDOWN) {
					openDropdown = row;
				} else {
					row.setting().nextChoice();
				}
				return true;
			}
			if (row.setting().type == Setting.Type.BOOL
				&& inside(mx, my, frameX, row.y(), frameW, row.height())) {
				row.setting().setBool(!row.setting().getBool());
				refreshRows();
				return true;
			}
		}
		return false;
	}

	/** GLFW_KEY_LAST. */
	private static final int LAST_KEY = 348;
	private boolean[] heldAtStart;

	/**
	 * While a keybind waits for a key, also look at the real keyboard state each frame. Some keys (Right Shift, Ctrl, Alt, Caps Lock...)
	 * do not always arrive as a normal key press event, so keyPressed alone missed them. Keys already held when the wait began are ignored until released.
	 */
	private void pollKeyCapture() {
		boolean waiting = configCard != null && (waitingRow != null || waitingKey);
		if (!waiting) {
			heldAtStart = null;
			return;
		}
		boolean first = heldAtStart == null;
		if (first) {
			heldAtStart = new boolean[LAST_KEY + 1];
		}
		for (int code = InputConstants.KEY_SPACE; code <= LAST_KEY; code++) {
			boolean down = InputConstants.isKeyDown(code);
			if (first) {
				heldAtStart[code] = down;
				continue;
			}
			if (!down) {
				heldAtStart[code] = false;
				continue;
			}
			if (heldAtStart[code] || code == InputConstants.KEY_ESCAPE) {
				continue;
			}
			if (waitingRow != null) {
				waitingRow.setting().setInt(code);
				waitingRow = null;
			} else {
				KhoaKeybinds.set(configCard.id(), code);
				waitingKey = false;
			}
			return;
		}
	}

	/** While the Keybind button says [ Waiting ]: Esc = None, any other key = the new keybind. Handled before Screen closes on Esc. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			for (IntField f : intFields) {
				if (f.box.isFocused()) {
					commitInts(true);
					return true;
				}
			}
		}
		if (configCard != null && commandBox != null && commandBox.isFocused()
			&& (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
			commitCommand();
			return true;
		}
		if (configCard != null && waitingRow != null) {
			int key = event.key();
			if (key == InputConstants.KEY_ESCAPE) {
				waitingRow.setting().setInt(KhoaKeybinds.NONE);
				waitingRow = null;
				return true;
			}
			if (key != InputConstants.UNKNOWN.getValue()) {
				waitingRow.setting().setInt(key);
				waitingRow = null;
				return true;
			}
		}
		if (configCard != null && waitingKey) {
			int key = event.key();
			if (key == InputConstants.KEY_ESCAPE) {
				KhoaKeybinds.set(configCard.id(), KhoaKeybinds.NONE);
				waitingKey = false;
				return true;
			}
			if (key != InputConstants.UNKNOWN.getValue()) {
				KhoaKeybinds.set(configCard.id(), key);
				waitingKey = false;
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (pickerDrag >= 0 && picking != null) {
			dragColorPicker(event.x(), event.y());
			return true;
		}
		if (dragBar && configCard == null) {
			moveBar(event.y());
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (pickerDrag >= 0) {
			pickerDrag = -1;
			return true;
		}
		if (dragBar) {
			dragBar = false;
			scrub = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (configCard == null) {
			scroll = Math.max(0, Math.min(scroll - scrollY * 24, maxScroll()));
			return true;
		}
		if (openDropdown == null && picking == null) {
			double next = Math.max(0, Math.min(configScroll - scrollY * 24, maxConfigScroll()));
			if (next != configScroll) {
				configScroll = next;
				this.rebuildWidgets();
			}
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	// ------------------------------------------------------------------ misc

	private int tabX(Tab t) {
		return frameX + t.ordinal() * (TAB_W + GAP);
	}

	private static int configButtonW(int cardWidth) {
		return Math.max(40, Math.min(56, cardWidth / 3));
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static void border(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
		g.fill(x1, y1, x2, y1 + 1, color);
		g.fill(x1, y2 - 1, x2, y2, color);
		g.fill(x1, y1, x1 + 1, y2, color);
		g.fill(x2 - 1, y1, x2, y2, color);
	}

	/** The world keeps running: no dim, no blur, no menu background, only what the theme paints. */
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		KhoaGuiTheme.current().paintBackground(graphics, this.width, this.height, frameX, frameW, GuiAnim.topBar(elapsed()));
	}

	@Override
	public void extractTransparentBackground(GuiGraphicsExtractor graphics) {
	}

	@Override
	protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
	}

	@Override
	protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Esc closes the whole GUI (Screen.keyPressed handles the key before anything else, so no pause menu). */
	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}
}
