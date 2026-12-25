package de.behindtheblocks.skinstudio.skin;

import de.behindtheblocks.skinstudio.bedrock.Images;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Character-creator style clothing: single pieces (top, bottom, shoes, jacket) are drawn onto a base skin.
 * A piece is a grey template that takes any colour plus a layer of fixed details (soles, buttons, zips).
 */
public final class Clothing {
	/** Body sections (like Bedrock's Character Creator "Body") and clothing ("Style"). */
	public enum Slot {
		SKIN, HAIR, EYES, MOUTH, BEARD, TOP, BOTTOM, SHOES, JACKET;

		public boolean isBody() {
			return ordinal() <= BEARD.ordinal();
		}
	}

	/** One worn piece: tint template, fixed details (may be null), colour and paint order. */
	public record Layer(byte[] tint, byte[] fixed, int color, int order, Slot slot) {
	}

	// face regions of the standard skin layout (head front at 8,8; hat front at 40,8)
	private static final int FACE_X = 8, FACE_Y = 8, HAT_X = 40;

	private static final int GREY = 226;
	// outer-layer regions of the base that a piece replaces (x, y, w, h)
	private static final int[][] JACKET = {{16, 32, 24, 16}}, SLEEVES = {{40, 32, 16, 16}, {48, 48, 16, 16}};
	private static final int[][] PANTS = {{0, 32, 16, 16}, {0, 48, 16, 16}};

	private Clothing() {
	}

	public static byte[] compose(byte[] basePng, List<Layer> layers) {
		BufferedImage base = Images.read(basePng, "base.png");
		BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		try {
			// a body layer (own body in a skin tone) replaces the base skin completely
			boolean ownBody = layers.stream().anyMatch(l -> l.slot() == Slot.SKIN);
			if (!ownBody) {
				g.drawImage(base, 0, 0, 64, 64, null);
				// on a normal skin, a chosen hairstyle, eyes, mouth or beard first covers what the skin had there
				// (otherwise the old hair shows through a mohawk, old eyes next to new ones …)
				clearFeatures(out, layers);
			}
			g.setComposite(AlphaComposite.Clear);
			for (Layer l : layers) {
				for (int[] r : switch (l.slot()) {
					case TOP -> concat(JACKET, SLEEVES);
					case BOTTOM, SHOES -> PANTS;
					default -> new int[0][];
				}) {
					g.fillRect(r[0], r[1], r[2], r[3]);
				}
			}
			g.setComposite(AlphaComposite.SrcOver);
			List<Layer> sorted = new ArrayList<>(layers);
			sorted.sort(Comparator.comparingInt(Layer::order));
			for (Layer l : sorted) {
				g.drawImage(tint(Images.read(l.tint(), "piece.png"), l.color()), 0, 0, 64, 64, null);
				if (l.fixed() != null) {
					g.drawImage(Images.read(l.fixed(), "piece_fixed.png"), 0, 0, 64, 64, null);
				}
			}
		} finally {
			g.dispose();
		}
		return Images.png(out);
	}

