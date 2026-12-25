package de.behindtheblocks.skinstudio.client.mixin;

import net.minecraft.client.model.player.PlayerCapeModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records the pose of a player model right before it is drawn (see {@code FinalPoses}). */
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererMixin {
	@Inject(method = "prepareModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
	private void btbSkinStudio$recordPose(ModelFeatureRenderer.Submit<?> submit, CallbackInfo ci) {
		try {
			if (submit.model() instanceof PlayerModel m && !(m instanceof PlayerCapeModel) && submit.state() instanceof AvatarRenderState s) {
				de.behindtheblocks.skinstudio.client.render.FinalPoses.record(m, s);
			}
		} catch (RuntimeException | LinkageError e) {
			de.behindtheblocks.skinstudio.client.Guard.report("record model pose", e);
		}
	}
}
