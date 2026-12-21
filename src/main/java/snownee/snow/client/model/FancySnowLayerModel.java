package snownee.snow.client.model;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.blockgetter.v2.FabricBlockGetter;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.VoxelShape;
import snownee.snow.SnowCommonConfig;
import snownee.snow.SnowRealMagic;
import snownee.snow.block.SnowVariant;
import snownee.snow.block.entity.RenderData;
import snownee.snow.util.ClientProxy;

public class FancySnowLayerModel extends WrapperBlockStateModel {

	private static final int SIDE_DEPTH = 7;
	private static final Set<Block> BLACKLIST = Set.of(Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW);
	private static final double MIN_SIDE_HEIGHT = SIDE_DEPTH / 16.0D;
	private static final ExtraModelKey<BlockStateModel>[] MODEL_KEYS = createModelKeys();
	private static final @Nullable BlockStateModel[] MODEL_CACHE = new BlockStateModel[9];
	private static final ExtraModelKey<BlockStateModel> SLAB_MODEL_KEY = ExtraModelKey.create(() -> "SRM Snow Side Slab");
	private static @Nullable BlockStateModel slabModelCache;

	@SuppressWarnings("unchecked")
	private static ExtraModelKey<BlockStateModel>[] createModelKeys() {
		ExtraModelKey<BlockStateModel>[] keys = new ExtraModelKey[9];
		for (int layers = 1; layers <= 8; layers++) {
			int layer = layers;
			keys[layers] = ExtraModelKey.create(() -> "SRM Fancy Snow Layer " + layer);
		}
		return keys;
	}

	public static ExtraModelKey<BlockStateModel> modelKey(int layers) {
		return MODEL_KEYS[layers];
	}

	public static Identifier modelId(int layers) {
		return SnowRealMagic.id("block/snow_side_height" + layers * 2);
	}

	public static ExtraModelKey<BlockStateModel> slabModelKey() {
		return SLAB_MODEL_KEY;
	}

	public static Identifier slabModelId() {
		return SnowRealMagic.id("block/snow_side_slab");
	}

	public static void clearModelCache() {
		Arrays.fill(MODEL_CACHE, null);
		slabModelCache = null;
	}

	private static BlockStateModel getFancyModel(int layers) {
		BlockStateModel model = MODEL_CACHE[layers];
		if (model == null) {
			model = ClientProxy.getExtraBlockModel(modelKey(layers));
			MODEL_CACHE[layers] = model;
		}
		return model;
	}

	private static BlockStateModel getSlabModel() {
		if (slabModelCache == null) {
			slabModelCache = ClientProxy.getExtraBlockModel(SLAB_MODEL_KEY);
		}
		return slabModelCache;
	}

	public FancySnowLayerModel(BlockStateModel model) {
		super(model);
	}

	@Override
	public void emitQuads(
			QuadEmitter emitter,
			BlockAndTintGetter level,
			BlockPos pos,
			BlockState state,
			RandomSource random,
			Predicate<@Nullable Direction> cullTest) {
		int layers = state.getValue(SnowLayerBlock.LAYERS);
		BlockState actualState = level.getBlockState(pos);
		if (!shouldUseExtendedModel(level, pos, actualState, layers)) {
			super.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}
		double renderLayerOffset = actualState.getBlock() instanceof SnowVariant snowVariant ?
				snowVariant.srm$renderLayerOffset(actualState) :
				0;
		if (renderLayerOffset != 0) {
			// The snow layer is rendered above a camo block inside the same block position (e.g. a snow-covered
			// slab), which uses its own shorter side snow texture.
			((FabricBlockStateModel) getSlabModel()).emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}
		BlockPos belowPos = pos.below();
		BlockState belowState = level.getBlockState(belowPos);
		if (!hasTallSide(level, belowPos, belowState)) {
			super.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}
		((FabricBlockStateModel) getFancyModel(layers)).emitQuads(emitter, level, pos, state, random, dir -> {
			if (dir == null || dir.getAxis().isVertical()) {
				return cullTest.test(dir);
			}
			if (!cullTest.test(dir)) {
				return false;
			}
			return !Block.shouldRenderFace(belowState, level.getBlockState(belowPos.relative(dir)), dir);
		});
	}

	private static boolean shouldUseExtendedModel(BlockAndTintGetter level, BlockPos pos, BlockState actualState, int layers) {
		Block actualBlock = actualState.getBlock();
		if (actualBlock != Blocks.SNOW) {
			Object data = ((FabricBlockGetter) level).getBlockEntityRenderData(pos);
			if (data instanceof RenderData renderData && renderData.options().renderOverlay &&
					actualBlock instanceof SnowVariant snowVariant && snowVariant.srm$canRenderOverlay(actualState)) {
				// Replace the old overlay rendering everywhere it used to be enabled.
				return true;
			}
		}
		if (!SnowCommonConfig.fancySnowEverywhere || layers == 8) {
			return false;
		}
		if (actualBlock instanceof SnowVariant snowVariant && !snowVariant.srm$canRenderOverlay(actualState)) {
			return false;
		}
		if (actualBlock instanceof EntityBlock) {
			// Snow layers with block entities manage their overlay through SnowBlockEntity#options.
			return false;
		}
		return actualBlock instanceof SnowLayerBlock;
	}

	private static boolean hasTallSide(BlockAndTintGetter level, BlockPos belowPos, BlockState belowState) {
		if (belowState.isAir() || BLACKLIST.contains(belowState.getBlock()) || belowState.hasProperty(BlockStateProperties.SNOWY)) {
			return false;
		}
		VoxelShape shape = belowState.getCollisionShape(level, belowPos);
		if (shape.isEmpty()) {
			return false;
		}
		double top = shape.max(Direction.Axis.Y);
		return top >= 1.0D - 1.0E-4D && top - shape.min(Direction.Axis.Y) >= MIN_SIDE_HEIGHT;
	}
}
