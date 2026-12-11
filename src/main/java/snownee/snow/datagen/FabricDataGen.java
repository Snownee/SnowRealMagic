package snownee.snow.datagen;

import java.util.concurrent.CompletableFuture;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import snownee.kiwi.datagen.KiwiLanguageProvider;
import snownee.snow.SnowRealMagic;

/**
 * Registers the Fabric based providers on NeoForge's data generator.
 * <p>
 * Fabric's own generator is not used: it only starts from a {@code -Dfabric-api.datagen} launch with a
 * {@code fabric-datagen} entrypoint in {@code fabric.mod.json}, and a NeoForge mod has neither, so providers
 * registered there never run. The providers only need a {@link FabricPackOutput}, which the loader can still build
 * for this mod, so they go straight onto NeoForge's generator.
 * <p>
 * Loaded reflectively by {@link SRMDataGen} on purpose, see there.
 */
public final class FabricDataGen {

	private FabricDataGen() {
	}

	public static void register(GatherDataEvent.Server event) {
		ModContainer container = FabricLoader.getInstance().getModContainer(SnowRealMagic.ID).orElseThrow();
		DataGenerator generator = event.getGenerator();
		FabricPackOutput output = new FabricPackOutput(container, generator.getPackOutput().getOutputFolder(), false);
		CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();
		generator.addProvider(true, new SRMBlockTagsProvider(output, lookupProvider));
		generator.addProvider(true, new SRMLootTableProvider(output, lookupProvider));
		generator.addProvider(true, new KiwiLanguageProvider(output, lookupProvider));
	}
}
