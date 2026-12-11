package snownee.snow.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.fabricmc.fabric.impl.attachment.sync.AttachmentChange;
import net.minecraft.world.level.Level;
import snownee.snow.SnowAccumulation;
import snownee.snow.SnowCommonConfig;

@Mixin(AttachmentChange.class)
abstract class AttachmentChangeMixin {
	/**
	 * A chunk attachment change can reach a client that has not loaded (or has already dropped) that chunk, which Fabric
	 * reports as "Received attachment change for unknown target". The client receives the data together with the chunk
	 * itself, so drop those changes for our attachment instead of spamming everyone's log.
	 */
	@Inject(method = "tryApply", at = @At("HEAD"), cancellable = true)
	private void srm$silenceUnknownTargetWarning(Level level, CallbackInfo ci) {
		if (!SnowCommonConfig.silenceUnknownTargetWarning) {
			return;
		}
		AttachmentChange change = (AttachmentChange) (Object) this;
		if (SnowAccumulation.CHUNK_DATA.identifier().equals(change.type().identifier())
				&& change.targetInfo().getTarget(level) == null) {
			ci.cancel();
		}
	}
}
