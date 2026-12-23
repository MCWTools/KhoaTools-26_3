package khoa.tools.client.feature.farmcounter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import khoa.tools.api.KhoaGuiTheme;

/** The farm report: a window with a top bar (title, X), the tabs Mob / Item / XP and a scrolling grid of cards. */
final class FarmStatsScreen extends Screen {
	private static final String[] TABS = { "Mob", "Item", "XP" };
	private static final int BAR_H = 24;
	private static final int TAB_H = 20;
	private static final int CARD_H = 70;
	private static final int GAP = 6;
	private static final int PAD = 8;

	private record Card(String name, ItemStack icon, String unit, String countLabel, long count) {
	}

	private final FarmReport report;
	private int tab;
	private double scroll;
	private int left;
	private int top;
	private int w;
	private int h;

	FarmStatsScreen(FarmReport report) {
		super(Component.literal("Farm Stats"));
		this.report = report;
	}

	@Override
	protected void init() {
		w = Math.min(420, this.width - 16);
		h = Math.min(290, this.height - 16);
		left = (this.width - w) / 2;
		top = (this.height - h) / 2;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private List<Card> cards() {
		List<Card> out = new ArrayList<>();
		if (tab == 0) {
			if (report.mobs().size() > 1) {
				out.add(new Card("All mobs", new ItemStack(Items.IRON_SWORD), "Mob", "Killed", report.mobTotal()));
			}
			for (FarmReport.Line line : report.mobs()) {
				out.add(new Card(line.name(), line.icon(), "Mob", "Killed", line.count()));
			}
		} else if (tab == 1) {
			if (report.items().size() > 1) {
				out.add(new Card("All items", new ItemStack(Items.CHEST), "Item", "Picked up", report.itemTotal()));
			}
			for (FarmReport.Line line : report.items()) {
				out.add(new Card(line.name(), line.icon(), "Item", "Picked up", line.count()));
			}
		} else {
			if (report.xp() > 0) {
				out.add(new Card("XP gained", new ItemStack(Items.EXPERIENCE_BOTTLE), "XP", "Points", report.xp()));
			}
			if (report.orbXp() > 0) { // also what Mending took before it reached the bar
				out.add(new Card("From XP orbs", new ItemStack(Items.ENCHANTED_BOOK), "XP", "Points", report.orbXp()));
			}
			if (report.levels() > 0) {
				out.add(new Card("Levels gained", new ItemStack(Items.ENCHANTING_TABLE), "Level", "Levels", report.levels()));
			}
		}
		return out;
	}

	private int listTop() {
		return top + BAR_H + PAD + TAB_H + PAD;
	}

	private int listHeight() {
		return top + h - PAD - listTop();
	}

	private int columns() {
		return Math.max(1, (w - 2 * PAD + GAP) / (150 + GAP));
	}

	private double maxScroll() {
		int rows = (cards().size() + columns() - 1) / columns();
		return Math.max(0, rows * (CARD_H + GAP) - GAP - listHeight());
	}

	private int tabX(int i) {
		return left + PAD + i * (tabW() + GAP);
	}

	private int tabW() {
		return (w - 2 * PAD - 2 * GAP) / 3;
	}

	private boolean overClose(double mx, double my) {
		return inside(mx, my, left + w - BAR_H, top, BAR_H, BAR_H);
	}

	private static boolean inside(double mx, double my, int x, int y, int width, int height) {
		return mx >= x && mx < x + width && my >= y && my < y + height;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		KhoaGuiTheme theme = KhoaGuiTheme.current();
		g.fill(left, top, left + w, top + h, theme.popup | 0xF0000000);
		g.outline(left, top, w, h, theme.outline);
		// top bar
		g.fill(left + 1, top + 1, left + w - 1, top + BAR_H, theme.tabSelected | 0xFF000000);
		g.fill(left + 1, top + BAR_H, left + w - 1, top + BAR_H + 1, theme.accent);
		g.text(this.font, Component.literal("Farm Stats").withStyle(ChatFormatting.BOLD), left + PAD, top + (BAR_H - 8) / 2, theme.title);
		String time = "Recorded " + FarmCounterFeature.time(report.seconds());
		g.text(this.font, time, left + w - BAR_H - PAD - this.font.width(time), top + (BAR_H - 8) / 2, theme.textDim);
		boolean overX = overClose(mouseX, mouseY);
		if (overX) {
			g.fill(left + w - BAR_H, top + 1, left + w - 1, top + BAR_H, 0xFFC42B1C);
		}
		g.centeredText(this.font, "✕", left + w - BAR_H / 2, top + (BAR_H - 8) / 2, 0xFFFFFFFF);
		boolean hand = overX;
		for (int i = 0; i < TABS.length; i++) {
			int x = tabX(i);
			int y = top + BAR_H + PAD;
			boolean hover = inside(mouseX, mouseY, x, y, tabW(), TAB_H);
			hand |= hover && i != tab;
			g.fill(x, y, x + tabW(), y + TAB_H, i == tab ? theme.cardActive : hover ? theme.cardHover : theme.card);
			g.outline(x, y, tabW(), TAB_H, i == tab ? theme.outlineActive : theme.outline);
			g.centeredText(this.font, TABS[i], x + tabW() / 2, y + (TAB_H - 8) / 2, theme.text);
		}
		drawCards(g, theme);
		if (hand) {
			g.requestCursor(CursorTypes.POINTING_HAND);
		}
	}

	private void drawCards(GuiGraphicsExtractor g, KhoaGuiTheme theme) {
		List<Card> cards = cards();
		int listTop = listTop();
		if (cards.isEmpty()) {
			String what = tab == 0 ? "No mob died" : tab == 1 ? "No item was picked up" : "No XP was gained";
			g.centeredText(this.font, what + " during this recording.", left + w / 2, listTop + 20, theme.textDim);
			return;
		}
		scroll = Math.min(scroll, maxScroll());
		int columns = columns();
		int cw = (w - 2 * PAD - (columns - 1) * GAP) / columns;
		g.enableScissor(left, listTop, left + w, listTop + listHeight());
		for (int i = 0; i < cards.size(); i++) {
			Card card = cards.get(i);
			int x = left + PAD + (i % columns) * (cw + GAP);
			int y = listTop + (i / columns) * (CARD_H + GAP) - (int) scroll;
			if (y + CARD_H < listTop || y > listTop + listHeight()) {
				continue;
			}
			g.fill(x, y, x + cw, y + CARD_H, theme.card);
			g.outline(x, y, cw, CARD_H, theme.outline);
			g.fakeItem(card.icon(), x + 5, y + 3);
			g.text(this.font, this.font.plainSubstrByWidth(card.name(), cw - 30), x + 25, y + 7, theme.accent);
			double perSecond = card.count() / report.seconds();
			row(g, theme, x, y + 22, cw, card.countLabel(), String.format(Locale.ROOT, "%,d", card.count()));
			row(g, theme, x, y + 33, cw, card.unit() + "/s", number(perSecond));
			row(g, theme, x, y + 44, cw, card.unit() + "/m", number(perSecond * 60));
			row(g, theme, x, y + 55, cw, card.unit() + "/h", number(perSecond * 3600));
		}
		g.disableScissor();
		double max = maxScroll();
		if (max > 0) {
			int track = listHeight();
			int bar = Math.max(16, (int) (track * track / (track + max)));
			int by = listTop + (int) ((track - bar) * scroll / max);
			g.fill(left + w - 5, listTop, left + w - 2, listTop + track, theme.scrollTrack);
			g.fill(left + w - 5, by, left + w - 2, by + bar, theme.scrollThumb);
		}
	}

	private static String number(double v) {
		return String.format(Locale.ROOT, v >= 100 ? "%,.0f" : "%,.2f", v);
	}

	private void row(GuiGraphicsExtractor g, KhoaGuiTheme theme, int x, int y, int cw, String label, String value) {
		g.text(this.font, label, x + 7, y, theme.textDim);
		g.text(this.font, value, x + cw - 7 - this.font.width(value), y, theme.text);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			if (overClose(event.x(), event.y())) {
				onClose();
				return true;
			}
			for (int i = 0; i < TABS.length; i++) {
				if (inside(event.x(), event.y(), tabX(i), top + BAR_H + PAD, tabW(), TAB_H)) {
					tab = i;
					scroll = 0;
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll - scrollY * 24));
		return true;
	}
}
