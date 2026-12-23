package khoa.tools.client.feature;

import java.util.ArrayList;
import java.util.List;

import khoa.logoutghost.client.ghost.LogoutGhostFeature;
import khoa.sky.client.SkyChangerFeature;
import khoa.tools.client.feature.afk.AfkModeFeature;
import khoa.tools.client.feature.autoclicker.AutoClickerFeature;
import khoa.tools.client.feature.autoreconnect.AutoReconnectFeature;
import khoa.tools.client.feature.kickmyself.KickMyselfFeature;
import khoa.tools.client.feature.fullbright.FullbrightFeature;
import khoa.tools.client.feature.fog.FogFeature;
import khoa.tools.client.feature.overlay.OverlayFeature;
import khoa.tools.client.feature.portal.PortalDistanceFeature;
import khoa.tools.client.feature.khoacopy.KhoaCopyFeature;
import khoa.tools.client.feature.worldchanger.WorldChangerFeature;
import khoa.tools.client.feature.visiblebarrier.VisibleBarrierFeature;
import khoa.tools.client.feature.betterchat.BetterChatFeature;
import khoa.tools.client.feature.afkalert.AfkAlertFeature;
import khoa.tools.client.feature.chathighlight.ChatHighlightFeature;
import khoa.tools.client.feature.chatsearch.ChatSearchFeature;
import khoa.tools.client.feature.ipfinder.IpFinderFeature;
import khoa.tools.client.feature.bettertnt.BetterTntFeature;
import khoa.tools.client.feature.optimizefps.OptimizeFpsFeature;
import khoa.tools.client.feature.drawshape.DrawShapeFeature;
import khoa.tools.client.feature.lightlevel.LightLevelOverlayFeature;
import khoa.tools.client.feature.tnthitray.TntHitRayFeature;
import khoa.tools.client.feature.ruler.RulerFeature;
import khoa.tools.client.feature.itemcounter.ItemCounterFeature;
import khoa.tools.client.feature.sneak.SneakFeature;
import khoa.tools.client.feature.blocklog.BlockLogFeature;
import khoa.tools.client.feature.armormaterial.ArmorMaterialFeature;
import khoa.tools.client.feature.handsize.HandSizeFeature;
import khoa.tools.client.feature.soundvolume.SoundVolumeFeature;
import khoa.tools.client.feature.totemtweaks.TotemTweaksFeature;
import khoa.tools.client.feature.give.ClientGiveFeature;
import khoa.tools.client.feature.itemcomponentreader.ItemComponentReaderFeature;
import khoa.tools.client.feature.camera.CameraFeature;
import khoa.tools.client.feature.illegal.spawnerfinder.SpawnerFinderFeature;
import khoa.tools.client.feature.illegal.blockfinder.BlockFinderFeature;
import khoa.tools.client.feature.illegal.mobfinder.MobFinderFeature;
import khoa.tools.client.feature.waypoints.WaypointsFeature;

