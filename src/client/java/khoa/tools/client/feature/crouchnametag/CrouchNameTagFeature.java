package khoa.tools.client.feature.crouchnametag;

import net.minecraft.client.Minecraft;

import khoa.tools.client.feature.KhoaFeature;

/**
 * Name tags of crouching players look like those of standing players: same range (64 blocks instead of 32), not faint and
 * visible through blocks. Team name tag rules and invisibility still apply. Used by the two CrouchNameTag mixins.
 */
public final class CrouchNameTagFeature implements KhoaFeature {
	private static boolean on;

	public static boolean isOn() {
		return on;
	}

	@Override
	public String id() {
		return "crouchnametag";
	}

	@Override
	public String displayName() {
		return "See Crouched Nametags";
	}

	@Override
	public String description() {
		return "Name tags of crouching players are shown like standing ones: through walls, not faded, up to 64 blocks. Click the card to turn it on/off.";
	}

	@Override
	public boolean isActive() {
		return on;
	}

	@Override
	public boolean persistEnabled() {
		return true;
	}

	@Override
	public void activate(Minecraft mc) {
		on = !on;
		KhoaFeature.say(mc, "See Crouched Nametags: " + (on ? "on" : "off"));
	}
}
