package de.behindtheblocks.skinstudio;

import de.behindtheblocks.skinstudio.skin.SkinBlink;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class SkinBlinkTest {
	private static final int SKIN = 0xFFE9B992, HAIR = 0xFF4A2E1C, WHITE = 0xFFF4F4F4, IRIS = 0xFF3A7AC8, TEETH = 0xFFF0ECE2, LIP = 0xFF8A3A34;

	/** A face: rows of chars, '.' skin, 'h' hair, 'w' white, 'i' iris, 't' teeth, 'l' lip, 'b' beard (hair colour). */
	private static BufferedImage face(String... rows) {
		BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 8; y++) {
			for (int x = 0; x < 8; x++) {
				int c = switch (rows[y].charAt(x)) {
					case 'h', 'b' -> HAIR;
					case 'w' -> WHITE;
					case 'i' -> IRIS;
					case 't' -> TEETH;
					case 'l' -> LIP;
					default -> SKIN;
				};
				img.setRGB(8 + x, 8 + y, c);
			}
		}
		return img;
	}

	private static int at(BufferedImage img, int x, int y) {
		return img.getRGB(8 + x, 8 + y);
	}

	@Test
	void teethAreNotEyes() {
		BufferedImage skin = face("hhhhhhhh", "hhhhhhhh", "........", ".hh..hh.", ".ii..ii.", "........", "..ltt l.".replace(' ', 'l'), "........");
		BufferedImage closed = SkinBlink.close(skin);
		assertNotNull(closed);
		assertEquals(TEETH, at(closed, 3, 6), "the mouth stays open");
		assertEquals(TEETH, at(closed, 4, 6));
	}

	@Test
	void bigEyesClose() {
		BufferedImage skin = face("hhhhhhhh", "hhhhhhhh", "........", "www..www", "wiw..wiw", "www..www", "...ll...", "........");
		BufferedImage closed = SkinBlink.close(skin);
		assertNotNull(closed, "3×3 eyes blink too");
		for (int y = 3; y <= 5; y++) {
			assertEquals(false, at(closed, 1, y) == WHITE, "row " + y + " is closed");
		}
	}

	@Test
	void lidsUseSkinNotBeard() {
		BufferedImage skin = face("hhhhhhhh", "hhhhhhhh", "........", "........", ".wi..iw.", "bbbbbbbb", "bbbllbbb", "bbbbbbbb");
		BufferedImage closed = SkinBlink.close(skin);
		assertNotNull(closed);
		int lid = at(closed, 1, 4);
		int r = (lid >> 16) & 0xFF;
		// the lid is a shade of the skin (red channel well above the dark beard)
		assertEquals(true, r > 150, "lid colour " + Integer.toHexString(lid));
	}
}
