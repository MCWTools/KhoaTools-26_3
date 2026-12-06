package khoa.tools.client.controls;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Replacement of Minecraft's Controls > Key Binds screen. Click a binding, then press the keys (hold modifiers first, then the last key);
 * "+" adds another binding to the control, "x" (or right click) removes one, Esc while listening clears it.
 */
public final class KhoaControlsScreen extends Screen {
	private static final int ROW_H = 22;
	private static final int BTN_W = 76;
	private static final int X_W = 12;
	private static final int CELL_W = BTN_W + X_W + 2;
	private static final int PLUS_W = 22;
	private static final int RESET_W = 44;
	private static final int MAX_BINDS = 8;

	private enum Kind { BIND, REMOVE, PLUS, RESET }

	private record Cell(Kind kind, int index, int x, int y, int w) {
	}

	private static final class Row {
		KeyMapping mapping; // null = category header
		Component title;
		int y;
		int h;
		final List<Cell> cells = new ArrayList<>();
	}

	private final Screen parent;
	private final List<Row> rows = new ArrayList<>();
	private EditBox search;
	private int listTop;
	private int listBottom;
	private int listLeft;
	private int listRight;
	private int contentHeight;
	private double scroll;

	private KeyMapping listenMapping;
	private int listenIndex;
	private final List<InputConstants.Key> listenKeys = new ArrayList<>();

