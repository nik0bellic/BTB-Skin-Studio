package de.behindtheblocks.skinstudio;

import de.behindtheblocks.skinstudio.bedrock.SkinGeometryRemap;
import de.behindtheblocks.skinstudio.geo.GeoBone;
import de.behindtheblocks.skinstudio.geo.GeoCube;
import de.behindtheblocks.skinstudio.geo.GeoModel;
import de.behindtheblocks.skinstudio.pack.ArchiveFiles;
import de.behindtheblocks.skinstudio.skin.SkinData;
import de.behindtheblocks.skinstudio.skin.SkinIO;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class SkinGeometryRemapTest {
	private static GeoBone bone(String name, GeoCube c) {
		GeoBone b = new GeoBone(name);
		b.cubes.add(c);
		return b;
	}

	@Test
	void customBodyIsRedrawnForTheStandardModel() {
		GeoModel g = new GeoModel("geometry.test.thin", 64, 64);
		g.bones.add(bone("head", GeoCube.box(-4, 27, -4, 8, 8, 8, 0, 0)));
		g.bones.add(bone("body", GeoCube.box(-4, 13, -1, 8, 13, 2, 8, 16)));
		g.bones.add(bone("rightArm", GeoCube.box(-6, 13, -1, 2, 13, 2, 28, 16)));
		g.bones.add(bone("leftArm", GeoCube.box(4, 13, -1, 2, 13, 2, 28, 16)));
		g.bones.add(bone("rightLeg", GeoCube.box(-3, 0, -1, 2, 14, 2, 0, 16)));
		g.bones.add(bone("leftLeg", GeoCube.box(1, 0, -1, 2, 14, 2, 0, 16)));
		BufferedImage tex = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		// body front in the custom layout: u+d = 10, v+d = 18, 8 × 13 → red
		for (int y = 18; y < 31; y++) {
			for (int x = 10; x < 18; x++) {
				tex.setRGB(x, y, 0xFFFF0000);
			}
		}
		var r = SkinGeometryRemap.remap(tex, g, true);
		assertNotNull(r);
		// standard body front: 20..27 × 20..31
		assertEquals(0xFFFF0000, r.texture().getRGB(20, 20));
		assertEquals(0xFFFF0000, r.texture().getRGB(27, 31));
	}

	@Test
	void standardGeometryIsLeftAlone() {
		GeoModel g = new GeoModel("geometry.test.std", 64, 64);
		g.bones.add(bone("head", GeoCube.box(-4, 24, -4, 8, 8, 8, 0, 0)));
		g.bones.add(bone("body", GeoCube.box(-4, 12, -2, 8, 12, 4, 16, 16)));
		g.bones.add(bone("rightArm", GeoCube.box(-8, 12, -2, 4, 12, 4, 40, 16)));
		g.bones.add(bone("leftArm", GeoCube.box(4, 12, -2, 4, 12, 4, 32, 48)));
		g.bones.add(bone("rightLeg", GeoCube.box(-3.9f, 0, -2, 4, 12, 4, 0, 16)));
		g.bones.add(bone("leftLeg", GeoCube.box(-0.1f, 0, -2, 4, 12, 4, 16, 48)));
		assertNull(SkinGeometryRemap.remap(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), g, false));
	}

	/** Optional: ./gradlew test -Pbtb.realdata=/path/to/pack.zip – writes the redrawn textures next to it. */
	@Test
	void realPack() throws Exception {
		String p = System.getProperty("btb.realdata");
		if (p == null || !p.endsWith(".zip")) {
			return;
		}
		var files = ArchiveFiles.readZip(Files.readAllBytes(Path.of(p)));
		var problems = new ArrayList<de.behindtheblocks.skinstudio.pack.PackProblem>();
		var skins = SkinIO.readBedrockPack(files, "pack", problems);
		for (SkinData s : skins) {
			Path out = Path.of(p).resolveSibling(s.id.replaceAll("[^a-z0-9]", "_") + ".png");
			Files.write(out, s.texture);
			System.out.println(s.id + " slim=" + s.slim + " acc=" + (s.accessories == null ? 0 : s.accessories.cubeCount()));
		}
	}
}