	/** Paints the parts of the base face that chosen features replace with the skin's own tone. */
	static void clearFeatures(BufferedImage img, List<Layer> layers) {
		boolean hair = false, eyes = false, mouth = false, beard = false;
		for (Layer l : layers) {
			switch (l.slot()) {
				case HAIR -> hair = true;
				case EYES -> eyes = true;
				case MOUTH -> mouth = true;
				case BEARD -> beard = true;
				default -> {
				}
			}
		}
		if (!hair && !eyes && !mouth && !beard) {
			return;
		}
		int tone = skinTone(img);
		if (hair) {
			fill(img, 8, 0, 8, 8, tone, 1.03f);          // top of the head
			fill(img, 0, 8, 8, 8, tone, 0.94f);          // sides
			fill(img, 16, 8, 8, 8, tone, 0.94f);
			fill(img, 24, 8, 8, 8, tone, 0.97f);         // back
			fill(img, FACE_X, FACE_Y, 8, 3, tone, 1f);   // forehead (the fringe goes here)
			clear(img, 32, 0, 32, 16);                   // whole hat layer of the head
		}
		if (eyes) {
			fill(img, FACE_X + 1, FACE_Y + 3, 6, 3, tone, 1f);
			clear(img, HAT_X + 1, FACE_Y + 3, 6, 3);
		}
		if (beard) {
			fill(img, FACE_X, FACE_Y + 5, 8, 3, tone, 0.98f);
			fill(img, 0, 13, 8, 3, tone, 0.94f);
			fill(img, 16, 13, 8, 3, tone, 0.94f);
			clear(img, HAT_X, FACE_Y + 5, 8, 3);
			clear(img, 32, 13, 8, 3);
			clear(img, 48, 13, 8, 3);
		}
		if (mouth) {
			fill(img, FACE_X + 1, FACE_Y + 5, 6, 3, tone, 0.98f);
			clear(img, HAT_X + 1, FACE_Y + 5, 6, 3);
		} else if (beard) {
			// the beard took the old mouth with it: a plain mouth so the face is not empty
			int lip = shadeRgb(tone, 0.62f);
			img.setRGB(FACE_X + 3, FACE_Y + 6, lip);
			img.setRGB(FACE_X + 4, FACE_Y + 6, lip);
		}
		if (eyes || mouth) {
			// the nose sits in the cleared rows: draw it again so the face keeps it
			int nose = shadeRgb(tone, 0.86f);
			img.setRGB(FACE_X + 3, FACE_Y + 5, nose);
			img.setRGB(FACE_X + 4, FACE_Y + 5, nose);
		}
	}

	/** Most common opaque colour of the lower face (cheeks, chin) – the skin tone of a normal skin. */
	static int skinTone(BufferedImage img) {
		java.util.Map<Integer, Integer> count = new java.util.HashMap<>();
		for (int y = 2; y < 8; y++) {
			for (int x = 0; x < 8; x++) {
				int c = img.getRGB(FACE_X + x, FACE_Y + y);
				int r = (c >> 16) & 0xFF, gg = (c >> 8) & 0xFF, b = c & 0xFF;
				if ((c >>> 24) > 200 && r >= gg && gg >= b - 10 && r + gg + b > 150) {
					count.merge(c | 0xFF000000, 1, Integer::sum);
				}
			}
		}
		int best = 0xFFC69C7A, n = 0;
		for (var e : count.entrySet()) {
			if (e.getValue() > n) {
				n = e.getValue();
				best = e.getKey();
			}
		}
		return best;
	}

	private static void fill(BufferedImage img, int x0, int y0, int w, int h, int tone, float shade) {
		int c = shadeRgb(tone, shade);
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				img.setRGB(x, y, c);
			}
		}
	}

	private static void clear(BufferedImage img, int x0, int y0, int w, int h) {
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				img.setRGB(x, y, 0);
			}
		}
	}

	private static int shadeRgb(int c, float f) {
		int r = Math.min(255, (int) (((c >> 16) & 0xFF) * f)), g = Math.min(255, (int) (((c >> 8) & 0xFF) * f)), b = Math.min(255, (int) ((c & 0xFF) * f));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	/** Multiplies the grey template with the colour (grey 226 becomes exactly the colour, shading is kept). */
	static BufferedImage tint(BufferedImage src, int argb) {
		int cr = (argb >> 16) & 0xFF, cg = (argb >> 8) & 0xFF, cb = argb & 0xFF;
		BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < Math.min(64, src.getHeight()); y++) {
			for (int x = 0; x < Math.min(64, src.getWidth()); x++) {
				int p = src.getRGB(x, y);
				int a = p >>> 24;
				if (a == 0) {
					continue;
				}
				int v = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
				int r = Math.min(255, cr * v / GREY), gg = Math.min(255, cg * v / GREY), b = Math.min(255, cb * v / GREY);
				out.setRGB(x, y, (a << 24) | (r << 16) | (gg << 8) | b);
			}
		}
		return out;
	}

	private static int[][] concat(int[][] a, int[][] b) {
		int[][] out = new int[a.length + b.length][];
		System.arraycopy(a, 0, out, 0, a.length);
		System.arraycopy(b, 0, out, a.length, b.length);
		return out;
	}
}