	public KhoaControlsScreen(Screen parent) {
		super(Component.literal("Controls"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		search = new EditBox(this.font, this.width / 2 - 100, 22, 200, 18, Component.literal("Search"));
		search.setHint(Component.literal("Search control or key..."));
		search.setResponder(s -> {
			scroll = 0;
			rebuild();
		});
		this.addRenderableWidget(search);
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(this.width / 2 - 75, this.height - 26, 150, 20).build());
		listTop = 46;
		listBottom = this.height - 48;
		listLeft = Math.max(4, this.width / 2 - 260);
		listRight = Math.min(this.width - 4, this.width / 2 + 260);
		rebuild();
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(parent);
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return listenMapping == null;
	}

	private void rebuild() {
		rows.clear();
		String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
		KeyMapping[] all = this.minecraft.options.keyMappings.clone();
		Arrays.sort(all);
		int nameW = Math.min(170, (listRight - listLeft) * 36 / 100);
		int avail = listRight - listLeft - nameW - RESET_W - 8;
		int y = 0;
		Component lastCategory = null;
		for (KeyMapping m : all) {
			Component name = Component.translatable(m.getName());
			List<List<InputConstants.Key>> binds = KhoaControls.bindings(m);
			if (!q.isEmpty()) {
				boolean match = name.getString().toLowerCase(Locale.ROOT).contains(q);
				for (List<InputConstants.Key> b : binds) {
					match |= KhoaControls.chordText(b).toLowerCase(Locale.ROOT).contains(q);
				}
				if (!match) {
					continue;
				}
			}
			Component category = m.getCategory().label();
			if (lastCategory == null || !lastCategory.getString().equals(category.getString())) {
				Row header = new Row();
				header.title = category;
				header.y = y;
				header.h = 16;
				rows.add(header);
				y += header.h;
				lastCategory = category;
			}
			Row row = new Row();
			row.mapping = m;
			row.title = name;
			row.y = y;
			int cx = 0;
			int line = 0;
			for (int i = 0; i < binds.size(); i++) {
				if (cx + CELL_W > avail && cx > 0) {
					cx = 0;
					line++;
				}
				row.cells.add(new Cell(Kind.BIND, i, nameW + cx, line * ROW_H, BTN_W));
				row.cells.add(new Cell(Kind.REMOVE, i, nameW + cx + BTN_W + 1, line * ROW_H, X_W));
				cx += CELL_W;
			}
			if (binds.size() < MAX_BINDS) {
				if (cx + PLUS_W > avail && cx > 0) {
					cx = 0;
					line++;
				}
				row.cells.add(new Cell(Kind.PLUS, binds.size(), nameW + cx, line * ROW_H, PLUS_W));
			}
			row.cells.add(new Cell(Kind.RESET, 0, listRight - listLeft - RESET_W - 6, 0, RESET_W));
			row.h = (line + 1) * ROW_H;
			rows.add(row);
			y += row.h;
		}
		contentHeight = y;
		clampScroll();
	}

	private void clampScroll() {
		int view = listBottom - listTop;
		scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - view)));
	}

	private boolean isListening(KeyMapping m, int index) {
		return listenMapping == m && listenIndex == index;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
		g.enableScissor(listLeft, listTop, listRight, listBottom);
		for (Row row : rows) {
			int ry = listTop + row.y - (int) scroll;
			if (ry + row.h < listTop || ry > listBottom) {
				continue;
			}
			if (row.mapping == null) {
				g.text(this.font, row.title, listLeft + 2, ry + 4, 0xFFFFDD55, false);
				continue;
			}
			g.text(this.font, row.title, listLeft + 2, ry + 7, 0xFFFFFFFF, false);
			List<List<InputConstants.Key>> binds = KhoaControls.bindings(row.mapping);
			for (Cell c : row.cells) {
				int x = listLeft + c.x();
				int y = ry + c.y();
				boolean hover = mouseX >= x && mouseX < x + c.w() && mouseY >= y && mouseY < y + 20
					&& mouseY >= listTop && mouseY < listBottom;
				switch (c.kind()) {
					case BIND -> {
						List<InputConstants.Key> chord = binds.get(c.index());
						boolean listening = isListening(row.mapping, c.index());
						boolean shared = !listening && KhoaControls.isShared(row.mapping, c.index(), chord);
						String text = listening ? listenText() : KhoaControls.chordText(chord);
						box(g, x, y, c.w(), 20, hover, listening ? 0xFFFFFF55 : shared ? 0xFFFF5555 : 0xFF888888);
						drawFit(g, text, x, y, c.w(), listening ? 0xFFFFFF55 : shared ? 0xFFFF7777 : 0xFFFFFFFF);
					}
					case REMOVE -> {
						box(g, x, y, c.w(), 20, hover, 0xFF666666);
						g.centeredText(this.font, "x", x + c.w() / 2, y + 6, hover ? 0xFFFF5555 : 0xFFBBBBBB);
					}
					case PLUS -> {
						boolean listening = isListening(row.mapping, c.index());
						box(g, x, y, c.w(), 20, hover, listening ? 0xFFFFFF55 : 0xFF888888);
						g.centeredText(this.font, listening ? listenText() : "+", x + c.w() / 2, y + 6, listening ? 0xFFFFFF55 : 0xFF77DD77);
					}
					case RESET -> {
						boolean def = KhoaControls.isDefault(row.mapping);
						box(g, x, y, c.w(), 20, hover && !def, def ? 0xFF444444 : 0xFF888888);
						g.centeredText(this.font, "Reset", x + c.w() / 2, y + 6, def ? 0xFF777777 : 0xFFFFFFFF);
					}
				}
			}
			if (KhoaControls.bindings(row.mapping).isEmpty()) {
				// nothing bound: the "+" cell already shows; add a hint to the left of it
				g.text(this.font, "unbound", listLeft + row.cells.get(0).x() + PLUS_W + 4, ry + 7, 0xFF777777, false);
			}
		}
		g.disableScissor();
		drawScrollbar(g);
		String[] help = listenMapping == null
			? new String[] {"Click a key to change it. + adds one more key, x or right click removes it.",
				"Red = shared with another control (all of them run)."}
			: new String[] {"Press the keys now: hold modifiers first, then the last key, and release to confirm.",
				"Esc clears. Mouse buttons work too."};
		for (int i = 0; i < help.length; i++) {
			g.centeredText(this.font, help[i], this.width / 2, this.height - 42 + i * 10 - 2, 0xFFAAAAAA);
		}
	}

	private String listenText() {
		return listenKeys.isEmpty() ? "> press <" : KhoaControls.chordText(listenKeys);
	}

	private void box(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hover, int border) {
		g.fill(x, y, x + w, y + h, hover ? 0xFF3A3A3A : 0xFF222222);
		g.fill(x, y, x + w, y + 1, border);
		g.fill(x, y + h - 1, x + w, y + h, border);
		g.fill(x, y, x + 1, y + h, border);
		g.fill(x + w - 1, y, x + w, y + h, border);
	}

	private void drawFit(GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
		String t = text;
		while (t.length() > 1 && this.font.width(t) > w - 6) {
			t = t.substring(0, t.length() - 1);
		}
		if (!t.equals(text)) {
			t = t.substring(0, Math.max(0, t.length() - 1)) + "..";
		}
		g.text(this.font, t, x + (w - this.font.width(t)) / 2, y + 6, color, false);
	}

	private void drawScrollbar(GuiGraphicsExtractor g) {
		int view = listBottom - listTop;
		if (contentHeight <= view) {
			return;
		}
		int barH = Math.max(16, view * view / contentHeight);
		int barY = listTop + (int) ((view - barH) * (scroll / (contentHeight - view)));
		g.fill(listRight + 1, listTop, listRight + 4, listBottom, 0xFF202020);
		g.fill(listRight + 1, barY, listRight + 4, barY + barH, 0xFFAAAAAA);
	}

	// ---- input -----------------------------------------------------------------------------------------------------------

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseY >= listTop && mouseY < listBottom) {
			scroll -= scrollY * 20;
			clampScroll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (listenMapping != null) {
			addListenKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		double mx = event.x();
		double my = event.y();
		if (mx >= listLeft && mx < listRight && my >= listTop && my < listBottom) {
			boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
			boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
			for (Row row : rows) {
				if (row.mapping == null) {
					continue;
				}
				int ry = listTop + row.y - (int) scroll;
				for (Cell c : row.cells) {
					int x = listLeft + c.x();
					int y = ry + c.y();
					if (mx < x || mx >= x + c.w() || my < y || my >= y + 20) {
						continue;
					}
					if (left && c.kind() == Kind.BIND || left && c.kind() == Kind.PLUS) {
						startListening(row.mapping, c.index());
					} else if (c.kind() == Kind.BIND && right || c.kind() == Kind.REMOVE && left) {
						KhoaControls.removeBinding(row.mapping, c.index());
						rebuild();
					} else if (c.kind() == Kind.RESET && left) {
						KhoaControls.reset(row.mapping);
						rebuild();
					} else {
						continue;
					}
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void startListening(KeyMapping m, int index) {
		listenMapping = m;
		listenIndex = index;
		listenKeys.clear();
		search.setFocused(false);
	}

	private void addListenKey(InputConstants.Key key) {
		if (!listenKeys.contains(key) && listenKeys.size() < KhoaControls.MAX_KEYS) {
			listenKeys.add(key);
		}
	}

	private void finishListening() {
		if (listenMapping != null && !listenKeys.isEmpty()) {
			KhoaControls.setBinding(listenMapping, listenIndex, listenKeys);
			listenMapping = null;
			listenKeys.clear();
			rebuild();
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listenMapping != null) {
			if (event.isEscape() && listenKeys.isEmpty()) {
				if (listenIndex < KhoaControls.bindings(listenMapping).size()) {
					KhoaControls.removeBinding(listenMapping, listenIndex);
				}
				listenMapping = null;
				rebuild();
				return true;
			}
			addListenKey(InputConstants.getKey(event));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (listenMapping != null) {
			finishListening();
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (listenMapping != null) {
			finishListening();
			return true;
		}
		return super.mouseReleased(event);
	}
}
