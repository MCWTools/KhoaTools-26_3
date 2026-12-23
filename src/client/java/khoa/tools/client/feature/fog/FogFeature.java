package khoa.tools.client.feature.fog;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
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
		int fade = switch (type) {
			case POWDER_SNOW -> powderSnowFade();
			default -> hasBlindOrDark() ? effectFade() : 0;
		};
		if (fade > 0) {
			float t = fade / 100.0F;
			data.environmentalStart += (FAR - data.environmentalStart) * t;
			data.environmentalEnd += (FAR * 2.0F - data.environmentalEnd) * t;
		}
		if (HIDE[4]) {
			data.renderDistanceStart = FAR;
			data.renderDistanceEnd = FAR * 2.0F;
		}
	}

	private static boolean hasBlindOrDark() {
		if (!(Minecraft.getInstance().getCameraEntity() instanceof LivingEntity living)) {
			return false;
		}
		return living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS);
	}

	/** Powder snow fog transparency in percent: 0 = vanilla, 100 = no fog. */
	private static int powderSnowFade() {
		return Math.max(0, Math.min(100, KhoaConfig.getInt(ID, "powder_snow_fade", 0)));
	}

	/** Darkness / Blindness fog transparency in percent: 0 = vanilla, 100 = no fog. */
	private static int effectFade() {
		return Math.max(0, Math.min(100, KhoaConfig.getInt(ID, "effect_fade", 0)));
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
		List<Setting> all = new java.util.ArrayList<>(List.of(rows));
		all.add(Setting.slider("powder_snow_fade", "Powder snow fog transparency", "How see-through the fog inside powder snow is, in percent: 0 = vanilla, 100 = no fog.", 0, 100,
			FogFeature::powderSnowFade, v -> KhoaConfig.put(ID, "powder_snow_fade", v)));
		all.add(Setting.slider("effect_fade", "Darkness / Blindness fog transparency", "How see-through the fog of the Darkness and Blindness effects is, in percent: 0 = vanilla, 100 = no fog.", 0, 100,
			FogFeature::effectFade, v -> KhoaConfig.put(ID, "effect_fade", v)));
		return all;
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
	public void onConfigReload() {
		onInit(); // only reads the config
	}

	@Override
	public void onInit() {
		for (int i = 0; i < KEYS.length; i++) {
			HIDE[i] = KhoaConfig.getBool(ID, KEYS[i], i == 0 || i == 4);
		}
	}
}
