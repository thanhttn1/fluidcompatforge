package me.thanhtnt2.fluidcompat.compat.adastra.mixin;

import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.adastra.guard.WaterPumpShape;

/** Its own plugin and config: the thin water hook and the charging hook apply or fail independently. */
public final class AdAstraThinWaterMixinPlugin extends GuardedCompatMixinPlugin {

    public AdAstraThinWaterMixinPlugin() {
        super("ad_astra_water_pump_thin",
                "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity",
                WaterPumpShape::isThinWaterHookable);
    }
}
