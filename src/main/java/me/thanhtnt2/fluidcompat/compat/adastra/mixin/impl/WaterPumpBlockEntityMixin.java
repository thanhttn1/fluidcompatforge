package me.thanhtnt2.fluidcompat.compat.adastra.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpBridge;
import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The only place Fluid Compat touches the Ad Astra Water Pump's water. The target is named, not linked, so Fluid Compat
 * loads without Ad Astra or Botarium; {@code AdAstraMixinPlugin} decides whether this applies.
 *
 * <p>{@code canPump} is Ad Astra's own private method and is never obfuscated, so no remapping is involved. The handler
 * leaves out the method's two parameters on purpose: one of them is a Botarium type Fluid Compat is not compiled
 * against, and the hook does not need either. The pump's own state is a field added to the pump, so there is nothing to
 * clean up when it is removed.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity", remap = false)
public class WaterPumpBlockEntityMixin {

    @Unique
    private AdAstraPumpState fluidcompat$pumpState;

    @Inject(method = "canPump", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void fluidcompat$chargeWorld(CallbackInfoReturnable<Boolean> callback) {
        if (fluidcompat$pumpState == null) {
            fluidcompat$pumpState = new AdAstraPumpState();
        }
        boolean original = callback.getReturnValueZ();
        boolean answer = AdAstraPumpBridge.decide((BlockEntity) (Object) this, fluidcompat$pumpState, original);
        if (answer != original) {
            callback.setReturnValue(answer);
        }
    }
}
