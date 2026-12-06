package khoa.tools.client.feature.automation;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Keeps the sprint key held, so you sprint whenever the game allows it (moving forward, not sneaking, enough hunger, not blind,
 * not using an item) and releasing your own sprint key cannot stop it. Turn the card off to go back to normal.
 */
public final class AutoSprintFeature extends ToggleFeature {
	@Override
	public String id() {
		return "autosprint";
	}

	@Override
	public String displayName() {
		return "Auto Sprint";
	}

	@Override
	public String description() {
		return "While on, the sprint key is always held for you, so walking forward always sprints and you cannot walk by accident. "
			+ "Vanilla rules still apply: sneaking, low hunger, blindness or using an item stop the sprint. Click the card to turn it on/off.";
	}

	/** Before the game turns the keys into movement, so the sprint is part of this tick's input. */
	@Override
	protected boolean atStart() {
		return true;
	}

	@Override
	protected void onToggle(Minecraft mc, boolean now) {
		if (!now) {
			release(mc);
		}
	}

	@Override
	protected void tick(Minecraft mc) {
		// In "toggle sprint" mode every setDown(true) FLIPS the key, so press only when it is not down yet.
		if (mc.player != null && !mc.options.keySprint.isDown()) {
			mc.options.keySprint.setDown(true);
		}
	}

	/** Lets go of the key the way the player would: a press un-latches the toggle key, setDown(false) releases the hold key. */
	private static void release(Minecraft mc) {
		KeyMapping key = mc.options.keySprint;
		boolean toggle = mc.options.toggleSprint().get();
		if (key.isDown()) {
			key.setDown(toggle);
		}
		if (!toggle) {
			KeyMapping.setAll(); // hand the key back to the real keyboard state
		}
	}
}
