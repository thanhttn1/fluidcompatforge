package me.thanhtnt2.fluidcompat.compat.adastra;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Lets the Water Pump see a thin Flowing Fluids layer as the water source it needs.
 *
 * <p>The pump only runs while the cell below it is a full water source, and the world pays for its water out of that very
 * cell, so after a few ticks the cell holds fewer than 8 levels, which Minecraft calls flowing water, and the pump
 * stopped for good. With this hook it keeps running while the cell holds any water. The pump is still charged for every
 * tick: a cell that runs dry makes the world pay less than the pump wants, and the pump then simply waits.
 *
 * <p>Safety: this hook is only ever active while the charging hook ({@link AdAstraPumpBridge}) is known to be live,
 * because a pump that runs on thin water without being charged would make water out of nothing. If the charging hook
 * did not apply, this one answers exactly as the pump would have. It fails open: any problem gives the original answer.
 */
public final class AdAstraThinWater {

    private static final String HOOK_ID = "ad_astra.thin_water";

    private AdAstraThinWater() {
    }

    /** What the pump's "is the fluid below me {@code wanted}?" question gets. */
    public static boolean isWaterForPump(FluidState state, Fluid wanted) {
        if (state.is(wanted)) {
            return true;
        }
        if (wanted != Fluids.WATER || !isThinLayerAllowed(state)) {
            return false;
        }
        if (CompatMixinState.markHookReached(HOOK_ID)) {
            FluidCompatLog.info("[ad_astra] Water Pump kept running on a thin water layer for the first time");
        }
        return true;
    }

    private static boolean isThinLayerAllowed(FluidState state) {
        try {
            return state.getType() == Fluids.FLOWING_WATER
                    && state.getAmount() >= 1
                    && CompatMixinState.wasHookReached(AdAstraPumpBridge.HOOK_ID)
                    && FluidCompatApi.isReady()
                    && CompatGate.masterEnabled()
                    && FluidCompatModulesConfig.ADASTRA_PUMP_ENABLED.get()
                    && FluidCompatModulesConfig.ADASTRA_PUMP_DRAIN_THIN_WATER.get()
                    && FluidCompatApi.service().isFinite(Fluids.WATER);
        } catch (RuntimeException | LinkageError error) {
            FluidCompatLog.errorThrottled("adastra-thin-water", "Ad Astra Water Pump thin water check failed", error);
            return false;
        }
    }
}
