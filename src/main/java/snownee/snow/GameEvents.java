package snownee.snow;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import snownee.snow.block.PlainSnowLayerBlock;
import snownee.snow.block.SnowFenceGateBlock;
import snownee.snow.block.SnowSlabBlock;
import snownee.snow.block.SnowVariant;
import snownee.snow.block.entity.SnowBlockEntity;

public final class GameEvents {

	public static InteractionResult onItemUse(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		BlockPos pos = hitResult.getBlockPos();
		BlockState blockState = level.getBlockState(pos);
		if (!(blockState.getBlock() instanceof SnowVariant snowVariant)) {
			return InteractionResult.PASS;
		}
		ItemStack held = player.getMainHandItem();
		if (held.is(Items.DEBUG_STICK) || held.is(Items.SNOW)) {
			return InteractionResult.PASS;
		} else if (player.hasCorrectToolForDrops(Blocks.SNOW.defaultBlockState())) {
			if (playerCollectSnowball(level, pos, blockState, snowVariant) && !player.isCreative()) {
				Block.popResource(level, pos, new ItemStack(Items.SNOWBALL));
				held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
			}
			return InteractionResult.SUCCESS_SERVER;
		} else if (player.isSecondaryUseActive() && SnowCommonConfig.sneakSnowball) {
			if (playerCollectSnowball(level, pos, blockState, snowVariant)) {
				ItemStack snowball = new ItemStack(Items.SNOWBALL);
				if (!player.isCreative() || !player.getInventory().contains(snowball)) {
					if (!player.addItem(snowball)) {
						player.drop(snowball, false, Prediction.SERVER_ONLY);
					}
				}
			}
			return InteractionResult.SUCCESS_SERVER;
		} else if (SnowCommonConfig.rightClickToggleFancySnow && !SnowCommonConfig.restoreOriginalBlocks &&
				(blockState.getBlock() instanceof PlainSnowLayerBlock || snowVariant.srm$canRenderOverlay(blockState)) &&
				!player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() &&
				player.getOffhandItem().isEmpty()) {
			if (blockState.getBlock() instanceof SnowFenceGateBlock) {
				if (!isOnSnowLayerSideOrBottom(blockState, snowVariant, level, pos, hitResult)) {
					return InteractionResult.PASS;
				}
			} else if (blockState.getBlock() instanceof SnowSlabBlock && !hitResult.getDirection().getAxis().isHorizontal()) {
				return InteractionResult.PASS;
			}
			if (blockState.getBlock() instanceof PlainSnowLayerBlock) {
				restorePlainSnowLayer(level, pos, blockState);
				return InteractionResult.SUCCESS_SERVER;
			}
			if (snowVariant.srm$renderLayerOffset(blockState) == 0) {
				BlockState stateBelow = level.getBlockState(pos.below());
				if (stateBelow.is(BlockTags.SNOW) || stateBelow.hasProperty(BlockStateProperties.SNOWY)) {
					return InteractionResult.PASS;
				}
			}
			if (isFancySnowEverywhere() && blockState.getBlock() instanceof SnowLayerBlock) {
				BlockEntity blockEntity = level.getBlockEntity(pos);
				if (!(blockEntity instanceof SnowBlockEntity be) || (be.getContainedState().isAir() && be.options.renderOverlay)) {
					convertToPlainSnowLayer(level, pos, blockState);
					return InteractionResult.SUCCESS_SERVER;
				}
			}
			if (blockState.is(Blocks.SNOW)) {
				level.setBlock(
						pos,
						Hooks.copyProperties(blockState, CoreModule.SNOW_BLOCK.defaultBlockState()),
						Block.UPDATE_NEIGHBORS | Block.UPDATE_SUPPRESS_DROPS);
			}
			if (!(level.getBlockEntity(pos) instanceof SnowBlockEntity be)) {
				return InteractionResult.PASS;
			}
			if (!blockState.is(Blocks.SNOW) && blockState.getBlock() instanceof SnowLayerBlock && be.getContainedState().isAir()) {
				level.setBlock(
						pos,
						Hooks.copyProperties(blockState, Blocks.SNOW.defaultBlockState()),
						Block.UPDATE_NEIGHBORS | Block.UPDATE_SUPPRESS_DROPS);
			} else {
				be.options.renderOverlay = !be.options.renderOverlay;
				be.refresh();
			}
			return InteractionResult.SUCCESS_SERVER;
		}
		return InteractionResult.PASS;
	}

	private static boolean isFancySnowEverywhere() {
		return SnowCommonConfig.fancySnowEverywhere;
	}

	private static void convertToPlainSnowLayer(Level level, BlockPos pos, BlockState blockState) {
		level.setBlock(
				pos,
				Hooks.copyProperties(blockState, CoreModule.PLAIN_SNOW_BLOCK.defaultBlockState()),
				Block.UPDATE_NEIGHBORS | Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
	}

	private static void restorePlainSnowLayer(Level level, BlockPos pos, BlockState blockState) {
		level.setBlock(
				pos,
				Hooks.copyProperties(blockState, Blocks.SNOW.defaultBlockState()),
				Block.UPDATE_NEIGHBORS | Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
	}

	private static boolean isOnSnowLayerSideOrBottom(
			BlockState blockState,
			SnowVariant snowVariant,
			Level level,
			BlockPos pos,
			BlockHitResult hitResult) {
		if (hitResult.getDirection() == Direction.UP) {
			return false;
		}
		double snowHeight = snowVariant.srm$layers(blockState, level, pos) / 8.0D;
		return hitResult.getLocation().y - pos.getY() <= snowHeight + 1.0E-4D;
	}

	/**
	 * @return should drop snowball
	 */
	private static boolean playerCollectSnowball(Level level, BlockPos pos, BlockState state, SnowVariant snowVariant) {
		if (level.isClientSide()) {
			return false;
		}
		BlockState newState = snowVariant.srm$decreaseLayer(state, level, pos, true);
		level.setBlockAndUpdate(pos, newState);
		int layers = snowVariant.srm$layers(state, level, pos);
		BlockState snowState = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.max(layers, 1));
		level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(snowState));
		return layers > 0 || !state.hasProperty(SnowVariant.OPTIONAL_LAYERS);
	}

	public static boolean onDestroyedByPlayer(
			Level world,
			@Nullable Player player,
			BlockPos pos,
			BlockState state,
			BlockEntity blockEntity) {
		if ((player == null || player.isCreative()) && blockEntity instanceof SnowBlockEntity) {
			BlockState newState = ((SnowBlockEntity) blockEntity).getContainedState();
			world.setBlockAndUpdate(pos, newState);
			return false;
		}
		return true;
	}

}
