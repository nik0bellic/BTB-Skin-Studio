package de.behindtheblocks.skinstudio.client.mixin;

import de.behindtheblocks.skinstudio.client.render.CosmeticRenderData;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies a playing emote on top of the vanilla pose (blended in and out). Cosmetics follow automatically. */
@Mixin(value = PlayerModel.class, priority = 500) // with EMF the pose is re-applied after its animation (EmfBridge)
public abstract class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void btbSkinStudio$emote(AvatarRenderState state, CallbackInfo ci) {
		try {
			btbSkinStudio$emoteImpl(state, ci);
		} catch (RuntimeException | LinkageError e) {
			de.behindtheblocks.skinstudio.client.Guard.report("emote pose", e);
		}
	}

	private void btbSkinStudio$emoteImpl(AvatarRenderState state, CallbackInfo ci) {
		PlayerModel model = (PlayerModel) (Object) this;
		float[] body = state.getData(CosmeticRenderData.BODY);
		float[] pose = state.getData(CosmeticRenderData.EMOTE);
		boolean preview = Boolean.TRUE.equals(state.getData(CosmeticRenderData.PREVIEW));
		boolean previewIdle = pose == null && preview;
		// with Entity Model Features the pose is applied again after EMF animated the model (see EmfBridge)
		boolean emf = de.behindtheblocks.skinstudio.client.compat.EmfBridge.active();
		float[] vanilla = emf ? de.behindtheblocks.skinstudio.client.emote.EmotePoser.snapshot(model) : null;
		de.behindtheblocks.skinstudio.client.emote.EmotePoser.applyAll(model, body, pose, previewIdle);
		de.behindtheblocks.skinstudio.client.compat.EmfBridge.remember(model, body, pose, previewIdle, preview, vanilla);
	}
}
