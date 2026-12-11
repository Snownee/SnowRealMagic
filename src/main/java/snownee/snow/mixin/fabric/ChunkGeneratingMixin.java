package snownee.snow.mixin.fabric;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import snownee.snow.Hooks;

@Mixin(ChunkStatusTasks.class)
abstract class ChunkGeneratingMixin {
	/**
	 * The single place where a {@link LevelChunk} is finished, for both worldgen and disk loads: a chunk read from disk
	 * arrives as an ImposterProtoChunk wrapping its already constructed level chunk. restoreOriginalBlocks applies to
	 * both and is a no-op unless the option is enabled.
	 */
	@ModifyReturnValue(method = "method_60553", at = @At("TAIL"))
	private static ChunkAccess onChunkFull(final ChunkAccess original) {
		Hooks.restoreOriginalBlocks((LevelChunk) original);
		return original;
	}
}
