package khoa.tools.client.feature.overlay;

import java.util.List;

import net.minecraft.client.Minecraft;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.setting.Setting;

/**
 * Screen overlays (client side only): how see-through the green swirl of the Nausea effect ("poison overlay") and the purple nether portal overlay are,
 * and whether screens stay open while you stand in a nether portal. The work is done in HudOverlayMixin and LocalPlayerPortalMixin, which ask this class.
 */
public final class OverlayFeature implements KhoaFeature {
	private static final String ID = "overlays";
	private static boolean on;

	/** Multiplier for the Nausea (poison) overlay colour: 1 = vanilla, 0 = invisible. */
	public static float poisonFactor() {
		return on ? 1.0F - percent("poison_transparency") / 100.0F : 1.0F;
	}

	/** Multiplier for the nether portal overlay alpha: 1 = vanilla, 0 = invisible. */
	public static float portalFactor() {
		return on ? 1.0F - percent("portal_transparency") / 100.0F : 1.0F;
	}

	/** True when screens must not be closed because the player stands in a nether portal. */
	public static boolean keepScreenInPortal() {
		return on && KhoaConfig.getBool(ID, "portal_gui", true);
	}

	private static int percent(String key) {
		return Math.max(0, Math.min(100, KhoaConfig.getInt(ID, key, 0)));
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "Overlays";
	}

	@Override
	public String description() {
		return "Client side only. Click the card to turn it on/off. Poison overlay = the green swirl on the screen of the Nausea effect, Nether portal = the purple overlay "
			+ "while you stand in a portal (0 = vanilla, 100 = invisible). 'Keep GUI open in portal' stops the game from closing chat, inventory and other screens in a nether portal.";
	}

	@Override
	public List<Setting> settings() {
		return List.of(
			Setting.slider("poison_transparency", "Poison overlay transparency", "How see-through the green overlay of the Nausea effect is, in percent: 0 = vanilla, 100 = invisible.", 0, 100,
				() -> percent("poison_transparency"), v -> KhoaConfig.put(ID, "poison_transparency", v)),
			Setting.slider("portal_transparency", "Nether portal transparency", "How see-through the purple overlay inside a nether portal is, in percent: 0 = vanilla, 100 = invisible.", 0, 100,
				() -> percent("portal_transparency"), v -> KhoaConfig.put(ID, "portal_transparency", v)),
			Setting.bool("portal_gui", "Keep GUI open in nether portal", "On: chat, inventory and other screens stay open while you stand in a nether portal (vanilla closes them). "
				+ "The teleport still happens.", () -> KhoaConfig.getBool(ID, "portal_gui", true), v -> KhoaConfig.put(ID, "portal_gui", v)));
	}

	@Override
	public boolean persistEnabled() {
		return true;
	}

	@Override
	public boolean isActive() {
		return on;
	}

	@Override
	public void activate(Minecraft mc) {
		on = !on;
		KhoaFeature.say(mc, "Overlays: " + (on ? "on" : "off"));
	}
}
