package de.behindtheblocks.skinstudio.bedrock;

import de.behindtheblocks.skinstudio.cosmetic.AttachmentPoint;
import de.behindtheblocks.skinstudio.geo.GeoBone;
import de.behindtheblocks.skinstudio.geo.GeoCube;
import de.behindtheblocks.skinstudio.geo.GeoModel;

import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Bedrock skins with an own body geometry (thin limbs, a longer body, a raised head – e.g. Jack Skellington)
 * paint their texture for that geometry. Java only has the standard player model, so the texture is redrawn
 * into the standard layout: every face of every body box is scaled onto the matching standard face. The figure
 * then has standard proportions but the right paint everywhere, instead of a scrambled texture. Extra parts
 * (belts, ears …) are moved along so they stay where they were relative to the body box.
 */
public final class SkinGeometryRemap {
	/** Standard boxes in Bedrock space: origin x/y/z, size w/h/d, uv u/v (base layer) and overlay uv. */
	private record Std(String bone, String overlay, float[] origin, float[] size, int u, int v, int ou, int ov) {
	}

	private static final Map<AttachmentPoint.Part, Std> WIDE = new EnumMap<>(AttachmentPoint.Part.class);
	private static final Map<AttachmentPoint.Part, Std> SLIM = new EnumMap<>(AttachmentPoint.Part.class);

	static {
		for (boolean slim : new boolean[]{false, true}) {
			Map<AttachmentPoint.Part, Std> m = slim ? SLIM : WIDE;
			float aw = slim ? 3 : 4;
			m.put(AttachmentPoint.Part.HEAD, new Std("head", "hat", new float[]{-4, 24, -4}, new float[]{8, 8, 8}, 0, 0, 32, 0));
			m.put(AttachmentPoint.Part.BODY, new Std("body", "jacket", new float[]{-4, 12, -2}, new float[]{8, 12, 4}, 16, 16, 16, 32));
			m.put(AttachmentPoint.Part.RIGHT_ARM, new Std("rightarm", "rightsleeve", new float[]{-4 - aw, 12, -2}, new float[]{aw, 12, 4}, 40, 16, 40, 32));
			m.put(AttachmentPoint.Part.LEFT_ARM, new Std("leftarm", "leftsleeve", new float[]{4, 12, -2}, new float[]{aw, 12, 4}, 32, 48, 48, 48));
			m.put(AttachmentPoint.Part.RIGHT_LEG, new Std("rightleg", "rightpants", new float[]{-3.9f, 0, -2}, new float[]{4, 12, 4}, 0, 16, 0, 32));
			m.put(AttachmentPoint.Part.LEFT_LEG, new Std("leftleg", "leftpants", new float[]{-0.1f, 0, -2}, new float[]{4, 12, 4}, 16, 48, 0, 48));
		}
	}

	/** The redrawn texture and the geometry without the boxes that went into it. */
	public record Result(BufferedImage texture, GeoModel rest) {
	}

	private SkinGeometryRemap() {
	}

	/** Null when the skin already uses the standard boxes (nothing to do). */
	public static Result remap(BufferedImage tex, GeoModel g, boolean slim) {
		if (g == null || g.textureWidth <= 0 || tex.getWidth() % g.textureWidth != 0) {
			return null;
		}
		Map<AttachmentPoint.Part, Std> std = slim ? SLIM : WIDE;
		Map<String, GeoBone> byName = new HashMap<>();
		for (GeoBone b : g.bones) {
			byName.put(b.name.toLowerCase(Locale.ROOT).replace("_", ""), b);
		}
		Map<AttachmentPoint.Part, GeoCube> base = new EnumMap<>(AttachmentPoint.Part.class);
		Map<AttachmentPoint.Part, GeoCube> over = new EnumMap<>(AttachmentPoint.Part.class);
		boolean custom = false;
		for (var e : std.entrySet()) {
			Std s = e.getValue();
			GeoBone b = byName.get(s.bone());
			GeoCube main = b == null ? null : mainCube(b, false);
			if (main == null || main.faces != null) {
				continue;
			}
			base.put(e.getKey(), main);
			if (!same(main.size, s.size()) || main.u != s.u() || main.v != s.v()) {
				custom = true;
			}
			GeoBone ob = byName.get(s.overlay());
			GeoCube o = ob == null ? null : mainCube(ob, true);
			if (o == null) {
				o = overlayIn(b, main);
			}
			if (o != null && o.faces == null) {
				over.put(e.getKey(), o);
			}
		}
		if (!custom || base.size() < 4) {
			return null;
		}
		int scale = tex.getWidth() / g.textureWidth;
		BufferedImage out = new BufferedImage(64 * scale, 64 * scale, BufferedImage.TYPE_INT_ARGB);
		Set<GeoCube> used = new HashSet<>();
		for (var e : base.entrySet()) {
			Std s = std.get(e.getKey());
			copyBox(tex, out, scale, e.getValue(), s.size(), s.u(), s.v(), mirrored(e.getValue(), byName.get(s.bone())));
			used.add(e.getValue());
			GeoCube o = over.get(e.getKey());
			if (o != null) {
				copyBox(tex, out, scale, o, s.size(), s.ou(), s.ov(), o.mirror);
				used.add(o);
			}
		}
		// the rest: same geometry without the boxes that are now part of the texture, extra parts moved along
		GeoModel rest = new GeoModel(g.identifier, g.textureWidth, g.textureHeight);
		for (GeoBone b : g.bones) {
			GeoBone c = b.copy();
			c.cubes.clear();
			for (GeoCube cube : b.cubes) {
				if (!used.contains(cube)) {
					c.cubes.add(cube.copy());
				}
			}
			AttachmentPoint.Part part = partOf(b, byName);
			GeoCube main = part == null ? null : base.get(part);
			if (main != null) {
				Std s = std.get(part);
				move(c, main, s);
			}
			rest.bones.add(c);
		}
		return new Result(out, rest);
	}

