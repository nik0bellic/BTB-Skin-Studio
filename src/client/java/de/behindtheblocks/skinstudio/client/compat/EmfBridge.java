package de.behindtheblocks.skinstudio.client.compat;

import de.behindtheblocks.skinstudio.client.Guard;
import de.behindtheblocks.skinstudio.client.emote.EmotePoser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;

/**
 * Entity Model Features animates the player model after vanilla's setupAnim, so our emote pose and body
 * proportions would be overwritten. The pose is remembered in setupAnim and applied again when EMF has finished
 * animating that model ({@link EmfHook}). Values EMF did not touch fall back to the vanilla pose, so nothing
 * stacks up from frame to frame (that was the jitter).
 */
public final class EmfBridge {
	private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("entity_model_features");
	private static Pending pending;

	private EmfBridge() {
	}

	public static void register() {
		if (!LOADED) {
			return;
		}
		try {
			EmfHook.register();
		} catch (Throwable t) {
			Guard.report("EMF animation hook", t);
		}
	}

	public static boolean active() {
		return LOADED;
	}

	public static void remember(PlayerModel model, float[] body, float[] pose, boolean previewIdle, boolean preview, float[] vanilla) {
		if (!LOADED) {
			return;
		}
		boolean nothing = body == null && pose == null && !previewIdle;
		pending = nothing || vanilla == null ? null : new Pending(model, body, pose, previewIdle, preview, vanilla, EmotePoser.snapshot(model));
	}

	static void afterEmfAnimation(Object root) {
		Pending p = pending;
		if (p == null) {
			return;
		}
		// only the model we remembered (EMF also animates other models in between)
		if (root instanceof ModelPart r && r != p.model().root() && !(r.hasChild("head") && r.getChild("head") == p.model().head)) {
			return;
		}
		pending = null;
		float[] now = EmotePoser.snapshot(p.model());
		for (int i = 0; i < now.length; i++) {
			if (now[i] == p.applied()[i]) {
				now[i] = p.vanilla()[i]; // EMF left it alone: back to vanilla before our pose goes on again
			}
		}
		if (p.preview()) {
			// GUI previews show the still figure: no EMF idle animation at all (it made the arms jitter, and after
			// tabbing out EMF's own state could leave the arms hanging too low)
			System.arraycopy(p.vanilla(), 0, now, 0, now.length);
		}
		EmotePoser.restore(p.model(), now);
		EmotePoser.applyAll(p.model(), p.body(), p.pose(), p.previewIdle());
	}

	private record Pending(PlayerModel model, float[] body, float[] pose, boolean previewIdle, boolean preview, float[] vanilla, float[] applied) {
	}
}
