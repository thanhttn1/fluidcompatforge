package me.thanhtnt2.fluidcompat.compat.pneumaticcraft;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;

/**
 * PneumaticCraft: Repressurized. The Liquid Hopper and the Gas Lift stop duplicating water, and the Liquid Hopper drains
 * the thin leftover of a pond. The hooks are mixins, see {@code mixin.impl}; the rules live in {@link PneumaticPickupBridge}
 * and {@link PneumaticHopperPuller}.
 */
public final class PneumaticCraftCompatModule implements CompatModule {

    public static final String ID = "pneumaticcraft";

    private static final String PICKUP_VERDICT = "pneumaticcraft_pickup";
    private static final String HOPPER_VERDICT = "pneumaticcraft_hopper";
    private static final String PICKUP_CLASS = "me.desht.pneumaticcraft.common.util.FluidUtils";
    private static final String HOPPER_CLASS = "me.desht.pneumaticcraft.common.block.entity.LiquidHopperBlockEntity";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String modId() {
        return "pneumaticcraft";
    }

    @Override
    public String displayName() {
        return "PneumaticCraft: Repressurized (Liquid Hopper, Gas Lift)";
    }

    @Override
    public void initialize() {
        // The verdicts are made when the target classes are first loaded; load them (without running anything)
        loadClass(PICKUP_CLASS);
        loadClass(HOPPER_CLASS);
        report(PICKUP_VERDICT, "pickup hook (Liquid Hopper and Gas Lift: no infinite water)", "pneumaticcraft.pickup.mixins.json");
        report(HOPPER_VERDICT, "Liquid Hopper leftover-water pull", "pneumaticcraft.hopper.mixins.json");
    }

    private static void loadClass(String className) {
        try {
            Class.forName(className, false, PneumaticCraftCompatModule.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError ignored) {
            // The verdict then stays "not allowed", which is the safe answer
        }
    }

    private static void report(String verdictId, String description, String configHint) {
        if (!CompatMixinState.hasVerdict(verdictId)) {
            FluidCompatLog.warn("[pneumaticcraft] {} never got a verdict: its mixin config was not loaded "
                    + "(check that the jar manifest lists fluidcompat.compat.{})", description, configHint);
            return;
        }
        if (CompatMixinState.isApplied(verdictId)) {
            FluidCompatLog.info("[pneumaticcraft] {} allowed: the PneumaticCraft code has the expected shape. "
                    + "The first use logs 'reached' if Mixin really injected it", description);
            return;
        }
        FluidCompatLog.warn("[pneumaticcraft] {} is NOT allowed (see the [{}] line of this log); "
                + "PneumaticCraft keeps its own behaviour there", description, verdictId);
    }
}
