package snownee.snow.compat.diagonalfences;

import com.google.common.collect.BiMap;

import fuzs.diagonalblocks.common.api.v2.block.DiagonalFenceBlock;
import fuzs.diagonalblocks.common.api.v2.block.type.DiagonalBlockType;
import fuzs.diagonalblocks.common.api.v2.block.type.DiagonalBlockTypeImpl;
import fuzs.diagonalfences.common.DiagonalFences;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import snownee.kiwi.AbstractModule;
import snownee.kiwi.KiwiModule;
import snownee.kiwi.loader.event.PostInitEvent;
import snownee.snow.CoreModule;
import snownee.snow.SnowRealMagic;
import snownee.snow.block.SnowFenceBlock;
import snownee.snow.block.SnowVariant;
import snownee.snow.convert.CoveredBlockConverter;

@KiwiModule(value = DiagonalFencesCompat.ID, dependencies = DiagonalFencesCompat.ID)
public class DiagonalFencesCompat extends AbstractModule {
	public static final String ID = "diagonalfences";
	public static final DiagonalBlockType TYPE = new DiagonalBlockTypeImpl(
			"snowfences",
			SnowFenceBlock.class,
			_ -> SnowDiagonalFenceBlock::new,
			CrossCollisionBlock.NORTH,
			CrossCollisionBlock.EAST,
			CrossCollisionBlock.WEST,
			CrossCollisionBlock.SOUTH,
			CrossCollisionBlock.WATERLOGGED,
			SnowVariant.OPTIONAL_LAYERS) {
		@Override
		public Identifier id(String path) {
			return DiagonalFences.id(path);
		}
	};

	@Override
	public void addRegistries() {
		DiagonalBlockType.register(TYPE);
	}

	public static BiMap<Block, Block> getBlockConversions() {
		return TYPE.getBlockConversions();
	}

	@Override
	protected void postInit(PostInitEvent event) {
		event.enqueueWork(() -> CoreModule.CONVERTERS.converters.putBefore(
				SnowRealMagic.id("fence"),
				Identifier.fromNamespaceAndPath(ID, "fence"),
				new CoveredBlockConverter(DiagonalFenceBlock.class, Blocks.AIR.defaultBlockState()) {
					@Override
					public boolean accept(BlockState blockState) {
						return getBlockConversions().containsKey(normalFenceOf(blockState)) && super.accept(blockState);
					}

					@Override
					public BlockState result(BlockState blockState) {
						Block block = normalFenceOf(blockState);
						return getBlockConversions().getOrDefault(block, block).defaultBlockState();
					}

					private Block normalFenceOf(BlockState blockState) {
						//noinspection deprecation
						return BlockSoundSets.WOOD.equals(blockState.getSounds().orElse(null)) || blockState.is(BlockTags.WOODEN_FENCES) ?
								CoreModule.FENCE.get() :
								CoreModule.FENCE2.get();
					}
				}));
	}
}
