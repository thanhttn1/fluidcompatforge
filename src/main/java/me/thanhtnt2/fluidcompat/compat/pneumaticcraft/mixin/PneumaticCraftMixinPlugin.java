package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.guard.PneumaticShapes;

/** Applies the pickup hook only while PneumaticCraft's shared pickup routine still has the shape the hook answers for. */
public final class PneumaticCraftMixinPlugin extends GuardedCompatMixinPlugin {

    public PneumaticCraftMixinPlugin() {
        super("pneumaticcraft_pickup",
                "me.desht.pneumaticcraft.common.util.FluidUtils",
                PneumaticShapes::isPickupHookable);
    }
}
