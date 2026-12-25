package de.behindtheblocks.skinstudio.client.emote;

import de.behindtheblocks.skinstudio.emote.Emotes;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Puts an emote pose onto a humanoid model (player model and the armour models worn on it).
 * Head, arms and legs are set relative to the body like vanilla does. The body lean turns at the hips and
 * carries head and arms along; the whole-figure turn and move turns at the feet and carries every part.
 * Vanilla models have no such hierarchy (head and arms do not follow a bent body), which is why poses that
 * bend the body used to tear the figure apart.
 */
public final class EmotePoser {
	private static final Vector3f HIPS = new Vector3f(0, 12, 0);
	private static final Vector3f FEET = new Vector3f(0, 24, 0);

	private EmotePoser() {
	}

	private static ModelPart[] parts(PlayerModel m) {
		return new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
	}

	/** Position and rotation of the six main parts (6 × 6 values), e.g. to restore them after another mod animated the model. */
	public static float[] snapshot(PlayerModel model) {
		float[] out = new float[36];
		int i = 0;
		for (ModelPart p : parts(model)) {
			out[i++] = p.x;
			out[i++] = p.y;
			out[i++] = p.z;
			out[i++] = p.xRot;
			out[i++] = p.yRot;
			out[i++] = p.zRot;
		}
		return out;
	}

	public static void restore(PlayerModel model, float[] v) {
		int i = 0;
		for (ModelPart p : parts(model)) {
			p.x = v[i++];
			p.y = v[i++];
			p.z = v[i++];
			p.xRot = v[i++];
			p.yRot = v[i++];
			p.zRot = v[i++];
		}
	}

	/**
	 * Everything BTB changes on the player model: body proportions, the emote pose, and in GUI previews the arms
	 * held still (no idle sway – in a small still picture it only looks like jitter).
	 */
	public static void applyAll(PlayerModel model, float[] body, float[] pose, boolean previewIdle) {
		if (body != null) {
			// head size and the thickness of arms and legs (length stays, so feet and hands keep their place)
			model.head.xScale = model.head.yScale = model.head.zScale = body[1];
			model.rightArm.xScale = model.rightArm.zScale = body[2];
			model.leftArm.xScale = model.leftArm.zScale = body[2];
			model.rightLeg.xScale = model.rightLeg.zScale = body[3];
			model.leftLeg.xScale = model.leftLeg.zScale = body[3];
		}
		if (pose == null) {
			if (previewIdle) {
				model.rightArm.xRot = 0;
				model.rightArm.zRot = 0.05f;
				model.leftArm.xRot = 0;
				model.leftArm.zRot = -0.05f;
			}
		} else {
			apply(model, pose);
		}
	}

	public static void apply(HumanoidModel<?> model, float[] pose) {
		float w = pose[Emotes.SIZE];
		set(model.head, pose, Emotes.HEAD, w);
		set(model.rightArm, pose, Emotes.RIGHT_ARM, w);
		set(model.leftArm, pose, Emotes.LEFT_ARM, w);
		set(model.rightLeg, pose, Emotes.RIGHT_LEG, w);
		set(model.leftLeg, pose, Emotes.LEFT_LEG, w);

		Matrix3f lean = rotation(pose, Emotes.BODY, w);
		if (lean != null) {
			for (ModelPart p : new ModelPart[]{model.body, model.head, model.rightArm, model.leftArm}) {
				carry(p, lean, HIPS);
			}
		}
		Matrix3f turn = rotation(pose, Emotes.ROOT, w);
		float mx = value(pose, Emotes.MOVE) * w, my = value(pose, Emotes.MOVE + 1) * w, mz = value(pose, Emotes.MOVE + 2) * w;
		ModelPart[] all = {model.body, model.head, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
		for (ModelPart p : all) {
			if (turn != null) {
				carry(p, turn, FEET);
			}
			p.x += mx;
			p.y += my;
			p.z += mz;
		}
	}

	private static void set(ModelPart part, float[] pose, int i, float w) {
		part.xRot = mix(part.xRot, pose[i], w);
		part.yRot = mix(part.yRot, pose[i + 1], w);
		part.zRot = mix(part.zRot, pose[i + 2], w);
	}

	private static float mix(float vanilla, float deg, float w) {
		return Float.isNaN(deg) ? vanilla : vanilla + ((float) Math.toRadians(deg) - vanilla) * w;
	}

	private static float value(float[] pose, int i) {
		return Float.isNaN(pose[i]) ? 0 : pose[i];
	}

	/** Rotation of a pose group (degrees, weighted), or null when it does not turn at all. */
	private static Matrix3f rotation(float[] pose, int i, float w) {
		float x = value(pose, i) * w, y = value(pose, i + 1) * w, z = value(pose, i + 2) * w;
		if (Math.abs(x) < 0.01f && Math.abs(y) < 0.01f && Math.abs(z) < 0.01f) {
			return null;
		}
		return new Matrix3f().rotationZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x));
	}

	/** Turns a part around {@code pivot} by {@code r}: its position moves along, its rotation is composed. */
	private static void carry(ModelPart part, Matrix3f r, Vector3f pivot) {
		Vector3f p = new Vector3f(part.x, part.y, part.z).sub(pivot);
		r.transform(p).add(pivot);
		part.x = p.x;
		part.y = p.y;
		part.z = p.z;
		float ox = part.xRot, oz = part.zRot;
		Matrix3f m = new Matrix3f(r).mul(new Matrix3f().rotationZYX(part.zRot, part.yRot, part.xRot));
		// back to the Z·Y·X angles ModelPart uses. Every rotation has two such angle sets; the one closest to the
		// part's own tilt is kept, so a figure turning around (e.g. ghast dance) does not get its head angles
		// flipped by 180° – other mods (EMF / Fresh Animations) read these angles and would turn the head upside down
		float sy = Math.max(-1, Math.min(1, -m.m02()));
		float y1 = (float) Math.asin(sy);
		float x1, z1;
		if (Math.abs(sy) < 0.9999f) {
			x1 = (float) Math.atan2(m.m12(), m.m22());
			z1 = (float) Math.atan2(m.m01(), m.m00());
		} else {
			x1 = (float) Math.atan2(-m.m21(), m.m11());
			z1 = 0;
		}
		float y2 = (float) Math.PI - y1, x2 = x1 + (float) Math.PI, z2 = z1 + (float) Math.PI;
		if (angleDist(x2, ox) + angleDist(z2, oz) < angleDist(x1, ox) + angleDist(z1, oz)) {
			part.xRot = wrap(x2, ox);
			part.yRot = y2;
			part.zRot = wrap(z2, oz);
		} else {
			part.xRot = wrap(x1, ox);
			part.yRot = y1;
			part.zRot = wrap(z1, oz);
		}
	}

	private static float angleDist(float a, float b) {
		float d = (float) Math.IEEEremainder(a - b, Math.PI * 2);
		return Math.abs(d);
	}

	/** {@code a} shifted by whole turns to lie closest to {@code near}. */
	private static float wrap(float a, float near) {
		return near + (float) Math.IEEEremainder(a - near, Math.PI * 2);
	}
}
