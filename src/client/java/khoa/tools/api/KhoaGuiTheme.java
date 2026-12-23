package khoa.tools.api;

import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Look of the /khoatools GUI. The defaults are the built-in look. An addon changes it with {@link #setProvider}: the screen reads
 * {@link #current()} every frame. All colours are ARGB.
 */
public class KhoaGuiTheme {
	public String titleText = "KhoaTools";
	public int title = 0xFF55FF77;
	/** Selected tab line, tick boxes, chosen dropdown entry, name of an active tool. */
	public int accent = 0xFF55FF77;
	public int text = 0xFFFFFFFF;
	public int textDim = 0xFFAAAAAA;
	public int header = 0xFFFFCC33;
	public int headerLine = 0x60FFFFFF;
	public int pin = 0xFFFFCC33;

	public int card = 0x90101010;
	public int cardHover = 0xB0303030;
	public int cardActive = 0xA02E9E4A;
	public int cardActiveHover = 0xC03BBF5C;
	public int outline = 0xFF555555;
	public int outlineActive = 0xFF55FF77;

	public int button = 0xA0202020;
	public int buttonHover = 0xC0505050;
	public int buttonOutline = 0xFF777777;
	public int buttonOutlineHover = 0xFFFFFFFF;
	public int buttonText = 0xFFFFFFFF;

	public int tab = 0x70000000;
	public int tabHover = 0x90303030;
	public int tabSelected = 0xB0000000;

	/** Open dropdown list / colour picker. */
	public int popup = 0xF0101010;
	public int popupHover = 0xFF404040;
	public int scrollTrack = 0x60000000;
	public int scrollThumb = 0xC0AAAAAA;

	private static final KhoaGuiTheme DEFAULT = new KhoaGuiTheme();
	private static Supplier<KhoaGuiTheme> provider;

	/** Drawn behind the whole GUI. {@code fade} = 0..1 of the open animation. */
	public void paintBackground(GuiGraphicsExtractor g, int width, int height, int frameX, int frameW, float fade) {
	}

	/** Drawn over the fill of a card or settings row, under its outline and text. */
	public void paintCard(GuiGraphicsExtractor g, int x, int y, int w, int h, float fade) {
	}

	public static void setProvider(Supplier<KhoaGuiTheme> themes) {
		provider = themes;
	}

	public static KhoaGuiTheme current() {
		KhoaGuiTheme theme = provider == null ? null : provider.get();
		return theme == null ? DEFAULT : theme;
	}
}
