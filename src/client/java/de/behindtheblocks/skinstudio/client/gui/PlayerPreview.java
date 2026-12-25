package de.behindtheblocks.skinstudio.client.gui;

import de.behindtheblocks.skinstudio.client.render.ActiveCosmetic;
import de.behindtheblocks.skinstudio.client.render.CosmeticRenderData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Supplier;

/**
 * Interactive 3D player preview for GUI screens. It renders through the real entity pipeline,
 * so cosmetics look exactly as in the world (same layer, textures and animations).
 * Works in-game (uses the player's skin and render state) and in the main menu (own profile skin).
 */
public final class PlayerPreview {
	public enum Focus {
		FULL(0.8f, 0.1f), HEAD(1.5f, 0.47f), UPPER(1.5f, 0.2f), LEGS(1.5f, -0.27f);

		final float zoom;
		final float shift;

		Focus(float zoom, float shift) {
			this.zoom = zoom;
			this.shift = shift;
		}
	}

	public float yaw = -25;
	public float pitch = -6;
	/** Extra size factor (e.g. larger figure next to the main menu). */
	public float scale = 1f;
	/** Moves the figure down inside its frame (in blocks), leaving room for tall hats and torches. */
	public float lift = 0f;
	/** Emote shown in this preview (or null). */
	public String emote;
	/** Body proportions to show instead of the own ones (null = own). */
	public de.behindtheblocks.skinstudio.network.SkinStudioPayloads.Body bodyOverride;
	/** Restart the emote when it ends (wardrobe preview). */
	public boolean loopEmote;
	private long emoteStart;

	/** A fixed pose to show instead of an emote (emote editor), in the format of {@code Emotes.sample}; null = none. */
	public float[] poseOverride;
	/** Item held with {@link #poseOverride} (e.g. "minecraft:diamond"), or null. */
	public String itemOverride;

	// little 2D particles for emotes in the GUI (the world particles do not exist in a menu)
	private final java.util.List<float[]> sparks = new java.util.ArrayList<>();
	private long sparkLast;
	private float sparkAcc;
	private final java.util.Random sparkRandom = new java.util.Random();

