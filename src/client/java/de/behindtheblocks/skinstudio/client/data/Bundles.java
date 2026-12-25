package de.behindtheblocks.skinstudio.client.data;

import com.google.gson.JsonObject;
import de.behindtheblocks.skinstudio.BtbSkinStudio;
import de.behindtheblocks.skinstudio.client.library.CosmeticLibrary;
import de.behindtheblocks.skinstudio.pack.ArchiveFiles;
import de.behindtheblocks.skinstudio.util.Json;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Collections in one {@code .btbskin} file: own skins, skin packs, cosmetic packs, own cosmetics and own emotes,
 * to take them to another computer or give them to friends. A collection carries a {@code bundle.json}; a normal
 * {@code .btbskin} (one skin) has a {@code skin.json} instead. Importing copies everything into the right folders
 * (nothing is overwritten: a name that is taken gets a number) and reloads the lists.
 */
public final class Bundles {
	public static final String MARKER = "bundle.json";

	public enum Part {
		SKINS("skins"), SKIN_PACKS("skin_packs"), COSMETIC_PACKS("cosmetic_packs"), OWN_COSMETICS("own_cosmetics"), EMOTES("emotes");

		final String folder;

		Part(String folder) {
			this.folder = folder;
		}
	}

	/** What was exported or imported, per part. */
	public record Counts(int skins, int skinPacks, int cosmeticPacks, int ownCosmetics, int emotes) {
		public int total() {
			return skins + skinPacks + cosmeticPacks + ownCosmetics + emotes;
		}
	}

	private Bundles() {
	}

	private static Path game() {
		return FabricLoader.getInstance().getGameDir().resolve(BtbSkinStudio.MOD_ID);
	}

	private static Path emotesDir() {
		return FabricLoader.getInstance().getConfigDir().resolve(BtbSkinStudio.MOD_ID).resolve("emotes");
	}

	public static boolean isBundle(ArchiveFiles f) {
		return f.has(MARKER);
	}

