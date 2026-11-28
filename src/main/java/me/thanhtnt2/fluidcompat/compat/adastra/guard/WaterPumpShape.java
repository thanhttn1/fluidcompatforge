package me.thanhtnt2.fluidcompat.compat.adastra.guard;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bytecode checks for the two Ad Astra Water Pump hooks (Ad Astra 1.15.21 for 1.20.1). Pure ASM and pure strings:
 * nothing here loads Minecraft.
 *
 * <p>The pump's {@code serverTick} asks {@code canPump(BlockPos, energy)} and, only when that is true, calls
 * {@code pump(level, energy)}, which adds a fixed amount of water to the tank without touching the world. The charging
 * hook answers {@code canPump}, so it is only right while: {@code canPump} is called once, from {@code serverTick} and
 * before {@code pump}; {@code pump} makes its water with exactly one tank insert and never changes a block itself (a
 * future Ad Astra that drains the world on its own must switch the hook off instead of charging twice); and
 * {@code getFluidContainer()} still exists for the tank read.
 *
 * <p>The thin water hook answers the one {@code FluidState.is(Fluid)} question of {@code canPump}.
 *
 * <p>Vanilla calls are checked by their SRG ids, which is what a real game has; forbidden world writes are caught in
 * either spelling.
 */
public final class WaterPumpShape {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");

    private static final String CAN_PUMP = "canPump";
    private static final String PUMP = "pump";
    private static final String SERVER_TICK = "serverTick";
    private static final String GET_CONTAINER = "getFluidContainer";
    private static final String INSERT = "internalInsert";

    private static final String LEVEL = "net/minecraft/world/level/Level";
    private static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    private static final String FLUIDS = "net/minecraft/world/level/material/Fluids";
    private static final String GET_FLUID_STATE_SRG = "m_6425_";
    private static final String GET_FLUID_STATE_MOJANG = "getFluidState";
    private static final String STATE_IS_SRG = "m_192917_";
    private static final String STATE_IS_MOJANG = "is";
    private static final String WATER_SRG = "f_76193_";
    private static final String WATER_MOJANG = "WATER";

    // Any of these inside the pump means it started changing the world itself
    private static final String[] WORLD_WRITES = {
            "m_7731_", "setBlock", "m_46597_", "setBlockAndUpdate", "m_7471_", "removeBlock",
            "m_46961_", "destroyBlock", "m_142598_", "pickupBlock"};

    private WaterPumpShape() {
    }

    public static boolean isChargeable(ClassNode pump) {
        String problem = chargeProblem(pump);
        if (problem != null) {
            LOGGER.warn("[ad_astra_water_pump] guard refused the pump: {}", problem);
        }
        return problem == null;
    }

    public static boolean isThinWaterHookable(ClassNode pump) {
        String problem = thinWaterProblem(pump);
        if (problem != null) {
            LOGGER.warn("[ad_astra_water_pump_thin] guard refused the pump: {}", problem);
        }
        return problem == null;
    }

    /** @return what is missing, in words for the log, or null when the pump has the shape the charging hook needs */
    public static String chargeProblem(ClassNode pump) {
        MethodNode canPump = findByName(pump, CAN_PUMP);
        if (canPump == null) {
            return "no canPump method";
        }
        if (!canPump.desc.startsWith("(Lnet/minecraft/core/BlockPos;") || !canPump.desc.endsWith(")Z")) {
            return "canPump no longer takes a BlockPos first and returns a boolean (" + canPump.desc + ")";
        }
        MethodNode makeWater = findByName(pump, PUMP);
        if (makeWater == null) {
            return "no pump method";
        }
        if (!makeWater.desc.endsWith(")V")) {
            return "pump no longer returns void (" + makeWater.desc + ")";
        }
        MethodNode tick = findByName(pump, SERVER_TICK);
        if (tick == null) {
            return "no serverTick method";
        }
        if (findByName(pump, GET_CONTAINER) == null) {
            return "no getFluidContainer method to read the tank with";
        }
        int inserts = countCalls(makeWater, null, INSERT);
        if (inserts != 1) {
            return "pump inserts into the tank " + inserts + " times, not once";
        }
        for (String name : WORLD_WRITES) {
            if (countCalls(makeWater, null, name) > 0) {
                return "pump itself calls " + name + " (it changes the world, the hook would charge twice)";
            }
        }
        int canPumpCalls = 0;
        for (MethodNode method : pump.methods) {
            canPumpCalls += countCalls(method, null, CAN_PUMP);
        }
        if (canPumpCalls != 1 || countCalls(tick, null, CAN_PUMP) != 1) {
            return "canPump is not called exactly once, from serverTick (" + canPumpCalls + " calls in the class)";
        }
        if (countCalls(tick, null, PUMP) != 1) {
            return "serverTick does not call pump exactly once";
        }
        if (indexOfCall(tick, CAN_PUMP) > indexOfCall(tick, PUMP)) {
            return "serverTick calls pump before canPump";
        }
        return thinWaterProblem(pump);
    }

    /** @return what is missing, in words for the log, or null when canPump asks its water question once and in the expected way */
    public static String thinWaterProblem(ClassNode pump) {
        MethodNode canPump = findByName(pump, CAN_PUMP);
        if (canPump == null) {
            return "no canPump method";
        }
        int getFluidState = countCalls(canPump, LEVEL, GET_FLUID_STATE_SRG) + countCalls(canPump, LEVEL, GET_FLUID_STATE_MOJANG);
        if (getFluidState != 1) {
            return "canPump reads Level.getFluidState " + getFluidState + " times, not once";
        }
        int isCalls = countCalls(canPump, FLUID_STATE, STATE_IS_SRG) + countCalls(canPump, FLUID_STATE, STATE_IS_MOJANG);
        if (isCalls != 1) {
            return "canPump asks FluidState.is(Fluid) " + isCalls + " times, not once";
        }
        int waterReads = 0;
        for (AbstractInsnNode instruction : canPump.instructions) {
            if (instruction instanceof FieldInsnNode field && FLUIDS.equals(field.owner)
                    && (WATER_SRG.equals(field.name) || WATER_MOJANG.equals(field.name))) {
                waterReads++;
            }
        }
        if (waterReads != 1) {
            return "canPump reads Fluids.WATER " + waterReads + " times, not once";
        }
        return null;
    }

    private static MethodNode findByName(ClassNode type, String name) {
        MethodNode found = null;
        for (MethodNode method : type.methods) {
            if (name.equals(method.name)) {
                found = method;
            }
        }
        return found;
    }

    // owner == null: any owner
    private static int countCalls(MethodNode method, String owner, String name) {
        int calls = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && name.equals(call.name)
                    && (owner == null || owner.equals(call.owner))) {
                calls++;
            }
        }
        return calls;
    }

    // Position of the first call to this name in the method's instruction list, or MAX_VALUE when there is none
    private static int indexOfCall(MethodNode method, String name) {
        int index = 0;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && name.equals(call.name)) {
                return index;
            }
            index++;
        }
        return Integer.MAX_VALUE;
    }
}
