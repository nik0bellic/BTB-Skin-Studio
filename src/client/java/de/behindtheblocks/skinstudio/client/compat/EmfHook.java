package de.behindtheblocks.skinstudio.client.compat;

import de.behindtheblocks.skinstudio.client.Guard;
import traben.entity_model_features.EMFAnimationApi;

/** Only loaded when Entity Model Features is installed (see {@link EmfBridge}). */
final class EmfHook extends EMFAnimationApi.EMFAnimationHook {
	static void register() throws Exception {
		EMFAnimationApi.registerAnimationHook(new EmfHook());
	}

	@Override
	public void onAnimationEnd(AnimationContext context, boolean wasCancelledByHook) {
		try {
			EmfBridge.afterEmfAnimation(context == null ? null : context.animatingModelRoot());
		} catch (Throwable t) {
			Guard.report("EMF emote pose", t);
		}
	}
}
