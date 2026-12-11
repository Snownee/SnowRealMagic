package snownee.snow.compat.sereneseasons;

import java.lang.reflect.Field;
import java.util.function.BooleanSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.config.SeasonsConfig;
import sereneseasons.init.ModConfig;
import sereneseasons.init.ModTags;
import sereneseasons.season.SeasonHooks;

public class SereneSeasonsCompat {
	// since 26.1.2.0.11, generateSnowAndIce is split into generateSnow and generateIce
	private static final Field LEGACY_GENERATE_SNOW_AND_ICE = getField(SeasonsConfig.class, "generateSnowAndIce");

	private static Field getField(Class<?> type, String name) {
		try {
			return type.getField(name);
		} catch (NoSuchFieldException e) {
			return null;
		}
	}

	private static boolean generatesSnowOrIce() {
		if (LEGACY_GENERATE_SNOW_AND_ICE == null) {
			return ModConfig.seasons.generateSnow || ModConfig.seasons.generateIce;
		}
		try {
			return LEGACY_GENERATE_SNOW_AND_ICE.getBoolean(ModConfig.seasons);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	public static boolean shouldMelt(Level level, BlockPos pos, Holder<Biome> biome) {
		if (!snowAndIceMeltInWarmBiomes(level.dimension(), biome)) {
			return false;
		}
		Season.SubSeason subSeason = SeasonHelper.getSeasonState(level).getSubSeason();
		SeasonsConfig.SeasonProperties meltInfo = ModConfig.seasons.getSeasonProperties(subSeason);
		if (meltInfo == null) {
			return false;
		}
		return meltInfo.meltChance() > 0 && meltInfo.meltRolls() > 0 && !coldEnoughToSnow(level, pos, biome);
	}

	public static boolean snowAndIceMeltInWarmBiomes(ResourceKey<Level> dimension, Holder<Biome> biome) {
		if (!generatesSnowOrIce()) {
			return false;
		}
		if (biome.is(ModTags.Biomes.BLACKLISTED_BIOMES)) {
			return false;
		}
		if (!ModConfig.seasons.isDimensionWhitelisted(dimension)) {
			return false;
		}
		return true;
	}

	public static boolean coldEnoughToSnow(LevelReader level, BlockPos pos, Holder<Biome> biome) {
		return SeasonHooks.getPrecipitationAtTickIceAndSnowHook(level, biome.value(), pos, level.getSeaLevel()) == Biome.Precipitation.SNOW;
	}

	public static int seasonStamp(Level level) {
		return SeasonHelper.getSeasonState(level).getSubSeason().ordinal();
	}

	public static boolean isWinter(Level level, BlockPos pos, Holder<Biome> biome) {
		if (!isSeasonal(level.dimension(), biome)) {
			return false;
		}
		return SeasonHelper.getSeasonState(level).getSeason() == Season.WINTER;
	}

	public static boolean isSeasonal(ResourceKey<Level> dimension, Holder<Biome> biome) {
		return !biome.is(ModTags.Biomes.BLACKLISTED_BIOMES) && !biome.is(ModTags.Biomes.TROPICAL_BIOMES) &&
				ModConfig.seasons.isDimensionWhitelisted(dimension);
	}

	public static boolean weatherTick(ServerLevel level, BooleanSupplier action) {
		if (!ModConfig.seasons.isDimensionWhitelisted(level.dimension())) {
			return false;
		}
		Season.SubSeason subSeason = SeasonHelper.getSeasonState(level).getSubSeason();
		// we assume that winter is always snowy
		if (subSeason.getSeason() == Season.WINTER) {
			return action.getAsBoolean();
		}
		SeasonsConfig.SeasonProperties meltInfo = ModConfig.seasons.getSeasonProperties(subSeason);
		if (meltInfo == null) {
			return action.getAsBoolean();
		}
		int meltRolls = meltInfo.meltRolls();
		if (meltRolls == 0) {
			return false;
		}
		float meltChance = meltInfo.meltChance() * 0.01f;
		if (meltChance == 0) {
			return false;
		}
		boolean result = false;
		for (int i = 0; i < meltRolls; i++) {
			if (level.getRandom().nextFloat() < meltChance && action.getAsBoolean()) {
				result = true;
			}
		}
		return result;
	}
}
