package snownee.snow.mixin.fabric;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import snownee.snow.Hooks;
import snownee.snow.SnowAccumulation;

@Mixin(ChunkStatusTasks.class)
abstract class ChunkGeneratingMixin {
	/**
	 * The single place where a {@link LevelChunk} is finished, for both worldgen and disk loads: a chunk read from disk
	 * arrives as an {@link ImposterProtoChunk} wrapping its already constructed level chunk. The initial snow state is
	 * only for freshly generated chunks, while {@link Hooks#restoreOriginalBlocks} applies to both and is a no-op unless
	 * the option is enabled.
	 */
	@ModifyReturnValue(method = "lambda$full$0", at = @At("TAIL"))
	private static ChunkAccess onChunkFull(final ChunkAccess original, @Local(name = "protoChunk") ProtoChunk protoChunk) {
		LevelChunk levelChunk = (LevelChunk) original;
		if (!(protoChunk instanceof ImposterProtoChunk)) {
			SnowAccumulation.initializeChunk(levelChunk);
		}
		Hooks.restoreOriginalBlocks(levelChunk);
		return original;
	}
}
