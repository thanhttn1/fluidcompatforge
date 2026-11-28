package me.thanhtnt2.fluidcompat.compat.pneumaticcraft.guard;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bytecode checks for the two PneumaticCraft hooks. Pure ASM and pure strings: nothing here loads Minecraft.
 *
 * <p>Pickup hook: PneumaticCraft's shared pickup routine {@code FluidUtils.tryPickupFluid} reads exactly one config flag,
 * {@code dontUpdateInfiniteWaterSources}, and later removes the block through {@code BucketPickup.pickupBlock}. The hook
 * answers every read of a config flag in that method as that one flag, so a second flag, or a different flag in its place,
 * in a future PneumaticCraft would be answered wrongly. The vanilla call is checked by its SRG id, which is what a real game has.
 *
 * <p>Hopper hook: the Liquid Hopper's {@code doImport(int)} returning a boolean is the whole contract of the leftover pull.
 */
public final class PneumaticShapes {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private static final String PICKUP_METHOD = "tryPickupFluid";
    private static final String CONFIG_VALUE = "net/minecraftforge/common/ForgeConfigSpec$BooleanValue";
    private static final String INFINITE_WATER_FLAG_FIELD = "dontUpdateInfiniteWaterSources";
    private static final String BUCKET_PICKUP = "net/minecraft/world/level/block/BucketPickup";
    private static final String PICKUP_BLOCK_SRG = "m_142598_";
    private static final String PICKUP_BLOCK_MOJANG = "pickupBlock";

    private static final String HOPPER_METHOD = "doImport";
    private static final String HOPPER_DESCRIPTOR = "(I)Z";
    private static final String HOPPER_SUPER = "me/desht/pneumaticcraft/common/block/entity/AbstractHopperBlockEntity";

    private PneumaticShapes() {
    }

    public static boolean isPickupHookable(ClassNode fluidUtils) {
        String problem = pickupProblem(fluidUtils);
        if (problem != null) {
            LOGGER.warn("[pneumaticcraft_pickup] guard refused FluidUtils: {}", problem);
        }
        return problem == null;
    }

    public static boolean isHopperHookable(ClassNode hopper) {
        String problem = hopperProblem(hopper);
        if (problem != null) {
            LOGGER.warn("[pneumaticcraft_hopper] guard refused the Liquid Hopper: {}", problem);
        }
        return problem == null;
    }

    /** @return what is missing, in words for the log, or null when the pickup routine has the expected shape */
    public static String pickupProblem(ClassNode fluidUtils) {
        MethodNode pickup = null;
        for (MethodNode method : fluidUtils.methods) {
            if (PICKUP_METHOD.equals(method.name)) {
                pickup = method;
            }
        }
        if (pickup == null) {
            return "no tryPickupFluid method";
        }
        int configReads = 0;
        int pickupCalls = 0;
        boolean readsInfiniteWaterFlag = false;
        for (AbstractInsnNode instruction : pickup.instructions) {
            if (instruction instanceof MethodInsnNode call) {
                if ("get".equals(call.name) && CONFIG_VALUE.equals(call.owner)) {
                    configReads++;
                } else if (BUCKET_PICKUP.equals(call.owner)
                        && (PICKUP_BLOCK_SRG.equals(call.name) || PICKUP_BLOCK_MOJANG.equals(call.name))) {
                    pickupCalls++;
                }
            } else if (instruction instanceof FieldInsnNode field
                    && field.getOpcode() == Opcodes.GETFIELD && INFINITE_WATER_FLAG_FIELD.equals(field.name)) {
                readsInfiniteWaterFlag = true;
            }
        }
        if (configReads != 1) {
            return "tryPickupFluid reads " + configReads + " config flags, not exactly one";
        }
        if (!readsInfiniteWaterFlag) {
            return "the one config flag is not dontUpdateInfiniteWaterSources";
        }
        if (pickupCalls != 1) {
            return "tryPickupFluid calls BucketPickup.pickupBlock " + pickupCalls + " times, not once";
        }
        return null;
    }

    /** @return what is missing, in words for the log, or null when the Liquid Hopper has the expected shape */
    public static String hopperProblem(ClassNode hopper) {
        if (!HOPPER_SUPER.equals(hopper.superName)) {
            return "the Liquid Hopper no longer extends AbstractHopperBlockEntity (extends " + hopper.superName + ")";
        }
        for (MethodNode method : hopper.methods) {
            if (HOPPER_METHOD.equals(method.name) && HOPPER_DESCRIPTOR.equals(method.desc)) {
                return null;
            }
        }
        return "no doImport(I)Z";
    }
}
