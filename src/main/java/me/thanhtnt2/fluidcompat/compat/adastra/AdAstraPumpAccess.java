package me.thanhtnt2.fluidcompat.compat.adastra;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

/**
 * Reads what the Water Pump hook needs from Ad Astra and Botarium by name, so Fluid Compat is not compiled against
 * either. Three things are read: the pump's output per tick (a static config value), the tank's capacity and what
 * it holds. On Forge, Botarium's amounts are millibuckets (its {@code FluidConstants.fromMillibuckets} returns its
 * argument), so the numbers can be used as they are.
 *
 * <p>Everything is resolved once into method handles. If any name is missing the whole access is "unavailable" and the
 * hook leaves the pump alone.
 */
final class AdAstraPumpAccess {

    private static final String PUMP_CLASS = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity";
    private static final String CONFIG_CLASS = "earth.terrarium.adastra.common.config.MachineConfig";

    private static final class Handles {
        final MethodHandle container;
        final MethodHandle firstFluid;
        final MethodHandle fluidAmount;
        final MethodHandle tankCapacity;
        final MethodHandle generationPerTick;

        Handles(MethodHandle container, MethodHandle firstFluid, MethodHandle fluidAmount,
                MethodHandle tankCapacity, MethodHandle generationPerTick) {
            this.container = container;
            this.firstFluid = firstFluid;
            this.fluidAmount = fluidAmount;
            this.tankCapacity = tankCapacity;
            this.generationPerTick = generationPerTick;
        }
    }

    // Resolved on first use, null when something is missing. Holder class: no work until the pump is first asked about.
    private static final class Holder {
        static final Handles HANDLES = resolve();
    }

    private AdAstraPumpAccess() {
    }

    static boolean isAvailable() {
        return Holder.HANDLES != null;
    }

    /** @return the millibuckets the pump makes per tick, as configured by Ad Astra */
    static long generationPerTick() throws Throwable {
        return (long) Holder.HANDLES.generationPerTick.invokeExact();
    }

    /** @return the millibuckets the pump's tank still has room for */
    static long freeSpace(Object pump) throws Throwable {
        Handles handles = Holder.HANDLES;
        Object container = handles.container.invokeExact(pump);
        Object held = handles.firstFluid.invokeExact(container);
        long amount = (long) handles.fluidAmount.invokeExact(held);
        long capacity = (long) handles.tankCapacity.invokeExact(container, 0);
        return capacity - amount;
    }

    private static Handles resolve() {
        try {
            ClassLoader loader = AdAstraPumpAccess.class.getClassLoader();
            Class<?> pumpType = Class.forName(PUMP_CLASS, false, loader);
            Method getContainer = pumpType.getMethod("getFluidContainer");
            Class<?> containerType = getContainer.getReturnType();
            Method getFirstFluid = containerType.getMethod("getFirstFluid");
            Class<?> holderType = getFirstFluid.getReturnType();
            Method getFluidAmount = holderType.getMethod("getFluidAmount");
            Method getTankCapacity = containerType.getMethod("getTankCapacity", int.class);
            Field generation = Class.forName(CONFIG_CLASS, false, loader).getField("waterPumpFluidGenerationPerTick");

            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodType objectToObject = MethodType.methodType(Object.class, Object.class);
            return new Handles(
                    lookup.unreflect(getContainer).asType(objectToObject),
                    lookup.unreflect(getFirstFluid).asType(objectToObject),
                    lookup.unreflect(getFluidAmount).asType(MethodType.methodType(long.class, Object.class)),
                    lookup.unreflect(getTankCapacity).asType(MethodType.methodType(long.class, Object.class, int.class)),
                    lookup.unreflectGetter(generation).asType(MethodType.methodType(long.class)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            FluidCompatLog.warn("[ad_astra] Water Pump hook cannot read the pump's tank or config ({}); "
                    + "the pump keeps its original behaviour", error.toString());
            return null;
        }
    }
}
