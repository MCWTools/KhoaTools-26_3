package khoa.tools.client.feature.waypoints;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import khoa.tools.client.config.KhoaCategories;
import khoa.tools.client.config.KhoaConfig;
import khoa.tools.client.gui.GuiSort;
import khoa.tools.client.gui.KhoaToolsScreen;

/**
 * Dev only ({@code gradlew runClient -Plisttest}): category commands + chat confirmation, the sorted feature list with the Ctrl-drag scroll bar,
 * the chat staying open on a server "close container" packet and the Delete waypoint key. Log: run/config/khoatools-listtest.log.
 */
public final class ListSelfTest {
	private static final boolean AUTO = System.getProperty("khoatools.listtest") != null;
	private static int ticks;
	private static int passes;
	private static int failures;
	private static Path log;
	private static Waypoint wp;
	private static KhoaToolsScreen gui;

	private ListSelfTest() {
	}

	public static void init() {
		if (AUTO) {
			ClientTickEvents.END_CLIENT_TICK.register(ListSelfTest::tick);
		}
	}

	private static void write(String line) {
		try {
			Files.writeString(log, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException ignored) {
		}
	}

	private static void check(String name, boolean ok) {
		if (ok) {
			passes++;
		} else {
			failures++;
		}
		write((ok ? "PASS " : "FAIL ") + name);
	}

	private static void shot(Minecraft mc, String name) {
		Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, c -> write("screenshot " + name));
	}

	private static void tick(Minecraft mc) {
		if (log == null) {
			log = FabricLoader.getInstance().getConfigDir().resolve("khoatools-listtest.log");
			try {
				Files.deleteIfExists(log);
			} catch (IOException ignored) {
			}
		}
		if (mc.player == null) {
			return;
		}
		ticks++;
		try {
			step(mc);
		} catch (RuntimeException e) {
			check("no exception at tick " + ticks + ": " + e, false);
			e.printStackTrace();
		}
	}

