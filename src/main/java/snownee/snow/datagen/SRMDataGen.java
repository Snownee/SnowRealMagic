package snownee.snow.datagen;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * NeoForge's data generation hook, registered from {@code CommonProxy} on the mod bus.
 * <p>
 * This class is loaded on every launch, while the providers need Fabric's data generation API, which the mod neither
 * ships (see the jarJar list) nor declares as a dependency. So the providers live in {@link #BRIDGE_CLASS} and are
 * only resolved when a data run actually fires the event: a normal launch never touches a class that is not there,
 * and a data run without the Fabric API fails with a clear message instead of a linker error.
 */
public final class SRMDataGen {
	private static final String BRIDGE_CLASS = "snownee.snow.datagen.FabricDataGen";

	private SRMDataGen() {
	}

	public static void onGatherData(GatherDataEvent.Server event) {
		try {
			Method register = Class.forName(BRIDGE_CLASS).getMethod("register", GatherDataEvent.Server.class);
			register.invoke(null, event);
		} catch (ClassNotFoundException e) {
			throw new IllegalStateException("Fabric data generation API is missing from the classpath", e);
		} catch (NoSuchMethodException | IllegalAccessException e) {
			throw new IllegalStateException("Failed to start data generation", e);
		} catch (InvocationTargetException e) {
			throw new IllegalStateException("Data generation failed", e.getCause());
		}
	}
}
