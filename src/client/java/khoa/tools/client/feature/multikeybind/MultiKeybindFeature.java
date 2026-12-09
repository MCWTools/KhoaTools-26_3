package khoa.tools.client.feature.multikeybind;

import net.minecraft.client.Minecraft;

import khoa.tools.client.controls.MultiKeybindScreen;
import khoa.tools.client.feature.KhoaFeature;

/** A card that opens its own Controls screen with a "+" button per control (several keys or key chords for one control). */
public final class MultiKeybindFeature implements KhoaFeature {
	@Override
	public String id() {
		return "multikeybind";
	}

	@Override
	public String displayName() {
		return "Multikeybind";
	}

	@Override
	public String description() {
		return "Opens a Controls screen of its own (it looks like the vanilla one, but other mods cannot change it). Press + on a control to add another key or a key combination such as Ctrl + R; red [ ] keys are shared with another control. Changes apply at once.";
	}

	@Override
	public void activate(Minecraft mc) {
		mc.gui.setScreen(new MultiKeybindScreen(mc.gui.screen()));
	}
}
