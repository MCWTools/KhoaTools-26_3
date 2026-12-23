package khoa.tools.client.feature.automation;

import net.minecraft.client.Minecraft;

/**
 * Sets the sprint input every tick (hold and toggle sprint mode alike), so you sprint whenever the game allows it (moving forward, not sneaking, enough hunger, not blind,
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

	private static AutoSprintFeature instance;

	public AutoSprintFeature() {
		instance = this;
	}

	/** Read by {@code AutoSprintInputMixin} every tick; works for both hold and toggle sprint mode. */
	public static boolean isOn() {
		return instance != null && instance.on;
	}

	@Override
	protected void tick(Minecraft mc) {
		// Nothing per tick: AutoSprintInputMixin sets the sprint bit of the input while the card is on.
	}
}
