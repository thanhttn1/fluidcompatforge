package me.thanhtnt2.fluidcompat.compat.adastra;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import java.util.List;

/**
 * Charges the world for the water an Ad Astra Water Pump makes. Called from the mixin on the pump's {@code canPump}
 * answer, which the pump asks right before it makes its water in the same tick. Has no reference to Ad Astra classes.
 *
 * <p>Ad Astra's pump never removes a block: every tick it adds a fixed amount to its tank while a water source is below
 * it. The hook turns "may run" into "may run if the world pays for this tick's water". The pump is paid for exactly what
 * fits in its tank ({@code min(output per tick, free space)}), because a pump with less room inserts less.
 */
public final class AdAstraPumpBridge {

    /** Id used by the thin water hook to know the charging hook is live; see {@link AdAstraThinWater}. */
    static final String HOOK_ID = "ad_astra.water_pump";

    private AdAstraPumpBridge() {
    }

    /**
     * @param originalAnswer what Ad Astra's own {@code canPump} decided
     * @return what {@code canPump} should answer
     */
    public static boolean decide(BlockEntity pump, AdAstraPumpState state, boolean originalAnswer) {
        if (!originalAnswer || state.isSwitchedOff()) {
            return originalAnswer;
        }
        try {
            boolean answer = settle(pump, state);
            state.recordSuccess();
            return answer;
        } catch (Throwable error) {
            // Fail open: a broken hook must never stop the pump from working, and never makes it hang the server.
            // Throwable on purpose: the method handles declare it, and a LinkageError is just as harmless here.
            if (error instanceof VirtualMachineError virtualMachineError) {
                throw virtualMachineError;
            }
            FluidCompatLog.errorThrottled("adastra-water-pump",
                    "Ad Astra Water Pump hook failed at " + pump.getBlockPos().toShortString(), error);
            if (state.recordFailure()) {
                FluidCompatLog.warn("[ad_astra] Water Pump hook failed 5 times in a row at {}; it is switched off for that "
                        + "pump until the game restarts", pump.getBlockPos().toShortString());
            }
            return originalAnswer;
        }
    }

    private static boolean settle(BlockEntity pump, AdAstraPumpState state) throws Throwable {
        if (!(pump.getLevel() instanceof ServerLevel level) || !FluidCompatApi.isReady() || !isEnabled()) {
            return true;
        }
        if (!FluidCompatApi.service().isFinite(Fluids.WATER) || !AdAstraPumpAccess.isAvailable()) {
            return true;
        }
        long wantMillibuckets = wantedMillibuckets(pump);
        if (wantMillibuckets <= 0L) {
            return true;
        }
        if (state.tryUsePaid(wantMillibuckets)) {
            return true;
        }
        BlockPos pumpPos = pump.getBlockPos();
        AdAstraPumpState.Outcome outcome = state.settle(wantMillibuckets, FluidCompatApi.MILLIBUCKETS_PER_LEVEL,
                levels -> payLevels(level, pump, pumpPos, levels));
        CompatMixinState.markHookReached(HOOK_ID);
        reportFirstUse(outcome, wantMillibuckets);
        if (outcome == AdAstraPumpState.Outcome.UNMANAGED) {
            return true;
        }
        return outcome == AdAstraPumpState.Outcome.PAID;
    }

    private static boolean isEnabled() {
        return CompatGate.masterEnabled() && FluidCompatModulesConfig.ADASTRA_PUMP_ENABLED.get();
    }

    // What the pump will really insert this tick: its output, cut to what its tank still has room for
    private static long wantedMillibuckets(BlockEntity pump) throws Throwable {
        long generation = AdAstraPumpAccess.generationPerTick();
        if (generation <= 0L) {
            return 0L;
        }
        long freeSpace = AdAstraPumpAccess.freeSpace(pump);
        return Math.min(generation, freeSpace);
    }

    // The cell below the pump is where the water comes from; the intake service looks further when it holds too little
    private static int payLevels(ServerLevel level, BlockEntity pump, BlockPos pumpPos, int levels) {
        FluidIntakeRequest request = new FluidIntakeRequest(
                level, pumpPos, machineIdOf(pump), Fluids.WATER, levels, List.of(pumpPos.below()));
        FluidIntakeResult result = FluidCompatApi.service().requestIntake(request);
        return result.managed() ? Math.max(0, result.drainedLevels()) : -1;
    }

    private static ResourceLocation machineIdOf(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompatApi.MOD_ID, "unknown_ad_astra_pump");
    }

    private static void reportFirstUse(AdAstraPumpState.Outcome outcome, long wantMillibuckets) {
        if (!CompatMixinState.markHookReached(HOOK_ID + ".logged")) {
            return;
        }
        FluidCompatLog.info("[ad_astra] Water Pump hook reached for the first time: outcome {}, the pump wanted {} mB this tick",
                outcome, wantMillibuckets);
    }
}
