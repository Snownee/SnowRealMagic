package snownee.snow.util;

import java.util.List;
import java.util.function.BooleanSupplier;

import com.google.common.collect.ImmutableList;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.DebugMobSpawningCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import snownee.kiwi.loader.Platform;
import snownee.kiwi.util.GameObjectLookup;
import snownee.snow.GameEvents;
import snownee.snow.Hooks;
import snownee.snow.SnowAccumulation;
import snownee.snow.SnowCommonConfig;
import snownee.snow.SnowRealMagic;
import snownee.snow.block.ShapeCaches;
import snownee.snow.compat.diagonalfences.DiagonalFencesCompat;
import snownee.snow.compat.diagonalwalls.DiagonalWallsCompat;
import snownee.snow.compat.sereneseasons.SereneSeasonsCompat;
import snownee.snow.datagen.SRMDataGen;

@Mod(SnowRealMagic.ID)
public class CommonProxy {
	public static boolean fabricSeasons = Platform.isModLoaded("seasons");
	public static boolean sereneSeasons = Platform.isModLoaded("sereneseasons");
	public static ImmutableList<Block> snowBlocks = ImmutableList.of();

	public static boolean isHot(FluidState fluidState, Level level, BlockPos pos) {
		return fluidState.getType().getPickupSound().orElse(null) == SoundEvents.BUCKET_FILL_LAVA || fluidState.is(FluidTags.LAVA);
	}

	public static boolean weatherTick(ServerLevel level, BooleanSupplier action) {
		if (sereneSeasons) {
			return SereneSeasonsCompat.weatherTick(level, action);
		}
		return action.getAsBoolean();
	}

	public static boolean snowAccumulationNow(Level level) {
		if (!level.isRaining()) {
			return false;
		}
		if (SnowCommonConfig.snowAccumulationDuringSnowfall) {
			return true;
		}
		// there is no thundering in winter in Serene Seasons
		if (SnowCommonConfig.snowAccumulationDuringSnowstorm && (level.isThundering() || sereneSeasons)) {
			return true;
		}
		return false;
	}

	public static boolean shouldMeltByTemperature(Level level, BlockPos pos) {
		return shouldMeltByTemperature(level, pos, level.getBiome(pos), 1);
	}

	public static boolean shouldMeltByTemperature(Level level, BlockPos pos, Holder<Biome> biome, int layers) {
		if (SnowCommonConfig.snowNeverMelt) {
			return false;
		}
		if (sereneSeasons) {
			return SereneSeasonsCompat.shouldMelt(level, pos, biome);
		}
		if (shouldMeltInWarmBiome(level, pos, biome, layers)) {
			return true;
		}
		if (layers <= 1) {
			if (SnowCommonConfig.snowAccumulationMaxLayers < 9) {
				return false;
			}
			if (!(level.getBlockState(pos.below()).getBlock() instanceof SnowLayerBlock)) {
				return false;
			}
		}
		return SnowCommonConfig.snowNaturalMelt && skyLightEnoughToMelt(level, pos, layers);
	}

	public static boolean snowAndIceMeltInWarmBiomes(ResourceKey<Level> dimension, Holder<Biome> biome) {
		if (SnowCommonConfig.snowAndIceMeltInWarmBiomes) {
			return true;
		}
		if (sereneSeasons) {
			return SereneSeasonsCompat.snowAndIceMeltInWarmBiomes(dimension, biome);
		}
		return fabricSeasons;
	}

	public static boolean shouldMeltInWarmBiome(Level level, BlockPos pos, int layers) {
		if (sereneSeasons) {
			return SereneSeasonsCompat.shouldMelt(level, pos, level.getBiome(pos));
		}
		if (!SnowCommonConfig.snowAndIceMeltInWarmBiomes && !fabricSeasons) {
			return false;
		}
		return shouldMeltInWarmBiome(level, pos, level.getBiome(pos), layers);
	}

	public static boolean shouldMeltInWarmBiome(Level level, BlockPos pos, Holder<Biome> biome, int layers) {
		return snowAndIceMeltInWarmBiomes(level.dimension(), biome)
				&& biome.value().warmEnoughToRain(pos, level.getSeaLevel())
				&& skyLightEnoughToMelt(level, pos, layers);
	}

