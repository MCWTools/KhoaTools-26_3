package khoa.tools.client.feature.worldchanger;

import java.util.List;

import net.minecraft.client.Minecraft;

import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.feature.KhoaFeature;
import khoa.tools.setting.Setting;

/**
 * World Changer (client side only): fixes the time of day (tick slider), turns the sun/moon path around and forces the weather you see.
 * The server and other players are not affected. The work is done in WorldChangerClockMixin (clock), WorldChangerSkyMixin (sun/moon direction)
 * and WorldChangerWeatherMixin (rain / thunder).
 */
public final class WorldChangerFeature implements KhoaFeature {
	private static final String ID = "worldchanger";
	public static final int DAY_TICKS = 24000;
	/** Vanilla yaw of the sun/moon path in SkyRenderer.renderSunMoonAndStars. */
	public static final float VANILLA_SKY_YAW = -90.0F;
	private static final List<String> WEATHER = List.of("Real (server)", "Clear", "Rain", "Thunder");

	private static boolean on;
	private static boolean changeTime = true;
	private static int timeTick = 6000;
	private static int direction;
	private static int weather = 1;

	public static boolean enabled() {
		return on;
	}

	/** True while the clock is replaced. */
	public static boolean timeActive() {
		return on && changeTime;
	}

	/** Same day as the real clock, but the tick inside the day is the slider value (keeps the moon phase of the real day). */
	public static long fixedTotalTicks(long realTotalTicks) {
		long day = Math.floorDiv(realTotalTicks, (long) DAY_TICKS);
		return day * DAY_TICKS + Math.floorMod(timeTick, DAY_TICKS);
	}

	/** Yaw of the sun/moon path in degrees. */
	public static float skyYaw() {
		return on ? VANILLA_SKY_YAW + direction : VANILLA_SKY_YAW;
	}

	/** -1 = do not touch, else the forced rain level (0 or 1). */
	public static float forcedRain() {
		if (!on || weather == 0) {
			return -1.0F;
		}
		return weather >= 2 ? 1.0F : 0.0F;
	}

	/** -1 = do not touch, else the forced thunder level (0 or 1). */
	public static float forcedThunder() {
		if (!on || weather == 0) {
			return -1.0F;
		}
		return weather == 3 ? 1.0F : 0.0F;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public String displayName() {
		return "World Changer";
	}

	@Override
	public String description() {
		return "Client side only (the server and other players are not changed). Click the card to turn it on/off. "
			+ "Time of day: freezes the day at the tick you choose (0 = morning, 6000 = noon, 12000 = sunset, 18000 = midnight). "
			+ "Sun / moon direction: turns the path of the sun and moon around you (visual only, 0 = vanilla). "
			+ "Weather: Clear / Rain / Thunder, or Real = what the server says.";
	}

	@Override
	public List<Setting> settings() {
		return List.of(
			Setting.bool("change_time", "Change time of day", "Untick to keep the real server time and only use direction / weather.",
				() -> changeTime, v -> {
					changeTime = v;
					KhoaConfig.put(ID, "change_time", v);
				}),
			Setting.slider("time", "Time of day (tick)", "0 = morning, 6000 = noon, 12000 = sunset, 18000 = midnight, 24000 = morning again.",
				0, DAY_TICKS, () -> timeTick, v -> {
					timeTick = Math.max(0, Math.min(DAY_TICKS, v));
					KhoaConfig.put(ID, "time", timeTick);
				}),
			Setting.slider("direction", "Sun / moon direction (degrees)", "Turns the sun and moon path around you. 0 = vanilla (rises in the east), 90 = quarter turn, 180 = half turn. Light and shadows are not turned.",
				-180, 180, () -> direction, v -> {
					direction = Math.max(-180, Math.min(180, v));
					KhoaConfig.put(ID, "direction", direction);
				}),
			Setting.dropdown("weather", "Weather", "Real = what the server sends. The others are only what you see and hear.",
				WEATHER, () -> weather, v -> {
					weather = Math.floorMod(v, WEATHER.size());
					KhoaConfig.put(ID, "weather", weather);
				}));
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
		KhoaFeature.say(mc, "World Changer: " + (on ? "on (tick " + timeTick + ", " + WEATHER.get(weather) + ")" : "off"));
	}

	@Override
	public void onConfigReload() {
		onInit(); // only reads the config
	}

	@Override
	public void onInit() {
		changeTime = KhoaConfig.getBool(ID, "change_time", true);
		timeTick = Math.max(0, Math.min(DAY_TICKS, KhoaConfig.getInt(ID, "time", 6000)));
		direction = Math.max(-180, Math.min(180, KhoaConfig.getInt(ID, "direction", 0)));
		weather = Math.floorMod(KhoaConfig.getInt(ID, "weather", 1), WEATHER.size());
	}
}
