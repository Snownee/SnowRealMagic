package snownee.snow.block;

import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

public class PlainSnowLayerBlock extends SnowLayerBlock implements SnowVariant {
	public PlainSnowLayerBlock(Properties properties) {
		super(properties);
	}

	@Override
	public boolean srm$canRenderOverlay(BlockState blockState) {
		return false;
	}
}
