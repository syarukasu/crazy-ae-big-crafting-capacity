package com.syaru.crazycapacity;

import appeng.api.networking.crafting.ICraftingPlan;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Optional;
import java.util.function.Function;

/** Soft-reflection bridge connecting CrazyAE Big Crafting Capacity to ACO API v5. */
public final class AcoV5CapacityBridge {

    private static final String ACO_V5_CLASS = "com.syaru.ae2craftingoptimizer.unified.AcoV5";
    private static volatile boolean resolved;
    private static volatile Method inspectPlanMethod;
    private static volatile Method exactBytesMethod;
    private static volatile Method simulationMethod;

    private AcoV5CapacityBridge() {
    }

    public record PlanInfo(BigInteger exactBytes, boolean simulation) {
    }

    public static void registerCapacityProvider() {
        try {
            final Class<?> api = Class.forName(ACO_V5_CLASS, false, AcoV5CapacityBridge.class.getClassLoader());
            if (api.getField("API_VERSION").getInt(null) < 5) {
                return;
            }
            final Method register = api.getMethod("registerCapacityProvider", Function.class);
            final Function<Object, BigInteger> provider = cpu ->
                    cpu instanceof ExactCpuCapacity exact ? exact.ccb$getExactStorageCapacity() : null;
            register.invoke(null, provider);
        } catch (final ReflectiveOperationException | LinkageError ignored) {
            // ACO v5 not installed; standalone mode continues safely.
        }
    }

    public static Optional<PlanInfo> inspectPlan(final ICraftingPlan plan) {
        if (plan == null) {
            return Optional.empty();
        }
        ensureResolved();
        if (inspectPlanMethod == null) {
            return Optional.empty();
        }
        try {
            final Object opt = inspectPlanMethod.invoke(null, plan);
            if (!(opt instanceof Optional<?> result) || result.isEmpty()) {
                return Optional.empty();
            }
            final Object view = result.get();
            final BigInteger bytes = (BigInteger) exactBytesMethod.invoke(view);
            final boolean sim = (boolean) simulationMethod.invoke(view);
            return Optional.of(new PlanInfo(bytes, sim));
        } catch (final ReflectiveOperationException | RuntimeException ignored) {
            return Optional.empty();
        }
    }

    private static void ensureResolved() {
        if (resolved) {
            return;
        }
        synchronized (AcoV5CapacityBridge.class) {
            if (resolved) {
                return;
            }
            try {
                final ClassLoader loader = AcoV5CapacityBridge.class.getClassLoader();
                final Class<?> api = Class.forName(ACO_V5_CLASS, false, loader);
                if (api.getField("API_VERSION").getInt(null) >= 5) {
                    inspectPlanMethod = api.getMethod("inspectPlan", Object.class);
                    final Class<?> viewClass = Class.forName(
                            "com.syaru.ae2craftingoptimizer.v3.api.v5.AcoPlanView", false, loader);
                    exactBytesMethod = viewClass.getMethod("exactBytes");
                    simulationMethod = viewClass.getMethod("simulation");
                }
            } catch (final ReflectiveOperationException | LinkageError ignored) {
                inspectPlanMethod = null;
            }
            resolved = true;
        }
    }
}
