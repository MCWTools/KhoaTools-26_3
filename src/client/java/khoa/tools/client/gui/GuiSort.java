package khoa.tools.client.gui;

import java.util.List;

import khoa.tools.client.config.KhoaConfig;

/** How the cards of the /khoatools list are ordered (Setting card > Sort). Pinned cards and the Gui / Setting cards ignore it. */
public final class GuiSort {
	public static final int CATEGORY = 0;
	public static final int NAME_AZ = 1;
	public static final int NAME_ZA = 2;
	public static final int LEGIT_FIRST = 3;
	public static final int CHEAT_FIRST = 4;

	/** Dropdown labels, in the order of the constants above. The arrows are the up / down arrow characters (written as escapes: ASCII source). */
	public static final List<String> OPTIONS = List.of(
		"Category",
		"Name (A-Z)",
		"Name (Z-A)",
		"Legit ↑ Cheat ↓",
		"Cheat ↑ Legit ↓");

	private GuiSort() {
	}

	public static int get() {
		int v = KhoaConfig.getInt(GuiAnim.SECTION, "sort", CATEGORY);
		return v < 0 || v >= OPTIONS.size() ? CATEGORY : v;
	}

	public static void set(int mode) {
		KhoaConfig.put(GuiAnim.SECTION, "sort", mode);
	}
}