public final class KhoaFeatures {
	private static final List<KhoaFeature> ALL = new ArrayList<>(List.of(
		new OpenGuiFeature(),
		new khoa.tools.client.feature.setting.SettingFeature(),
		new khoa.tools.client.feature.multikeybind.MultiKeybindFeature(),
		new khoa.tools.client.feature.reload.ReloadConfigFeature(),
		new khoa.tools.client.feature.farlod.FarLodFeature(),
		new IpFinderFeature(),
		new BetterChatFeature(),
		new OptimizeFpsFeature(),
		new BetterTntFeature(),
		new LogoutGhostFeature(),
		new SkyChangerFeature(),
		new AutoClickerFeature(),
		api("autoreconnect", "Auto Reconnect", () -> new AutoReconnectFeature()),
		api("autorespawn", "Auto Respawn", () -> new khoa.tools.client.feature.autorespawn.AutoRespawnFeature()),
		new AfkModeFeature(),
		new AfkAlertFeature(),
		new FullbrightFeature(),
		new WorldChangerFeature(),
		new FogFeature(),
		new OverlayFeature(),
		new PortalDistanceFeature(),
		new KhoaCopyFeature(),
		new VisibleBarrierFeature(),
		new KickMyselfFeature(),
		new TntHitRayFeature(),
		new ChatHighlightFeature(),
		new ChatSearchFeature(),
		new RulerFeature(),
		new ItemCounterFeature(),
		new khoa.tools.client.feature.farmcounter.FarmCounterFeature(),
		new DrawShapeFeature(),
		new LightLevelOverlayFeature(),
		new SneakFeature(),
		api("blocklog", "Block Log", () -> new BlockLogFeature()),
		new ArmorMaterialFeature(),
		new HandSizeFeature(),
		new SoundVolumeFeature(),
		new TotemTweaksFeature(),
		new ClientGiveFeature(),
		new ItemComponentReaderFeature(),
		new khoa.tools.client.feature.invsee.InvseeFeature(),
		new khoa.tools.client.feature.crouchnametag.CrouchNameTagFeature(),
		api("camera", "Camera", () -> new CameraFeature()),
		new khoa.tools.client.feature.freecam.FreecamFeature(),
		api("spawnerfinder", "Spawner Finder", () -> new SpawnerFinderFeature()),
		api("blockfinder", "Block Finder", () -> new BlockFinderFeature()),
		new MobFinderFeature(),
		api("waypoints", "Waypoints", () -> new WaypointsFeature()),
		new khoa.tools.client.feature.airplace.AirPlaceFeature(),
		new khoa.tools.client.feature.searchsuggestion.SearchSuggestionFeature(),
		new khoa.tools.client.feature.camlock.CamLockFeature(),
		new khoa.tools.client.feature.automation.AutoToolFeature(),
		new khoa.tools.client.feature.automation.AutoRefillFeature(),
		new khoa.tools.client.feature.automation.AutoEatFeature(),
		new khoa.tools.client.feature.automation.AutoSprintFeature(),
		new khoa.tools.client.feature.automation.AutoFishFeature(),
		new khoa.tools.client.feature.automation.AutoDropFeature(),
		new khoa.tools.client.feature.automation.AutoReplaceFeature(),
		new khoa.tools.client.feature.automation.SmartMiningFeature(),
		new khoa.tools.client.feature.ghostitem.GhostItemFeature(),
		new khoa.tools.client.feature.schematicguard.SchematicGuardFeature(),
		new khoa.tools.client.feature.biggerhitbox.BiggerHitboxFeature(),
		new khoa.tools.client.feature.lazychunk.LazyChunkVisualFeature(),
		new khoa.tools.client.feature.remote.RemoteSwitchClientFeature(),
		api("movementhud", "Movement HUD", () -> new khoa.tools.client.feature.movementhud.MovementHudFeature()),
		api("drawshape2", "Draw Shape V2", () -> new khoa.tools.client.feature.drawshape2.DrawShapeV2Feature()),
		api("palette", "Building Palette", () -> new khoa.tools.client.feature.palette.PaletteClientFeature())
		// new SimulateFeature() (hidden for now)
		// add new features here
	));

	private KhoaFeatures() {
	}

	/**
	 * Features that need KhoaAPILibs. The real class is only created when the API is installed and new enough, otherwise (or when
	 * creating it fails because the API does not match) a {@link MissingApiFeature} with the same id and name takes its place.
	 * The lambda keeps the feature class from being loaded at all when the API cannot be used.
	 */
	private static KhoaFeature api(String id, String name, java.util.function.Supplier<KhoaFeature> real) {
		if (khoa.tools.client.KhoaApiStatus.usable()) {
			try {
				return real.get();
			} catch (LinkageError e) {
				khoa.tools.client.KhoaApiStatus.markBroken(e);
			}
		}
		return new MissingApiFeature(id, name);
	}

	public static List<KhoaFeature> all() {
		return List.copyOf(ALL);
	}
	/** Features the player may see and use right now (illegal ones only while /khoagui cheat is true). */
	public static List<KhoaFeature> visible() {
		return ALL.stream().filter(f -> !khoa.tools.client.config.KhoaCheat.isHidden(f)).toList();
	}
	public static void register(KhoaFeature feature) {
		if (feature != null && ALL.stream().noneMatch(existing -> existing.id().equals(feature.id()))) ALL.add(feature);
	}
}