	private void drawEmoteParticles(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		long now = System.nanoTime();
		float dt = sparkLast == 0 ? 0 : Math.min(0.1f, (now - sparkLast) / 1e9f);
		sparkLast = now;
		String id = poseOverride == null ? emote : null;
		if (!de.behindtheblocks.skinstudio.client.data.ClientSettings.get().particles) {
			sparks.clear();
			return;
		}
		float w = x1 - x0, h = y1 - y0, cx = (x0 + x1) / 2f;
		float rate = id == null ? 0 : switch (id) {
			case "mine", "woodpunch" -> 9;
			case "cookie", "potion", "heart" -> 5;
			case "diamonds", "cheer" -> 10;
			case "dance", "ghast_dance" -> 4;
			default -> 0;
		};
		java.util.Random r = sparkRandom;
		sparkAcc += rate * dt;
		while (sparkAcc >= 1 && sparks.size() < 80) {
			sparkAcc--;
			float px = cx, py = y0 + h * 0.5f;
			float vx = (r.nextFloat() - 0.5f) * 30, vy = -20 - r.nextFloat() * 30;
			float life = 0.8f + r.nextFloat() * 0.5f;
			float size = Math.max(2, h / 90f);
			int color = 0xFFFFFFFF;
			switch (id) {
				case "mine" -> {
					px = cx + w * 0.2f;
					py = y0 + h * 0.62f;
					vx = 10 + r.nextFloat() * 40;
					vy = -30 - r.nextFloat() * 40;
					color = 0xFF8A8A8A;
				}
				case "woodpunch" -> {
					px = cx + w * 0.2f;
					py = y0 + h * 0.5f;
					vx = 10 + r.nextFloat() * 40;
					vy = -20 - r.nextFloat() * 30;
					color = 0xFF7A5230;
				}
				case "cookie" -> {
					px = cx + w * 0.05f;
					py = y0 + h * 0.3f;
					vx = (r.nextFloat() - 0.5f) * 15;
					vy = 10 + r.nextFloat() * 15;
					color = 0xFFC4894A;
				}
				case "potion" -> {
					px = cx + w * 0.05f;
					py = y0 + h * 0.28f;
					vx = (r.nextFloat() - 0.5f) * 25;
					vy = -10 - r.nextFloat() * 15;
					color = 0xFF6F5AFF;
				}
				case "diamonds" -> {
					px = cx + w * 0.15f + (r.nextFloat() - 0.5f) * w * 0.2f;
					py = y0 + h * 0.45f;
					vy = -10 - r.nextFloat() * 15;
					color = 0xFF3CD0F0;
				}
				case "heart" -> {
					px = cx + (r.nextFloat() - 0.5f) * w * 0.2f;
					py = y0 + h * 0.12f;
					vx = (r.nextFloat() - 0.5f) * 10;
					vy = -15 - r.nextFloat() * 10;
					color = 0xFFE8344E;
					size *= 1.6f;
					life = 1.4f;
				}
				case "dance", "ghast_dance" -> {
					px = cx + (r.nextFloat() - 0.5f) * w * 0.5f;
					py = y0 + h * 0.15f;
					vy = -12 - r.nextFloat() * 10;
					size *= 1.4f;
					life = 1.3f;
					color = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.8f, 1f) | 0xFF000000;
				}
				case "cheer" -> {
					px = cx + (r.nextFloat() - 0.5f) * w * 0.3f;
					py = y0 + h * 0.15f;
					vx = (r.nextFloat() - 0.5f) * 40;
					vy = -40 - r.nextFloat() * 30;
					color = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.9f, 1f) | 0xFF000000;
				}
				default -> {
				}
			}
			sparks.add(new float[]{px, py, vx, vy, 0, life, size, Float.intBitsToFloat(color)});
		}
		boolean gravity = id != null && (id.equals("mine") || id.equals("woodpunch") || id.equals("cookie"));
		for (var it = sparks.iterator(); it.hasNext(); ) {
			float[] p = it.next();
			p[4] += dt;
			if (p[4] >= p[5]) {
				it.remove();
				continue;
			}
			p[2] *= 1 - 0.5f * dt;
			p[3] += (gravity ? 140 : -6) * dt;
			p[0] += p[2] * dt;
			p[1] += p[3] * dt;
			int a = (int) (255 * Math.min(1, (p[5] - p[4]) / 0.35f));
			int c = Float.floatToRawIntBits(p[7]);
			int sz = Math.max(1, Math.round(p[6]));
			int px = Math.round(p[0]), py = Math.round(p[1]);
			if (px >= x0 && py >= y0 && px + sz <= x1 && py + sz <= y1) {
				g.fill(px, py, px + sz, py + sz, a << 24 | c & 0xFFFFFF);
			}
		}
		if (id == null && sparks.isEmpty()) {
			sparkAcc = 0;
		}
	}

	public void playEmote(String id) {
		emote = id;
		emoteStart = System.nanoTime();
	}
	public Focus focus = Focus.FULL;
	private float zoom = 1;
	private float shift;
	private Supplier<PlayerSkin> skinLookup;
	/** Skin to show instead of the worn one (try-on in the skin list); null = current. */
	public de.behindtheblocks.skinstudio.skin.SkinData skinOverride;

	/** Screen y of the top of the head for a figure drawn into the box y0..y1 (e.g. to put a name tag right above it). */
	public float headTopY(int y0, int y1) {
		float h = y1 - y0;
		float size = h * 0.42f * zoom * scale;
		float feet = (y0 + y1) / 2f + (0.9f + 0.06f + shift * 1.8f + lift) * size;
		return feet - 1.875f * size;
	}

	/** Screen size of one skin pixel for a figure drawn into the box y0..y1. */
	public float pixelSize(int y0, int y1) {
		return (y1 - y0) * 0.42f * zoom * scale / 16f;
	}

	/** Drag rotates the model. */
	public void drag(double dx, double dy) {
		yaw = (yaw + (float) dx * 1.6f) % 360;
		pitch = Math.max(-35, Math.min(35, pitch - (float) dy * 0.8f));
	}

	public void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, List<ActiveCosmetic> cosmetics) {
		if (x1 - x0 < 8 || y1 - y0 < 8) {
			return; // no room (e.g. the window was minimised): drawing with size 0 breaks the matrices
		}
		try {
			drawFigure(g, x0, y0, x1, y1, cosmetics);
		} catch (RuntimeException e) {
			// a broken skin, cosmetic or another mod's hook must never take the menu down
			de.behindtheblocks.skinstudio.client.Guard.report("preview figure", e);
		}
	}

	private void drawFigure(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, List<ActiveCosmetic> cosmetics) {
		zoom += (focus.zoom - zoom) * 0.2f;
		shift += (focus.shift - shift) * 0.2f;
		AvatarRenderState state = createState();
		if (state == null) {
			return;
		}
		var bodyNow = bodyOverride != null ? bodyOverride : de.behindtheblocks.skinstudio.client.data.Wardrobe.get().body();
		if (!bodyNow.isNormal()) {
			state.setData(de.behindtheblocks.skinstudio.client.render.CosmeticRenderData.BODY, new float[]{bodyNow.height(), bodyNow.head(), bodyNow.arms(), bodyNow.legs()});
		}
		if (poseOverride != null) {
			state.setData(de.behindtheblocks.skinstudio.client.render.CosmeticRenderData.EMOTE, poseOverride);
		} else if (emote != null) {
			float[] pose = de.behindtheblocks.skinstudio.emote.Emotes.sample(emote, (System.nanoTime() - emoteStart) / 1e9f);
			if (pose == null && loopEmote) {
				emoteStart = System.nanoTime();
				pose = de.behindtheblocks.skinstudio.emote.Emotes.sample(emote, 0);
			} else if (pose == null) {
				emote = null;
			}
			state.setData(de.behindtheblocks.skinstudio.client.render.CosmeticRenderData.EMOTE, pose);
		}
		de.behindtheblocks.skinstudio.client.compat.NotEnoughAnimationsCompat.detach(state);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.scoreText = null;
		state.pose = Pose.STANDING;
		state.isCrouching = false;
		state.walkAnimationPos = 0;
		state.walkAnimationSpeed = 0;
		// the real player's movement must not leak into the still preview: cape at rest, no swimming/gliding/using
		state.capeFlap = 0;
		state.capeLean = 0;
		state.capeLean2 = 0;
		state.swimAmount = 0;
		state.isFallFlying = false;
		state.fallFlyingTimeInTicks = 0;
		state.isVisuallySwimming = false;
		state.isUsingItem = false;
		state.ticksUsingItem = 0;
		state.speedValue = 1;
		state.deathTime = 0;
		state.isUpsideDown = false;
		state.isAutoSpinAttack = false;
		state.hasRedOverlay = false;
		state.swingAnimation = 0;
		state.elytraRotX = 0.2617994f;
		state.elytraRotY = 0;
		state.elytraRotZ = -0.2617994f;
		state.isInvisible = false;
		state.bodyRot = 180 + yaw;
		state.yRot = 0;
		state.xRot = 0;
		state.ageInTicks = (System.nanoTime() / 1_000_000L % 3_600_000L) / 50f;
		state.boundingBoxWidth = 0.6f;
		state.boundingBoxHeight = 1.8f;
		state.scale = 1;
		// the emote's item (after the reset above: a spyglass needs the "using" flag)
		var held = poseOverride != null ? de.behindtheblocks.skinstudio.client.emote.ClientEmotes.item(itemOverride)
				: de.behindtheblocks.skinstudio.client.emote.ClientEmotes.itemOf(emote);
		if (held != null) {
			// also in the main menu: without a player the item is drawn with its plain model
			de.behindtheblocks.skinstudio.client.emote.ClientEmotes.hold(state, held, net.minecraft.client.Minecraft.getInstance().player);
		}
		if (skinOverride != null) {
			state.skin = de.behindtheblocks.skinstudio.client.skin.ClientSkins.toPlayerSkin(skinOverride, state.skin,
					de.behindtheblocks.skinstudio.client.data.ClientSettings.get().blinkSelf ? 0 : -1);
			java.util.List<ActiveCosmetic> all = new java.util.ArrayList<>(de.behindtheblocks.skinstudio.client.skin.ClientSkins.extrasFor(skinOverride));
			for (ActiveCosmetic c : cosmetics) {
				if (!c.asset().id().startsWith("skinpart:")) {
					all.add(c);
				}
			}
			cosmetics = all;
		}
		state.setData(CosmeticRenderData.COSMETICS, cosmetics);
		var shownSkin = skinOverride != null ? skinOverride
				: de.behindtheblocks.skinstudio.client.skin.SkinLibrary.get().find(de.behindtheblocks.skinstudio.client.data.Wardrobe.get().skin());
		state.setData(CosmeticRenderData.FACE_Y, de.behindtheblocks.skinstudio.client.skin.ClientSkins.faceOffset(shownSkin));
		state.setData(CosmeticRenderData.PREVIEW, true);
		state.showHat = state.showJacket = state.showLeftSleeve = state.showRightSleeve = state.showLeftPants = state.showRightPants = true;
		// the same overlay layers as in the world are hidden (3D voxels replace them, cosmetics may hide them);
		// otherwise flat layer and 3D voxels overlap and flicker while turning
		for (ActiveCosmetic c : cosmetics) {
			for (String layer : c.asset().definition.hideLayers) {
				switch (layer) {
					case "hat" -> state.showHat = false;
					case "jacket" -> state.showJacket = false;
					case "sleeves" -> state.showLeftSleeve = state.showRightSleeve = false;
					case "pants" -> state.showLeftPants = state.showRightPants = false;
					default -> {
					}
				}
			}
		}

		int h = y1 - y0;
		float size = h * 0.42f * zoom * scale;
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf xRotation = new Quaternionf().rotateX((float) Math.toRadians(pitch));
		rotation.mul(xRotation);
		Vector3f translation = new Vector3f(0, state.boundingBoxHeight / 2 + 0.06f + shift * 1.8f + lift, 0);
		g.entity(state, size, translation, rotation, xRotation, x0, y0, x1, y1);
		drawEmoteParticles(g, x0, y0, x1, y1);
	}

	/**
	 * A fresh render state for the preview – never the real player's one. That state carries whatever the
	 * player is doing in the world (crouching, swinging, items, cape physics) and other mods hook into it
	 * (e.g. Not Enough Animations), which made the still figure crouch or jitter.
	 */
	private AvatarRenderState createState() {
		Minecraft mc = Minecraft.getInstance();
		AvatarRenderState s = new AvatarRenderState();
		s.entityType = net.minecraft.world.entity.EntityTypes.PLAYER;
		PlayerSkin skin = null;
		if (mc.player != null) {
			skin = mc.player.getSkin(); // includes the BTB skin and the account cape
		} else {
			if (skinLookup == null) {
				try {
					skinLookup = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
				} catch (RuntimeException e) {
					skinLookup = DefaultPlayerSkin::getDefaultSkin;
				}
			}
			skin = skinLookup.get();
			var chosen = de.behindtheblocks.skinstudio.client.skin.SkinLibrary.get().find(de.behindtheblocks.skinstudio.client.data.Wardrobe.get().skin());
			if (chosen != null) {
				skin = de.behindtheblocks.skinstudio.client.skin.ClientSkins.toPlayerSkin(chosen, skin == null ? DefaultPlayerSkin.getDefaultSkin() : skin,
						de.behindtheblocks.skinstudio.client.data.ClientSettings.get().blinkSelf ? 0 : -1);
			}
			// the cape picked on the cape screen, also before joining a world
			skin = de.behindtheblocks.skinstudio.client.skin.ClientSkins.withCapeChoice(skin == null ? DefaultPlayerSkin.getDefaultSkin() : skin);
		}
		s.skin = skin == null ? DefaultPlayerSkin.getDefaultSkin() : skin;
		s.showCape = de.behindtheblocks.skinstudio.client.data.ClientSettings.get().showCape;
		return s;
	}
}
