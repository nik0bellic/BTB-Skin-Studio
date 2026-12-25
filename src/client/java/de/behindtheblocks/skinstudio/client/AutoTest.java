package de.behindtheblocks.skinstudio.client;

import com.mojang.blaze3d.platform.NativeImage;
import de.behindtheblocks.skinstudio.client.data.Wardrobe;
import de.behindtheblocks.skinstudio.client.gui.SkinStudioCommands;
import de.behindtheblocks.skinstudio.client.library.CosmeticLibrary;
import de.behindtheblocks.skinstudio.cosmetic.CosmeticDefinition;
import de.behindtheblocks.skinstudio.loadout.Loadout;
import de.behindtheblocks.skinstudio.util.Colors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Development aid: runs a simple script (one action per line) for reproducible in-game tests with
 * screenshots. Only active when the JVM is started with {@code -Dbtb.skinstudio.autotest=<file>};
 * never active in normal play.
 */
final class AutoTest {
	private static final Logger LOG = LoggerFactory.getLogger("BTB Skin Studio/AutoTest");
	private static final Deque<String> LINES = new ArrayDeque<>();
	private static int waitTicks;
	private static int waitPlayers;
	private static boolean started;

	private AutoTest() {
	}

	static void init() {
		String file = System.getProperty("btb.skinstudio.autotest");
		if (file == null) {
			return;
		}
		try {
			List<String> lines = Files.readAllLines(Path.of(file));
			for (String l : lines) {
				if (!l.isBlank() && !l.startsWith("#")) {
					LINES.add(l.trim());
				}
			}
		} catch (Exception e) {
			LOG.error("Testskript {} nicht lesbar", file, e);
			return;
		}
		LOG.info("AutoTest aktiv: {} Schritte", LINES.size());
		ClientTickEvents.END_CLIENT_TICK.register(AutoTest::tick);
	}

	private static int walkTicks;

	private static void tick(Minecraft mc) {
		if (walkTicks > 0) {
			walkTicks--;
			mc.options.keyUp.setDown(walkTicks > 0);
		}
		if (!started) {
			if (mc.player == null || mc.level == null || CosmeticLibrary.get().revision() == 0) {
				return;
			}
			started = true;
			waitTicks = 40;
		}
		if (waitTicks > 0) {
			waitTicks--;
			return;
		}
		if (waitPlayers > 0) {
			if (mc.level.players().size() < waitPlayers) {
				return;
			}
			waitPlayers = 0;
			waitTicks = 60;
			return;
		}
		while (!LINES.isEmpty() && waitTicks == 0 && waitPlayers == 0) {
			String line = LINES.poll();
			LOG.info("> {}", line);
			try {
				run(mc, line);
			} catch (Exception e) {
				LOG.error("Schritt fehlgeschlagen: {}", line, e);
			}
		}
	}