	/** Everything of the chosen parts as one {@code .btbskin} file in the exports folder. */
	public static Path export(Set<Part> parts) throws IOException {
		ArchiveFiles out = ArchiveFiles.empty();
		int[] n = new int[5];
		if (parts.contains(Part.SKINS)) {
			n[0] = copyFiles(game().resolve("skins"), out, Part.SKINS, ".btbskin");
		}
		if (parts.contains(Part.SKIN_PACKS)) {
			n[1] = copyFiles(game().resolve("skin_packs"), out, Part.SKIN_PACKS, null);
		}
		var store = CosmeticLibrary.get().store;
		if (parts.contains(Part.COSMETIC_PACKS)) {
			n[2] = copyFiles(store.root.resolve("packs"), out, Part.COSMETIC_PACKS, ".btbcosmeticpack");
		}
		if (parts.contains(Part.OWN_COSMETICS)) {
			n[3] = copyFiles(store.root.resolve("custom"), out, Part.OWN_COSMETICS, ".btbcosmetic");
		}
		if (parts.contains(Part.EMOTES)) {
			n[4] = copyFiles(emotesDir(), out, Part.EMOTES, null);
		}
		JsonObject meta = new JsonObject();
		meta.addProperty("format", 1);
		meta.addProperty("mod_version", BtbSkinStudio.version());
		JsonObject counts = new JsonObject();
		counts.addProperty("skins", n[0]);
		counts.addProperty("skin_packs", n[1]);
		counts.addProperty("cosmetic_packs", n[2]);
		counts.addProperty("own_cosmetics", n[3]);
		counts.addProperty("emotes", n[4]);
		meta.add("contents", counts);
		out.put(MARKER, Json.PRETTY.toJson(meta).getBytes(StandardCharsets.UTF_8));
		String name = "btb_sammlung_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")) + ".btbskin";
		return store.export(name, out.toZip());
	}

	/** Files of a folder (folders inside are packed as archives with {@code folderExt}). */
	private static int copyFiles(Path dir, ArchiveFiles out, Part part, String folderExt) throws IOException {
		if (!Files.isDirectory(dir)) {
			return 0;
		}
		int count = 0;
		List<Path> list = new ArrayList<>();
		try (var s = Files.list(dir)) {
			s.forEach(list::add);
		}
		for (Path p : list) {
			String name = p.getFileName().toString();
			if (name.startsWith(".") || name.endsWith(".tmp")) {
				continue;
			}
			byte[] data;
			if (Files.isDirectory(p)) {
				if (folderExt == null) {
					continue;
				}
				data = ArchiveFiles.readDirectory(p).toZip();
				name = name + folderExt;
			} else {
				data = Files.readAllBytes(p);
			}
			out.put(part.folder + "/" + safe(name), data);
			count++;
		}
		return count;
	}

	/** Copies a collection into the folders; then the skin, cosmetic and emote lists reload. */
	public static Counts importBundle(ArchiveFiles f) throws IOException {
		int[] n = new int[5];
		var store = CosmeticLibrary.get().store;
		for (String p : f.paths()) {
			int slash = p.indexOf('/');
			if (slash <= 0 || p.indexOf('/', slash + 1) >= 0) {
				continue; // only files directly inside the part folders
			}
			String folder = p.substring(0, slash), name = safe(p.substring(slash + 1));
			if (name.isEmpty()) {
				continue;
			}
			Part part = null;
			for (Part x : Part.values()) {
				if (x.folder.equals(folder)) {
					part = x;
				}
			}
			if (part == null) {
				continue;
			}
			byte[] data = f.get(p);
			switch (part) {
				case SKINS -> {
					write(game().resolve("skins"), name, data);
					n[0]++;
				}
				case SKIN_PACKS -> {
					write(game().resolve("skin_packs"), name, data);
					n[1]++;
				}
				case COSMETIC_PACKS -> {
					write(store.root.resolve("packs"), name, data);
					n[2]++;
				}
				case OWN_COSMETICS -> {
					// own cosmetics are folders: unpack the archive into custom/<name>/
					String folderName = name.toLowerCase(Locale.ROOT).endsWith(".btbcosmetic") ? name.substring(0, name.length() - 12) : name;
					Path dir = free(store.root.resolve("custom"), folderName);
					ArchiveFiles inner = ArchiveFiles.readZip(data);
					for (String ip : inner.paths()) {
						Path target = dir.resolve(ip).normalize();
						if (!target.startsWith(dir)) {
							continue;
						}
						Files.createDirectories(target.getParent());
						Files.write(target, inner.get(ip));
					}
					n[3]++;
				}
				case EMOTES -> {
					if (name.matches("[a-z0-9]{1,16}\\.json")) {
						writeEmote(name, data);
						n[4]++;
					}
				}
			}
		}
		return new Counts(n[0], n[1], n[2], n[3], n[4]);
	}

	/** Reloads everything a collection can change (call on the render thread after an import). */
	public static void reloadAll() {
		de.behindtheblocks.skinstudio.client.skin.SkinLibrary.get().reload();
		CosmeticLibrary.get().reload();
		de.behindtheblocks.skinstudio.client.emote.CustomEmoteLibrary.load();
	}

	public static Set<Part> all() {
		return EnumSet.allOf(Part.class);
	}

	private static void write(Path dir, String name, byte[] data) throws IOException {
		Files.createDirectories(dir);
		Path target = dir.resolve(name);
		if (Files.exists(target)) {
			if (java.util.Arrays.equals(Files.readAllBytes(target), data)) {
				return; // already there
			}
			target = free(dir, name);
		}
		Files.write(target, data);
	}

	/** Emote files keep the plain key format (letters and digits): a taken key gets digits appended. */
	private static void writeEmote(String name, byte[] data) throws IOException {
		Path dir = emotesDir();
		Files.createDirectories(dir);
		String key = name.substring(0, name.length() - 5);
		Path target = dir.resolve(name);
		for (int i = 2; Files.exists(target); i++) {
			if (java.util.Arrays.equals(Files.readAllBytes(target), data)) {
				return;
			}
			String k = (key.length() > 13 ? key.substring(0, 13) : key) + i;
			target = dir.resolve(k + ".json");
		}
		Files.write(target, data);
	}

	/** {@code name}, or {@code name_2}, {@code name_3} … if taken (before the extension). */
	private static Path free(Path dir, String name) {
		Path p = dir.resolve(name);
		int dot = name.lastIndexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name, ext = dot > 0 ? name.substring(dot) : "";
		for (int i = 2; Files.exists(p); i++) {
			p = dir.resolve(base + "_" + i + ext);
		}
		return p;
	}

	private static String safe(String name) {
		String s = name.replaceAll("[^A-Za-z0-9_.\\-]", "_");
		while (s.startsWith(".")) {
			s = s.substring(1);
		}
		return s.length() > 96 ? s.substring(s.length() - 96) : s;
	}
}
