package me.thanhtnt2.fluidcompat.compat.adastra.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.adastra.guard.WaterPumpShape;

/** Applies the charging hook only while the Water Pump still has the tick, pump and canPump shape the hook relies on. */
public final class AdAstraMixinPlugin extends GuardedCompatMixinPlugin {

    public AdAstraMixinPlugin() {
        super("ad_astra_water_pump",
                "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity",
                WaterPumpShape::isChargeable);
    }
}
