package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.HopperPullState;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticHopperPuller;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The only place Fluid Compat touches the Liquid Hopper. It runs after PneumaticCraft's own import logic and only
 * when that imported nothing, so PneumaticCraft's behaviour is never replaced, only completed. The hopper's own state
 * is a field added to the hopper, so there is nothing to clean up when it is removed.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.block.entity.LiquidHopperBlockEntity", remap = false)
public class LiquidHopperBlockEntityMixin {

    @Unique
    private HopperPullState fluidcompat$pullState;

    @Inject(method = "doImport(I)Z", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void fluidcompat$pullLeftoverWater(int rateUnits, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) {
            return;
        }
        if (fluidcompat$pullState == null) {
            fluidcompat$pullState = new HopperPullState();
        }
        if (PneumaticHopperPuller.tryPullLeftover((BlockEntity) (Object) this, rateUnits, fluidcompat$pullState)) {
            callback.setReturnValue(Boolean.TRUE);
        }
    }
}
