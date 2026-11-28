package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticPickupBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The only place Fluid Compat touches PneumaticCraft's shared pickup routine. The target is named, not linked, so Fluid
 * Compat loads without PneumaticCraft; {@code PneumaticCraftMixinPlugin} decides at boot whether this is applied at all.
 * Everything touched is PneumaticCraft's or Forge's own, none of it is obfuscated, so no remapping is involved.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.util.FluidUtils", remap = false)
public class FluidUtilsMixin {

    // Pure observer: lets the Liquid Hopper hook know that PneumaticCraft's own source pickup ran for this block
    @Inject(method = "tryPickupFluid", at = @At("HEAD"), remap = false, require = 0)
    private static void fluidcompat$notePickupAttempt(
            LazyOptional<IFluidHandler> tank, Level level, BlockPos pos, boolean playSound,
            IFluidHandler.FluidAction action, CallbackInfoReturnable<FluidStack> callback) {
        PneumaticPickupBridge.notePickupAttempt(level, pos);
    }

    // The only config read inside tryPickupFluid is the "don't update infinite water sources" flag
    @Redirect(
            method = "tryPickupFluid",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;get()Ljava/lang/Object;",
                    remap = false),
            remap = false,
            require = 0)
    private static Object fluidcompat$ignoreInfiniteWaterRule(ForgeConfigSpec.BooleanValue pneumaticCraftOption) {
        return PneumaticPickupBridge.dontUpdateInfiniteWaterSources(pneumaticCraftOption);
    }
}
