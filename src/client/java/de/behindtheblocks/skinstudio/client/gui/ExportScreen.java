package de.behindtheblocks.skinstudio.client.gui;

import de.behindtheblocks.skinstudio.client.data.Bundles;
import de.behindtheblocks.skinstudio.client.gui.ui.Icon;
import de.behindtheblocks.skinstudio.client.gui.ui.Theme;
import de.behindtheblocks.skinstudio.client.gui.ui.Ui;
import de.behindtheblocks.skinstudio.client.library.CosmeticLibrary;
import de.behindtheblocks.skinstudio.pack.ArchiveFiles;
import de.behindtheblocks.skinstudio.util.Tr;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Export and import of collections: own skins, skin packs, cosmetic packs, own cosmetics and own emotes in one
 * {@code .btbskin} file – to move them to another computer or to share them.
 */
public class ExportScreen extends Screen {
	private final Screen parent;
	private final Ui ui = new Ui();
	private final Set<Bundles.Part> parts = EnumSet.allOf(Bundles.Part.class);
	private boolean busy;
	private String status;
	private boolean statusError;
	private Path lastFile;

	public ExportScreen(Screen parent) {
		super(Component.literal(Tr.t("btb.ui.export.title")));
		this.parent = parent;
	}

	/** Imports collection files (also used for drag &amp; drop onto the wardrobe); {@code done} gets the message. */
	public static void importFiles(List<Path> files, Consumer<String> done) {
		CompletableFuture.supplyAsync(() -> {
			int total = 0;
			StringBuilder err = new StringBuilder();
			for (Path p : files) {
				try {
					ArchiveFiles f = ArchiveFiles.read(p);
					if (!Bundles.isBundle(f)) {
						err.append(Tr.t("btb.ui.export.not_bundle", p.getFileName()));
						continue;
					}
					total += Bundles.importBundle(f).total();
				} catch (Exception e) {
					err.append(p.getFileName()).append(": ").append(e.getMessage());
				}
			}
			return err.isEmpty() ? Tr.t("btb.ui.export.imported", total) : err.toString();
		}, CosmeticLibrary.IO).thenAcceptAsync(msg -> {
			Bundles.reloadAll();
			done.accept(msg);
		}, Minecraft.getInstance());
	}

	private void export() {
		busy = true;
		status = Tr.t("btb.ui.export.working");
		statusError = false;
		Set<Bundles.Part> chosen = EnumSet.copyOf(parts);
		CompletableFuture.supplyAsync(() -> {
			try {
				return Bundles.export(chosen);
			} catch (Exception e) {
				throw new RuntimeException(e.getMessage(), e);
			}
		}, CosmeticLibrary.IO).whenCompleteAsync((path, err) -> {
			busy = false;
			if (err != null) {
				Throwable c = err.getCause() != null ? err.getCause() : err;
				status = Tr.t("btb.ui.export.failed", c.getMessage());
				statusError = true;
				return;
			}
			lastFile = path;
			status = Tr.t("btb.ui.export.done", path.getFileName());
		}, Minecraft.getInstance());
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		g.fill(0, 0, width, height, Theme.current().scrim);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (width < 160 || height < 100) {
			return;
		}
		ui.begin(g, font, mouseX, mouseY);
		Theme t = ui.t;
		int m = 8, top = 32;
		ui.iconButton(m, 7, 18, Icon.BACK, false, this::onClose, Tr.t("btb.ui.back"));
		ui.title(Tr.t("btb.ui.export.title"), m + 24, 12, t.text);
		int pw = Math.min(360, width - 2 * m), px = (width - pw) / 2;
		var info = font.split(Component.literal(Tr.t("btb.ui.export.info")), pw - 24);
		var statusLines = status == null ? List.<net.minecraft.util.FormattedCharSequence>of() : font.split(Component.literal(status), pw - 24);
		// the panel is as tall as its content
		int content = 10 + info.size() * 10 + 6 + Bundles.Part.values().length * 17 + 6 + 24 + 24 + statusLines.size() * 10 + 8;
		int ph = Math.min(height - top - m, content);
		ui.glass(px, top, pw, ph, 10);
		int x = px + 12, w = pw - 24, y = top + 10;
		for (var line : info) {
			g.text(font, line, x, y, t.textMuted, false);
			y += 10;
		}
		y += 6;
		for (Bundles.Part part : Bundles.Part.values()) {
			boolean on = parts.contains(part);
			ui.toggle(x, y, w, Tr.t("btb.ui.export.part." + part.name().toLowerCase(Locale.ROOT)), on, () -> {
				if (!parts.remove(part)) {
					parts.add(part);
				}
			});
			y += 17;
		}
		y += 6;
		int bw = (w - 6) / 2;
		ui.button(x, y, bw, 20, Tr.t("btb.ui.export.export"), Icon.EXPORT, Ui.Style.PRIMARY, !busy && !parts.isEmpty(), this::export, null);
		ui.button(x + bw + 6, y, bw, 20, Tr.t("btb.ui.export.import"), Icon.IMPORT, Ui.Style.SECONDARY, !busy, () ->
				FileDialogs.openFiles(Tr.t("btb.ui.export.filter"), "*.btbskin", false, files -> {
					if (files.isEmpty()) {
						return;
					}
					busy = true;
					status = Tr.t("btb.ui.export.working");
					importFiles(files, msg -> {
						busy = false;
						status = msg;
						statusError = false;
					});
				}), null);
		y += 24;
		ui.button(x, y, w, 18, Tr.t("btb.ui.export.open_folder"), Icon.FOLDER, Ui.Style.GHOST, true,
				() -> com.mojang.blaze3d.Blaze3D.openPath(CosmeticLibrary.get().store.exports), null);
		y += 24;
		if (status != null) {
			for (var line : statusLines) {
				g.text(font, line, x, y, statusError ? t.danger : t.text, false);
				y += 10;
			}
		}
		super.extractRenderState(g, mouseX, mouseY, a);
		ui.end();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return ui.click(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		busy = true;
		importFiles(files, msg -> {
			busy = false;
			status = msg;
		});
	}

	@Override
	protected void init() {
		de.behindtheblocks.skinstudio.client.gui.ui.GuiFit.fit(this);
		super.init();
	}

	@Override
	public void removed() {
		de.behindtheblocks.skinstudio.client.gui.ui.GuiFit.restore();
		super.removed();
	}

	/** Autotest: "export" or "import &lt;path&gt;". */
	public void autotest(String[] args) {
		if (args[0].equals("export")) {
			export();
		} else if (args[0].equals("import") && args.length > 1) {
			importFiles(List.of(Path.of(args[1])), msg -> status = msg);
		}
	}
}
