package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.guard.PneumaticShapes;

/** Its own plugin and config on purpose: the leftover pull applies or fails independently of the pickup hook. */
public final class PneumaticHopperMixinPlugin extends GuardedCompatMixinPlugin {

    public PneumaticHopperMixinPlugin() {
        super("pneumaticcraft_hopper",
                "me.desht.pneumaticcraft.common.block.entity.LiquidHopperBlockEntity",
                PneumaticShapes::isHopperHookable);
    }
}
