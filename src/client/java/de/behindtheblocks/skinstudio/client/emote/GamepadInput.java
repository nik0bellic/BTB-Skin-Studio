package de.behindtheblocks.skinstudio.client.emote;

import org.lwjgl.sdl.SDLGamepad;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLStdinc;

/**
 * Reads the first connected gamepad directly through SDL (which Minecraft 26 already uses for its window).
 * Minecraft itself has no controller support, and with Controlify the emote wheel is not a screen it can steer,
 * so the wheel reads the sticks and buttons itself. Read-only: nothing is sent to the game or to Controlify.
 */
public final class GamepadInput {
	/** One snapshot: sticks −1…1 (y down is positive), buttons pressed. */
	public record State(float lx, float ly, float rx, float ry, boolean south, boolean east, boolean dpadDown) {
		/** The stick that is pushed further; null below the dead zone. */
		public float[] aim(float deadZone) {
			float l = lx * lx + ly * ly, r = rx * rx + ry * ry;
			float[] v = l >= r ? new float[]{lx, ly} : new float[]{rx, ry};
			return Math.max(l, r) < deadZone * deadZone ? null : v;
		}
	}

	private static boolean failed;
	private static boolean inited;
	private static long pad;
	private static long lastScan;
	private static long lastUsed;

	private GamepadInput() {
	}

	/** Current state of the first gamepad, or null (none connected, or SDL not usable here). */
	public static State poll() {
		if (failed) {
			return null;
		}
		try {
			if (!inited) {
				inited = true;
				if ((SDLInit.SDL_WasInit(SDLInit.SDL_INIT_GAMEPAD) & SDLInit.SDL_INIT_GAMEPAD) == 0
						&& !SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_GAMEPAD)) {
					failed = true;
					return null;
				}
			}
			SDLGamepad.SDL_UpdateGamepads();
			if (pad != 0 && !SDLGamepad.SDL_GamepadConnected(pad)) {
				SDLGamepad.SDL_CloseGamepad(pad);
				pad = 0;
			}
			if (pad == 0) {
				long now = System.currentTimeMillis();
				if (now - lastScan < 1000) {
					return null;
				}
				lastScan = now;
				var ids = SDLGamepad.SDL_GetGamepads();
				if (ids == null) {
					return null;
				}
				try {
					if (ids.remaining() > 0) {
						pad = SDLGamepad.SDL_OpenGamepad(ids.get(0));
					}
				} finally {
					SDLStdinc.SDL_free(ids);
				}
				if (pad == 0) {
					return null;
				}
			}
			State s = new State(axis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTX), axis(SDLGamepad.SDL_GAMEPAD_AXIS_LEFTY),
					axis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTX), axis(SDLGamepad.SDL_GAMEPAD_AXIS_RIGHTY),
					SDLGamepad.SDL_GetGamepadButton(pad, SDLGamepad.SDL_GAMEPAD_BUTTON_SOUTH),
					SDLGamepad.SDL_GetGamepadButton(pad, SDLGamepad.SDL_GAMEPAD_BUTTON_EAST),
					SDLGamepad.SDL_GetGamepadButton(pad, SDLGamepad.SDL_GAMEPAD_BUTTON_DPAD_DOWN));
			if (s.south() || s.east() || s.dpadDown() || s.aim(0.5f) != null) {
				lastUsed = System.currentTimeMillis();
			}
			return s;
		} catch (Throwable t) {
			// no SDL gamepad support on this system: the wheel just works without a controller
			failed = true;
			de.behindtheblocks.skinstudio.client.Guard.report("gamepad", t);
			return null;
		}
	}

	/** True if the gamepad was used in the last few seconds (the wheel then shows controller hints). */
	public static boolean recentlyUsed() {
		return System.currentTimeMillis() - lastUsed < 8000;
	}

	private static float axis(int a) {
		return Math.max(-1f, SDLGamepad.SDL_GetGamepadAxis(pad, a) / 32767f);
	}
}