	private static void run(Minecraft mc, String line) {
		String[] a = line.split("\\s+");
		switch (a[0]) {
			case "wait" -> waitTicks = Integer.parseInt(a[1]);
			case "waitplayers" -> {
				waitPlayers = Integer.parseInt(a[1]);
				waitTicks = 1;
			}
			case "cmd" -> mc.getConnection().sendCommand(line.substring(4));
			case "clear" -> Wardrobe.get().setEquipped(new Loadout());
			case "equip" -> {
				Loadout l = Wardrobe.get().equipped().copy();
				for (int i = 1; i < a.length; i++) {
					String[] parts = a[i].split("@");
					CosmeticDefinition d = CosmeticLibrary.get().definition(parts[0]);
					if (d == null) {
						LOG.error("Unbekanntes Cosmetic {}", parts[0]);
						continue;
					}
					var r = l.equip(d, parts.length > 1 ? Colors.parse(parts[1]) : 0, "", CosmeticLibrary.get()::definition);
					LOG.info("  {} → abgelegt: {}", parts[0], r.removed());
				}
				Wardrobe.get().setEquipped(l);
			}
			case "camera" -> mc.options.setCameraType(switch (a[1]) {
				case "front" -> CameraType.THIRD_PERSON_FRONT;
				case "back" -> CameraType.THIRD_PERSON_BACK;
				default -> CameraType.FIRST_PERSON;
			});
			case "look" -> {
				mc.player.setYRot(Float.parseFloat(a[1]));
				mc.player.setYHeadRot(Float.parseFloat(a[1]));
				mc.player.yBodyRot = Float.parseFloat(a[1]);
				mc.player.setXRot(Float.parseFloat(a[2]));
			}
			case "hud" -> {
				if (mc.gui.hud.isHidden() != a[1].equals("off")) {
					mc.gui.hud.toggle();
				}
			}
			case "screen" -> {
				switch (a[1]) {
					case "wardrobe" -> SkinStudioCommands.openWardrobe(mc);
					case "editor" -> SkinStudioCommands.openEditor(mc, a.length > 2 ? a[2] : null);
					case "packs" -> SkinStudioCommands.openPacks(mc);
					case "pause" -> mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
					case "title" -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
					case "packbuilder" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.SkinPackBuilderScreen(mc.gui.screen()));
					case "emotes" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.EmoteScreen());
					case "catalog" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.SkinPackCatalogScreen(mc.gui.screen()));
					case "player" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.PlayerSkinScreen(mc.gui.screen()));
					case "cape" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.CapeScreen(mc.gui.screen()));
					case "export" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.ExportScreen(mc.gui.screen()));
					case "bedrock" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.BedrockScanScreen(mc.gui.screen()));
					default -> mc.gui.setScreen(null);
				}
			}
			case "key" -> {
				if (mc.gui.screen() != null) {
					mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(Integer.parseInt(a[1]), 0, 0));
				}
			}
			case "click" -> {
				if (mc.gui.screen() != null) {
					double sx = Double.parseDouble(a[1]), sy = Double.parseDouble(a[2]);
					var ev = new net.minecraft.client.input.MouseButtonEvent(sx, sy, new net.minecraft.client.input.MouseButtonInfo(0, 0));
					mc.gui.screen().mouseClicked(ev, false);
					mc.gui.screen().mouseReleased(ev);
				}
			}
			case "ui" -> {
				var screen = mc.gui.screen();
				if (screen != null) {
					try {
						screen.getClass().getMethod("autotest", String[].class).invoke(screen, (Object) java.util.Arrays.copyOfRange(a, 1, a.length));
					} catch (ReflectiveOperationException e) {
						LOG.error("UI-Schritt nicht möglich auf {}", screen.getClass().getSimpleName(), e);
					}
				}
			}
			case "scmd" -> {
				// runs a command on the integrated server with full permissions (test worlds without cheats)
				var server = mc.getSingleplayerServer();
				String command = String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length));
				if (server != null) {
					server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
				}
			}
			case "emote" -> de.behindtheblocks.skinstudio.client.emote.ClientEmotes.play(a[1]);
			case "walk" -> {
				walkTicks = Integer.parseInt(a[1]);
				mc.options.keyUp.setDown(true);
			}
			case "fly" -> {
				mc.player.getAbilities().flying = Boolean.parseBoolean(a[1]);
				mc.player.onUpdateAbilities();
			}
			case "emoteown" -> {
				var own = de.behindtheblocks.skinstudio.client.emote.CustomEmoteLibrary.ids();
				if (!own.isEmpty()) {
					de.behindtheblocks.skinstudio.client.emote.ClientEmotes.play(own.get(own.size() - 1));
				}
			}
			case "blink" -> de.behindtheblocks.skinstudio.client.skin.ClientSkins.forceBlink = Boolean.parseBoolean(a[1]);
			case "mouse" -> {
				// simulated cursor position (GUI coordinates) for the emote wheel
				if (mc.gui.screen() instanceof de.behindtheblocks.skinstudio.client.gui.EmoteScreen e) {
					e.autotest(new String[]{"mouse", a[1], a[2]});
				}
			}
			case "import" -> mc.gui.setScreen(new de.behindtheblocks.skinstudio.client.gui.ImportScreen(null,
					java.util.Arrays.stream(a, 1, a.length).map(java.nio.file.Path::of).toList()));
			case "set" -> {
				var st = de.behindtheblocks.skinstudio.client.data.ClientSettings.get();
				boolean v = Boolean.parseBoolean(a[2]);
				switch (a[1]) {
					case "layers3d" -> st.skinLayers3d = v;
					case "particles" -> st.particles = v;
					case "blinking" -> st.blinking = v;
					case "layers3dparts" -> st.layers3dParts = Integer.parseInt(a[2]);
					case "theme" -> st.theme = a[2].equals("light") ? de.behindtheblocks.skinstudio.client.data.ClientSettings.Theme.LIGHT
							: de.behindtheblocks.skinstudio.client.data.ClientSettings.Theme.DARK;
					default -> LOG.warn("Unbekannte Einstellung {}", a[1]);
				}
			}
			case "skin" -> de.behindtheblocks.skinstudio.client.data.Wardrobe.get().setSkin(a.length > 1 ? a[1] : "");
			case "shot" -> {
				Screenshot.grab(mc.gameDirectory, a[1] + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> LOG.info("Screenshot {}", a[1]));
			}
			case "quit" -> mc.stop();
			default -> LOG.warn("Unbekannter Schritt: {}", line);
		}
	}
}
