package me.thanhtnt2.fluidcompat.compat.adastra.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraThinWater;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes the Water Pump accept thin Flowing Fluids water below it. Its own mixin and config on purpose, and it only does
 * anything while the charging hook is live (see {@code AdAstraThinWater}).
 *
 * <p>Remapping: {@code canPump} is Ad Astra's own method. The one vanilla call is written with its SRG id
 * ({@code m_192917_} for {@code FluidState.is(Fluid)}), exactly as it is in the bytecode of a real game, with
 * {@code remap = false}, so nothing depends on a refmap entry.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity", remap = false)
public class WaterPumpBlockEntityThinWaterMixin {

    @Redirect(
            method = "canPump",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;m_192917_(Lnet/minecraft/world/level/material/Fluid;)Z",
                    ordinal = 0,
                    remap = false),
            remap = false,
            require = 0)
    private boolean fluidcompat$isWaterForPump(FluidState state, Fluid wanted) {
        return AdAstraThinWater.isWaterForPump(state, wanted);
    }
}
