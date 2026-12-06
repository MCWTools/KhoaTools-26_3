package khoa.tools.client.feature.fog;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.setting.Setting;

/**
 * Fog (client side only): removes the fog of the places you tick. The work is done in FogRendererMixin, which calls
 * {@link #apply} on the fog data vanilla just computed.
 */
public final class FogFeature implements KhoaFeature {
	private static final String ID = "fog";
	private static final float FAR = 1.0E7F;
	private static final String[] KEYS = { "water", "lava", "overworld", "nether", "render_distance" };
	private static final boolean[] HIDE = new boolean[KEYS.length];
	private static boolean on;

	/** Changes the fog data of this frame. {@code dimension} is the dimension of the camera's level. */
	public static void apply(FogData data, FogType type, net.minecraft.resources.ResourceKey<Level> dimension) {
		if (!on) {
			return;
		}
		boolean hideEnvironment = switch (type) {
			case WATER -> HIDE[0];
			case LAVA -> HIDE[1];
			case ATMOSPHERIC -> dimension == Level.OVERWORLD ? HIDE[2] : dimension == Level.NETHER && HIDE[3];
			default -> false;
		};
		if (hideEnvironment) {
			data.environmentalStart = FAR;
			data.environmentalEnd = FAR * 2.0F;
		}
		if (HIDE[4]) {
			data.renderDistanceStart = FAR;
			data.renderDistanceEnd = FAR * 2.0F;
		}
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "Fog";
	}

	@Override
	public String description() {
		return "Client side only. Click the card to turn it on/off, then tick which fog to remove. "
			+ "Water = underwater, Lava = inside lava, Overworld / Nether = the fog of the air in that dimension, "
			+ "Render distance = the fade of far chunks at the edge of your view.";
	}

	@Override
	public List<Setting> settings() {
		String[] labels = { "Hide water fog", "Hide lava fog", "Hide Overworld fog", "Hide Nether fog", "Hide render distance fog" };
		String[] hints = { "No fog underwater (you still see the blue tint).", "No fog inside lava.",
			"No fog of the air in the Overworld.", "No fog of the air in the Nether.",
			"Far chunks are no longer faded into the fog at the edge of the render distance." };
		Setting[] rows = new Setting[KEYS.length];
		for (int i = 0; i < KEYS.length; i++) {
			int index = i;
			rows[i] = Setting.bool(KEYS[i], labels[i], hints[i], () -> HIDE[index], v -> {
				HIDE[index] = v;
				KhoaConfig.put(ID, KEYS[index], v);
			});
		}
		return List.of(rows);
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
		KhoaFeature.say(mc, "Fog: " + (on ? "on" : "off"));
	}

	@Override
	public void onInit() {
		for (int i = 0; i < KEYS.length; i++) {
			HIDE[i] = KhoaConfig.getBool(ID, KEYS[i], i == 0 || i == 4);
		}
	}
}
