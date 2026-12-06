package khoa.tools.client.feature.waypoints;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import khoa.tools.client.feature.KhoaFeature;

/**
 * "Delete this waypoint?" for the waypoint you look at (opened by the Delete waypoint key). Confirm is selected: Enter, or the same key again, deletes
 * it; Cancel / Esc keeps it. (Shift + the key skips this screen and deletes at once.)
 */
final class WaypointDeleteScreen extends Screen {
	private final Waypoint waypoint;
	/** The key that opened the screen (-1 = none): pressing it again confirms, but only after it was let go once (no auto repeat). */
	private final int key;
	private boolean armed;
	private Button confirm;

	WaypointDeleteScreen(Waypoint waypoint, int key) {
		super(Component.literal("Delete waypoint"));
		this.waypoint = waypoint;
		this.key = key;
	}

	@Override
	protected void init() {
		int w = 200;
		int x = (this.width - w) / 2;
		int y = this.height / 2 + 6;
		confirm = this.addRenderableWidget(Button.builder(Component.literal("Confirm"), b -> doDelete()).bounds(x, y, w / 2 - 2, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(x + w / 2 + 2, y, w / 2 - 2, 20).build());
		this.setInitialFocus(confirm); // Enter presses it
	}

	@Override
	public void tick() {
		if (!armed && (key == KhoaKeyNone.NONE || !InputConstants.isKeyDown(key))) {
			armed = true;
		}
	}

	private void doDelete() {
		WaypointStore.remove(this.minecraft, List.of(waypoint));
		KhoaFeature.say(this.minecraft, "Waypoints: deleted " + waypoint.title() + ".");
		this.minecraft.gui.setScreen(null);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (armed && key != KhoaKeyNone.NONE && event.key() == key) {
			doDelete();
			return true;
		}
		return super.keyPressed(event); // Enter / Space press the focused button, Tab / arrows move between the two, Esc closes
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int cx = this.width / 2;
		int top = this.height / 2 - 40;
		g.fill(cx - 110, top - 6, cx + 110, this.height / 2 + 34, 0xD0101010);
		g.centeredText(this.font, "Delete this waypoint?", cx, top, 0xFFFFCC33);
		g.centeredText(this.font, waypoint.title() + "  (" + waypoint.x + " " + waypoint.y + " " + waypoint.z + ")", cx, top + 14, 0xFF000000 | waypoint.rgb);
		g.centeredText(this.font, "Enter / same key = delete", cx, top + 26, 0xFFAAAAAA);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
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

	/** -1, the "no key" value of KhoaKeybinds. */
	private static final class KhoaKeyNone {
		static final int NONE = khoa.tools.client.config.KhoaKeybinds.NONE;
	}
}
