package me.thanhtnt2.fluidcompat.compat.adastra;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

/** Ad Astra: the Water Pump makes water out of thin air; now the world pays for it. The hooks themselves are mixins. */
public final class AdAstraCompatModule implements CompatModule {

    public static final String ID = "ad_astra";

    private static final String CHARGE_VERDICT = "ad_astra_water_pump";
    private static final String THIN_VERDICT = "ad_astra_water_pump_thin";
    private static final String PUMP_CLASS = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "ad_astra";
    }

    @Override
    public String displayName() {
        return "Ad Astra (Water Pump)";
    }

    @Override
    public void initialize() {
        loadPumpClass();
        if (!CompatMixinState.hasVerdict(CHARGE_VERDICT)) {
            FluidCompatLog.warn("[ad_astra] Water Pump hook never got a verdict: its mixin config was not loaded "
                    + "(check that the jar manifest lists fluidcompat.compat.adastra.mixins.json)");
            return;
        }
        reportThinWater();
        if (!CompatMixinState.isApplied(CHARGE_VERDICT)) {
            FluidCompatLog.warn("[ad_astra] Water Pump hook is NOT allowed (see the [ad_astra_water_pump] line of this log); "
                    + "the pump keeps its original behaviour, which makes endless water");
            return;
        }
        if (!AdAstraPumpAccess.isAvailable()) {
            // The access logs what is missing; without it the hook leaves the pump alone
            return;
        }
        FluidCompatLog.info("[ad_astra] Water Pump hook allowed: the pump code has the expected shape and its tank can be read. "
                + "The first pump tick logs 'hook reached' if Mixin really injected it");
    }

    private static void loadPumpClass() {
        try {
            Class.forName(PUMP_CLASS, false, AdAstraCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
            // The verdict then stays "not allowed", which is the safe answer
        }
    }

    private static void reportThinWater() {
        if (!CompatMixinState.hasVerdict(THIN_VERDICT)) {
            FluidCompatLog.warn("[ad_astra] Water Pump thin water hook never got a verdict: its mixin config was not loaded "
                    + "(check that the jar manifest lists fluidcompat.compat.adastra.thinwater.mixins.json); "
                    + "the pump stops as soon as the water below it is no longer a full source");
            return;
        }
        if (CompatMixinState.isApplied(THIN_VERDICT)) {
            FluidCompatLog.info("[ad_astra] Water Pump thin water hook allowed. The first tick on a thin layer logs "
                    + "'kept running' if Mixin really injected it");
            return;
        }
        FluidCompatLog.warn("[ad_astra] Water Pump thin water hook is NOT allowed (see the [ad_astra_water_pump_thin] line); "
                + "the pump stops as soon as the water below it is thin");
    }
}
