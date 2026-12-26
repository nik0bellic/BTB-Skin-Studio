package de.behindtheblocks.skinstudio;

import de.behindtheblocks.skinstudio.geo.BakedModel;
import de.behindtheblocks.skinstudio.geo.GeometryIO;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The per-face UV the cosmetic generator writes for fractional boxes must match box UV for whole sizes. */
class FaceUvEquivalenceTest {
	private static BakedModel bake(String uv) {
		String json = "{\"format_version\":\"1.12.0\",\"minecraft:geometry\":[{\"description\":{\"identifier\":\"geometry.t\",\"texture_width\":64,\"texture_height\":64},"
				+ "\"bones\":[{\"name\":\"b\",\"pivot\":[0,0,0],\"cubes\":[{\"origin\":[0,0,0],\"size\":[3,5,2],\"uv\":" + uv + "}]}]}]}";
		return BakedModel.bake(GeometryIO.read(json.getBytes(StandardCharsets.UTF_8)).models().getFirst());
	}

	private static List<String> quads(BakedModel m) {
		float[] q = m.byName.values().iterator().next().quads;
		// each quad as a sorted set of rounded vertex+uv tuples (order of quads and corners does not matter)
		List<String> out = new ArrayList<>();
		int stride = q.length / 6;
		for (int f = 0; f < 6; f++) {
			out.add(Arrays.toString(Arrays.copyOfRange(q, f * stride, f * stride + stride)));
		}
		out.sort(String::compareTo);
		return out;
	}

	@Test
	void perFaceMatchesBoxUv() {
		int u = 4, v = 6, w = 3, h = 5, d = 2;
		String faces = "{\"north\":{\"uv\":[" + (u + d) + "," + (v + d) + "],\"uv_size\":[" + w + "," + h + "]},"
				+ "\"south\":{\"uv\":[" + (u + 2 * d + w) + "," + (v + d) + "],\"uv_size\":[" + w + "," + h + "]},"
				+ "\"west\":{\"uv\":[" + u + "," + (v + d) + "],\"uv_size\":[" + d + "," + h + "]},"
				+ "\"east\":{\"uv\":[" + (u + d + w) + "," + (v + d) + "],\"uv_size\":[" + d + "," + h + "]},"
				+ "\"up\":{\"uv\":[" + (u + d + w) + "," + (v + d) + "],\"uv_size\":[" + (-w) + "," + (-d) + "]},"
				+ "\"down\":{\"uv\":[" + (u + d + 2 * w) + "," + (v + d) + "],\"uv_size\":[" + (-w) + "," + (-d) + "]}}";
		assertEquals(quads(bake("[" + u + "," + v + "]")), quads(bake(faces)));
	}
}
