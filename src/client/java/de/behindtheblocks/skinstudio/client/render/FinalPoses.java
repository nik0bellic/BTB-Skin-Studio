package de.behindtheblocks.skinstudio.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The pose the player model really had when it was drawn. Cosmetics are submitted earlier than the model is drawn;
 * animation mods that change the model only when it is drawn (Fresh Animations via EMF, Punchy, …) would leave
 * gloves, backpacks and hats behind. The model's part transforms are recorded right before it is drawn
 * (see {@code ModelFeatureRendererMixin}) and cosmetics use them when their geometry is built.
 */
public final class FinalPoses {
	private static final int PER_PART = 9;
	private static final Map<AvatarRenderState, float[]> BY_STATE = new WeakHashMap<>();
	private static final Map<UUID, float[]> BY_PLAYER = new ConcurrentHashMap<>();

	private FinalPoses() {
	}

	private static ModelPart[] parts(PlayerModel m) {
		return new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
	}

	/** Called right before a player model is drawn. */
	public static void record(PlayerModel model, AvatarRenderState state) {
		float[] snap = new float[6 * PER_PART];
		int i = 0;
		for (ModelPart p : parts(model)) {
			snap[i++] = p.x;
			snap[i++] = p.y;
			snap[i++] = p.z;
			snap[i++] = p.xRot;
			snap[i++] = p.yRot;
			snap[i++] = p.zRot;
			snap[i++] = p.xScale;
			snap[i++] = p.yScale;
			snap[i++] = p.zScale;
		}
		synchronized (BY_STATE) {
			BY_STATE.put(state, snap);
		}
		UUID id = state.getData(CosmeticRenderData.PLAYER);
		if (id != null && !Boolean.TRUE.equals(state.getData(CosmeticRenderData.PREVIEW))) {
			BY_PLAYER.put(id, snap);
		}
	}

	private static float[] find(AvatarRenderState state) {
		float[] s;
		synchronized (BY_STATE) {
			s = BY_STATE.get(state);
		}
		if (s != null) {
			return s;
		}
		UUID id = state.getData(CosmeticRenderData.PLAYER);
		return id == null || Boolean.TRUE.equals(state.getData(CosmeticRenderData.PREVIEW)) ? null : BY_PLAYER.get(id);
	}

	/** Index 0–5 of a part in the order head, body, right arm, left arm, right leg, left leg. */
	public static int index(PlayerModel model, ModelPart part) {
		ModelPart[] ps = parts(model);
		for (int i = 0; i < ps.length; i++) {
			if (ps[i] == part) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * The pose to draw a cosmetic bone with: {@code submitted} unless the model was drawn in another pose, then
	 * root · part (as drawn) · rest.
	 */
	public static PoseStack.Pose resolve(PoseStack.Pose submitted, PoseStack.Pose root, AvatarRenderState state, int part,
			float[] atSubmit, Matrix4f rest) {
		if (part < 0 || root == null) {
			return submitted.copy();
		}
		float[] snap = find(state);
		if (snap == null) {
			return submitted.copy();
		}
		int o = part * PER_PART;
		boolean same = true;
		for (int i = 0; i < PER_PART; i++) {
			if (Math.abs(snap[o + i] - atSubmit[i]) > 1e-4f) {
				same = false;
				break;
			}
		}
		if (same) {
			return submitted.copy();
		}
		PoseStack ps = new PoseStack();
		ps.last().set(root);
		ps.translate(snap[o] / 16f, snap[o + 1] / 16f, snap[o + 2] / 16f);
		if (snap[o + 3] != 0 || snap[o + 4] != 0 || snap[o + 5] != 0) {
			ps.rotate(new Quaternionf().rotationZYX(snap[o + 5], snap[o + 4], snap[o + 3]));
		}
		if (snap[o + 6] != 1 || snap[o + 7] != 1 || snap[o + 8] != 1) {
			ps.scale(snap[o + 6], snap[o + 7], snap[o + 8]);
		}
		ps.mulPose(rest);
		return ps.last();
	}

	/** Current transform values of a part (as {@link #record} stores them). */
	public static float[] values(ModelPart p) {
		return new float[]{p.x, p.y, p.z, p.xRot, p.yRot, p.zRot, p.xScale, p.yScale, p.zScale};
	}
}