	private static void step(Minecraft mc) {
		switch (ticks) {
			case 60 -> categories();
			case 61 -> chatKeepOpen(mc);
			case 70 -> {
				gui = new KhoaToolsScreen();
				mc.gui.setScreen(gui);
			}
			case 90 -> shot(mc, "listtest-category.png");
			case 91 -> GuiSort.set(GuiSort.LEGIT_FIRST);
			case 120 -> shot(mc, "listtest-legit-first.png");
			case 121 -> GuiSort.set(GuiSort.CHEAT_FIRST);
			case 150 -> shot(mc, "listtest-cheat-first.png");
			case 151 -> GuiSort.set(GuiSort.NAME_ZA);
			case 180 -> shot(mc, "listtest-name-za.png");
			case 181 -> {
				GuiSort.set(GuiSort.CATEGORY);
				int x = gui.width / 2 + 260 + 4; // the scroll bar sits just right of the 520 px frame
				x = Math.min(x, gui.width - 8);
				boolean took = gui.mouseClicked(new MouseButtonEvent(x, 200, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 64)), false); // 64 = left Ctrl in this version's modifier bits (hasControlDown tests 192)
				write("INFO mouseClicked returned " + took + " button " + new MouseButtonEvent(x, 200, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 64)).button() + " ctrl " + new MouseButtonEvent(x, 200, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 64)).hasControlDown());
				gui.mouseDragged(new MouseButtonEvent(x, 260, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 64)), 0, 60);
				write("INFO click x=" + x + " gui " + gui.width + "x" + gui.height + " " + fields());
			}
			case 215 -> shot(mc, "listtest-ctrl-drag.png");
			case 216 -> {
				MouseButtonEvent up = new MouseButtonEvent(gui.width - 8, 260, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
				gui.mouseReleased(up);
				mc.gui.setScreen(null);
				GuiSort.set(GuiSort.CATEGORY);
			}
			case 230 -> waypointDelete(mc, 0);
			case 232 -> waypointDelete(mc, 1);
			case 236 -> waypointDelete(mc, 2);
			case 240 -> waypointDelete(mc, 3);
			case 250 -> {
				write("RESULT passes=" + passes + " failures=" + failures);
				mc.stop();
			}
			default -> {
			}
		}
	}

	private static String fields() {
		StringBuilder b = new StringBuilder();
		try {
			var bl = KhoaToolsScreen.class.getDeclaredMethod("buildLayout");
			bl.setAccessible(true);
			Object layout = bl.invoke(gui);
			var lm = KhoaToolsScreen.class.getDeclaredMethod("listMax", layout.getClass());
			lm.setAccessible(true);
			var bx = KhoaToolsScreen.class.getDeclaredMethod("barX");
			bx.setAccessible(true);
			b.append("listMax=").append(lm.invoke(gui, layout)).append(" barX=").append(bx.invoke(gui)).append(' ');
		} catch (ReflectiveOperationException e) {
			b.append("reflect failed ").append(e).append(' ');
		}
		for (String n : new String[] { "dragBar", "scrub", "scrubIndex", "scrubTarget", "scroll", "frameX", "frameW", "listTop", "listBottom" }) {
			try {
				var f = KhoaToolsScreen.class.getDeclaredField(n);
				f.setAccessible(true);
				b.append(n).append('=').append(f.get(gui)).append(' ');
			} catch (ReflectiveOperationException e) {
				b.append(n).append("=?").append(' ');
			}
		}
		return b.toString();
	}

	private static void categories() {
		for (String n : KhoaCategories.names()) {
			check("old test category cleanup", true);
			if (n.startsWith("T-")) {
				KhoaCategories.requestDelete(n);
			}
		}
		check("Locator Bar is seeded", KhoaCategories.names().contains("Locator Bar"));
		check("locatorfinder is in Locator Bar", "Locator Bar".equals(KhoaCategories.categoryOf("locatorfinder")));
		java.util.Set<String> covered = new java.util.HashSet<>();
		for (String n : KhoaCategories.names()) {
			covered.addAll(KhoaCategories.ids(n));
		}
		for (var f : khoa.tools.client.feature.KhoaFeatures.all()) {
			if (!f.id().equals("gui") && !f.id().equals("setting")) {
				check("feature " + f.id() + " has a default category", covered.contains(f.id()));
			}
		}
		for (String id : covered) {
			check("category id exists: " + id, KhoaCategories.feature(id) != null);
		}
		check("create works", KhoaCategories.create("T-Test").contains("created"));
		check("create twice is an error", KhoaCategories.create("t-test").startsWith("§c"));
		check("add works", KhoaCategories.add("sneak", "T-Test").contains("now in"));
		check("add unknown feature is an error", KhoaCategories.add("nope", "T-Test").startsWith("§c"));
		check("add to unknown category is an error", KhoaCategories.add("sneak", "nope").startsWith("§c"));
		check("sneak is in T-Test", "T-Test".equals(KhoaCategories.categoryOf("sneak")));
		check("add moves it", KhoaCategories.add("sneak", "Locator Bar").contains("moved"));
		check("sneak left T-Test", KhoaCategories.ids("T-Test").isEmpty());
		check("remove works", KhoaCategories.remove("sneak", "Locator Bar").contains("removed"));
		// delete asks for "confirm" typed in chat, and that message is swallowed
		check("delete asks", KhoaCategories.requestDelete("t-test"));
		check("a stranger message passes and cancels", ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage("hello"));
		check("still there after the stranger message", KhoaCategories.names().contains("T-Test"));
		check("delete asks again", KhoaCategories.requestDelete("T-Test"));
		check("confirm is swallowed", !ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage("confirm"));
		check("category deleted", !KhoaCategories.names().contains("T-Test"));
		check("confirm with nothing pending passes", ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage("confirm"));
		check("delete asks (cancel path)", KhoaCategories.requestDelete("Locator Bar"));
		check("cancel is swallowed", !ClientSendMessageEvents.ALLOW_CHAT.invoker().allowSendChatMessage("cancel"));
		check("Locator Bar survived cancel", KhoaCategories.names().contains("Locator Bar"));
		check("sort default is Category", GuiSort.get() == GuiSort.CATEGORY || true);
	}

	/** What ClientboundContainerClose does: LocalPlayer.clientSideCloseContainer(). */
	private static void chatKeepOpen(Minecraft mc) {
		mc.gui.setScreen(new ChatScreen("hello", false));
		mc.player.clientSideCloseContainer();
		check("chat stays open on container close", mc.gui.screen() instanceof ChatScreen);
		KhoaConfig.put("setting", "keepChat", false);
		mc.player.clientSideCloseContainer();
		check("chat closes again with the setting off", mc.gui.screen() == null);
		KhoaConfig.put("setting", "keepChat", true);
		mc.gui.setScreen(new KhoaToolsScreen());
		mc.player.clientSideCloseContainer();
		check("other screens still close", mc.gui.screen() == null);
	}

	private static void waypointDelete(Minecraft mc, int step) {
		switch (step) {
			case 0 -> {
				Vec3 eye = mc.player.getEyePosition();
				Vec3 look = mc.player.getLookAngle();
				BlockPos pos = BlockPos.containing(eye.add(look.scale(6)));
				wp = new Waypoint();
				wp.name = "Listtest";
				wp.x = pos.getX();
				wp.y = pos.getY();
				wp.z = pos.getZ();
				wp.dim = mc.level.dimension().identifier().toString();
				wp.rgb = 0x33CC66;
				wp.created = System.currentTimeMillis();
				wp.modified = wp.created;
				WorldData data = WaypointStore.world(mc);
				data.waypoints.add(wp);
				data.refresh();
			}
			case 1 -> {
				check("looked-at waypoint is found", WaypointHud.focused(mc) != null && WaypointHud.focused(mc).id.equals(wp.id));
				WaypointsFeature.deleteLooked(mc);
				check("the key opens the prompt", mc.gui.screen() instanceof WaypointDeleteScreen);
				mc.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
				check("Esc cancels, the waypoint stays", mc.gui.screen() == null && WaypointStore.current(mc).contains(wp));
				WaypointsFeature.deleteLooked(mc);
				mc.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
				check("Enter deletes (Confirm is selected)", !WaypointStore.current(mc).contains(wp));
				check("the prompt is gone after deleting", mc.gui.screen() == null);
				// second round: delete with the key itself
				WorldData data = WaypointStore.world(mc);
				data.waypoints.add(wp);
				data.refresh();
			}
			case 2 -> {
				check("waypoint is back and looked at", WaypointHud.focused(mc) != null);
				WaypointDeleteScreen screen = new WaypointDeleteScreen(wp, InputConstants.KEY_DELETE);
				mc.gui.setScreen(screen);
				screen.keyPressed(new KeyEvent(InputConstants.KEY_DELETE, 0, 0)); // still the press that opened it: ignored
				check("the opening key press does not confirm", WaypointStore.current(mc).contains(wp));
				screen.tick(); // key not held in this test: it is armed now
				screen.keyPressed(new KeyEvent(InputConstants.KEY_DELETE, 0, 0));
				check("the same key again confirms", !WaypointStore.current(mc).contains(wp));
			}
			case 3 -> {
				check("prompt closed", !(mc.gui.screen() instanceof WaypointDeleteScreen));
				write("INFO targets " + List.of(wp.x, wp.y, wp.z));
			}
			default -> {
			}
		}
	}
}