	public static boolean skyLightEnoughToMelt(Level level, BlockPos pos, int layers) {
		return level.getBrightness(LightLayer.SKY, layers == 8 ? pos.above() : pos) > 2;
	}

	public static boolean blockLightEnoughToMelt(Level level, BlockPos pos) {
		return level.getBrightness(LightLayer.BLOCK, pos) > SnowCommonConfig.snowPersistMaxLightLevel;
	}

	public static boolean shouldMeltInGeneral(Level level, BlockPos pos, int layers) {
		return shouldMeltByTemperature(level, pos, level.getBiome(pos), layers) || blockLightEnoughToMelt(level, pos);
	}

	public static boolean shouldMeltInGeneral(Level level, BlockPos pos) {
		return shouldMeltInGeneral(level, pos, 1);
	}

	public static boolean coldEnoughToSnow(LevelReader level, BlockPos pos, Holder<Biome> biome) {
		if (sereneSeasons) {
			return SereneSeasonsCompat.coldEnoughToSnow(level, pos, biome);
		}
		return biome.value().coldEnoughToSnow(pos, level.getSeaLevel());
	}

	/**
	 * Changes whenever the precipitation of a biome would flip; only SereneSeasons makes that time dependent, vanilla
	 * temperature only depends on the biome and the position.
	 */
	public static int seasonStamp(Level level) {
		if (sereneSeasons) {
			return SereneSeasonsCompat.seasonStamp(level);
		}
		return 0;
	}

	public static boolean isWinter(Level level, BlockPos pos, Holder<Biome> biome) {
		if (sereneSeasons) {
			return SereneSeasonsCompat.isWinter(level, pos, biome);
		}
		return false;
	}

	public CommonProxy(IEventBus eventBus) {
		SnowAccumulation.register(eventBus);
		SnowAccumulation.init();
		eventBus.addListener(SRMDataGen::onGatherData);
		if (FMLEnvironment.getDist().isClient()) {
			ClientProxy.onInitializeClient(eventBus);
		}
		NeoForge.EVENT_BUS.addListener(
				RegisterCommandsEvent.class, event -> {
					if (SnowCommonConfig.debugSpawningCommand) {
						DebugMobSpawningCommand.register(event.getDispatcher());
					}
				});
		NeoForge.EVENT_BUS.addListener(
				PlayerInteractEvent.RightClickBlock.class, event -> {
					InteractionResult result = GameEvents.onItemUse(
							event.getEntity(),
							event.getLevel(),
							event.getHand(),
							event.getHitVec());
					if (result != InteractionResult.PASS) {
						event.setCancellationResult(result);
						event.setCanceled(true);
					}
				});
		NeoForge.EVENT_BUS.addListener(
				BreakBlockEvent.class, event -> {
					if (!(event.getLevel() instanceof ServerLevel level)) {
						return;
					}
					BlockEntity blockEntity = level.getBlockEntity(event.getPos());
					if (!GameEvents.onDestroyedByPlayer(
							level,
							event.getPlayer(),
							event.getPos(),
							event.getState(),
							blockEntity)) {
						event.setNotifyClient(true);
						event.setCanceled(true);
					}
				});
		NeoForge.EVENT_BUS.addListener(
				TagsUpdatedEvent.class, event -> {
					ShapeCaches.invalidateAll();
				});
		NeoForge.EVENT_BUS.addListener(
				ChunkEvent.Load.class, event -> {
					if (event.getLevel() instanceof ServerLevel) {
						Hooks.restoreOriginalBlocks(event.getChunk());
						if (event.isNewChunk()) {
							SnowAccumulation.initializeChunk(event.getChunk());
						}
					}
				});
		if (sereneSeasons) {
			SnowRealMagic.LOGGER.info("SereneSeasons detected. Overriding weather behavior.");
		}
	}

	public static List<Block> allSnowBlocks() {
		if (snowBlocks.isEmpty()) {
			var list = ImmutableList.<Block>builder();
			list.addAll(GameObjectLookup.all(BuiltInRegistries.BLOCK, SnowRealMagic.ID).toList());
			if (Platform.isModLoaded("diagonalfences")) {
				DiagonalFencesCompat.getBlockConversions().values().forEach(list::add);
			}
			if (Platform.isModLoaded("diagonalwalls")) {
				DiagonalWallsCompat.getBlockConversions().values().forEach(list::add);
			}
			snowBlocks = list.build();
		}
		return snowBlocks;
	}
}