	/** The largest plain box of a bone (overlay = with inflate, base = without). */
	private static GeoCube mainCube(GeoBone b, boolean overlay) {
		GeoCube best = null;
		float vol = 0;
		for (GeoCube c : b.cubes) {
			boolean inflated = c.inflate > 0 || b.inflate > 0;
			if (inflated != overlay && !(overlay && b.name.toLowerCase(Locale.ROOT).matches("hat|jacket|.*sleeve|.*pants"))) {
				continue;
			}
			float v = c.size[0] * c.size[1] * c.size[2];
			if (v > vol) {
				vol = v;
				best = c;
			}
		}
		return best;
	}

	/** An inflated copy of the main box inside the same bone (some packs put the outer layer there). */
	private static GeoCube overlayIn(GeoBone b, GeoCube main) {
		for (GeoCube c : b.cubes) {
			if (c != main && c.inflate > 0 && same(c.size, main.size)) {
				return c;
			}
		}
		return null;
	}

	private static boolean same(float[] a, float[] b) {
		return Math.abs(a[0] - b[0]) < 0.01f && Math.abs(a[1] - b[1]) < 0.01f && Math.abs(a[2] - b[2]) < 0.01f;
	}

	/** Copies every face of a box (box UV) onto the standard face of the target box, scaled to fit. */
	private static boolean mirrored(GeoCube c, GeoBone b) {
		return c.mirror || (b != null && b.mirror);
	}

	private static void copyBox(BufferedImage src, BufferedImage dst, int s, GeoCube c, float[] tsize, int tu, int tv, boolean mirror) {
		int w = Math.round(c.size[0]), h = Math.round(c.size[1]), d = Math.round(c.size[2]);
		int tw = Math.round(tsize[0]), th = Math.round(tsize[1]), td = Math.round(tsize[2]);
		int u = Math.round(c.u), v = Math.round(c.v);
		// top, bottom, right, front, left, back – the same order in source and target
		int[][] sf = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}};
		int[][] tf = {{tu + td, tv, tw, td}, {tu + td + tw, tv, tw, td}, {tu, tv + td, td, th}, {tu + td, tv + td, tw, th}, {tu + td + tw, tv + td, td, th}, {tu + 2 * td + tw, tv + td, tw, th}};
		if (mirror) {
			// a mirrored box shows its side faces swapped and every face flipped left to right
			int[] tmp = sf[2];
			sf[2] = sf[4];
			sf[4] = tmp;
		}
		for (int f = 0; f < 6; f++) {
			int[] a = sf[f], b = tf[f];
			if (a[2] <= 0 || a[3] <= 0) {
				continue;
			}
			for (int y = 0; y < b[3] * s; y++) {
				for (int x = 0; x < b[2] * s; x++) {
					int lx = x * a[2] / b[2];
					int sx = a[0] * s + (mirror ? a[2] * s - 1 - lx : lx);
					int sy = a[1] * s + y * a[3] / b[3];
					if (sx < 0 || sy < 0 || sx >= src.getWidth() || sy >= src.getHeight()) {
						continue;
					}
					int dx = b[0] * s + x, dy = b[1] * s + y;
					if (dx < dst.getWidth() && dy < dst.getHeight()) {
						dst.setRGB(dx, dy, src.getRGB(sx, sy));
					}
				}
			}
		}
	}

	private static AttachmentPoint.Part partOf(GeoBone b, Map<String, GeoBone> byName) {
		GeoBone cur = b;
		for (int guard = 0; cur != null && guard < 64; guard++) {
			AttachmentPoint.Part p = AttachmentPoint.Part.fromBoneName(cur.name);
			if (p != null) {
				return p;
			}
			cur = cur.parent == null ? null : byName.get(cur.parent.toLowerCase(Locale.ROOT).replace("_", ""));
		}
		return null;
	}

	/** Moves a bone's boxes and pivot from the custom body box to the standard one (positions mapped, sizes kept). */
	private static void move(GeoBone bone, GeoCube from, Std to) {
		bone.pivot = map(bone.pivot, from, to);
		for (GeoCube c : bone.cubes) {
			float[] centre = {c.origin[0] + c.size[0] / 2, c.origin[1] + c.size[1] / 2, c.origin[2] + c.size[2] / 2};
			float[] m = map(centre, from, to);
			for (int i = 0; i < 3; i++) {
				c.origin[i] = m[i] - c.size[i] / 2;
			}
			if (c.pivot != null) {
				c.pivot = map(c.pivot, from, to);
			}
		}
	}

	private static float[] map(float[] p, GeoCube from, Std to) {
		float[] out = new float[3];
		for (int i = 0; i < 3; i++) {
			float f = from.size[i] <= 0 ? 0 : (p[i] - from.origin[i]) / from.size[i];
			out[i] = to.origin()[i] + f * to.size()[i];
		}
		return out;
	}
}
