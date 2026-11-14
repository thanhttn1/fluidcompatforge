package me.thanhtnt2.fluidcompat.compat.immersiveengineering;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import me.thanhtnt2.fluidcompat.core.thin.FluidReach;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidCells;
import me.thanhtnt2.fluidcompat.logging.FluidCompatLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * What the Immersive Engineering Fluid Pump hooks answer. The pump has three habits that break finite water:
 *
 * <ol>
 *   <li>Its infinite rule: a source block next to the pump with two source neighbours gives 1000 mB for free. Its area
 *       search also skips every fluid that can turn into a source, which is water, so the pump never drained water at
 *       all. Both ask {@code FluidState.canConvertToSource}; for a finite fluid the answer is now "no".</li>
 *   <li>It only takes full source blocks, and compares fluids with {@code ==} (water and flowing water are two
 *       objects), so a pond with thin layers is not searched through. Fluids are compared by their source variant and
 *       thin cells are given to the pump as a stack of exactly the levels they hold, through {@link ThinFluidCells}.</li>
 *   <li>It puts cobblestone where it drained, even when the block was already empty. With finite fluids that only hides
 *       the drained space and replaces any thin layer left there, so it is skipped.</li>
 * </ol>
 *
 * <p>No IE class is referenced at compile time; the pump's own source-block drain is reached by name. Every method
 * fails open: a problem gives the answer the pump would have got without Fluid Compat.
 */
public final class IePumpBridge {

    private static final String UTILS_CLASS = "blusunrize.immersiveengineering.common.util.Utils";
    private static final String FIRST_USE_HOOK = "immersiveengineering.pump";
    private static final String FIRST_COBBLE_HOOK = "immersiveengineering.pump.cobble";
    private static final String FIRST_THIN_HOOK = "immersiveengineering.pump.thin";

    private static volatile MethodHandle originalDrain;

    private IePumpBridge() {
    }

    private static boolean pumpHooksOn() {
        return IePumpHealth.isActive() && CompatGate.masterEnabled() && FluidCompatApi.isReady()
                && FluidCompatModulesConfig.IE_FINITE_PUMP.get();
    }

    private static boolean isFinite(Fluid fluid) {
        return FluidCompatApi.service().isFinite(ThinFluidCells.normalised(fluid));
    }

    // ------------------------------------------------------------------ infinite rule and search filter

    /** Replaces {@code FluidState.canConvertToSource(level, pos)} inside the pump: false for a fluid that is kept finite. */
    public static boolean canConvertToSource(FluidState state, Level level, BlockPos pos) {
        boolean original = state.canConvertToSource(level, pos);
        if (!original) {
            return false;
        }
        try {
            if (pumpHooksOn() && isFinite(state.getType())) {
                markFirstUse("finite water: the infinite rule and the search filter now treat it as a normal fluid");
                IePumpHealth.succeeded();
                return false;
            }
        } catch (RuntimeException | LinkageError error) {
            IePumpHealth.failed("canConvertToSource", error);
        }
        return original;
    }

    /** The fluid the area search compares with {@code ==}: the source variant of a finite fluid, so thin layers match. */
    public static Fluid searchFluid(Fluid fluid) {
        try {
            if (pumpHooksOn() && FluidCompatModulesConfig.IE_DRAIN_THIN_FLUIDS.get() && isFinite(fluid)) {
                return ThinFluidCells.normalised(fluid);
            }
        } catch (RuntimeException | LinkageError error) {
            IePumpHealth.failed("searchFluid", error);
        }
        return fluid;
    }

    // ------------------------------------------------------------------ where the search starts

    /**
     * Called right after the pump prepares a new area search. The search starts at the block in front of each input side and
     * only walks through blocks that hold fluid, so when that block is dry the pump finds nothing, even if a thin layer that
     * will never flow closer lies a block or two away. A dry start is replaced by the nearest fluid block within reach.
     */
    public static void extendSeeds(Level level, List<BlockPos> seeds) {
        try {
            int reach = FluidCompatModulesConfig.IE_INTAKE_REACH.get();
            if (level == null || reach <= 0 || !pumpHooksOn() || !FluidCompatModulesConfig.IE_DRAIN_THIN_FLUIDS.get()) {
                return;
            }
            for (int index = 0; index < seeds.size(); index++) {
                BlockPos seed = seeds.get(index);
                if (!level.getFluidState(seed).isEmpty()) {
                    continue;
                }
                BlockPos found = nearestFiniteFluid(level, seed, reach);
                if (found != null && !seeds.contains(found)) {
                    seeds.set(index, found);
                    markFirstUse("a dry start was moved to fluid " + found.toShortString());
                }
            }
            IePumpHealth.succeeded();
        } catch (RuntimeException | LinkageError error) {
            IePumpHealth.failed("seeds", error);
        }
    }

    private static BlockPos nearestFiniteFluid(Level level, BlockPos from, int reach) {
        FluidReach.Probe probe = (x, y, z) -> seedKind(level, new BlockPos(x, y, z));
        int[] found = FluidReach.findNearest(probe, from.getX(), from.getY(), from.getZ(), Integer.MIN_VALUE, Integer.MIN_VALUE,
                Integer.MIN_VALUE, reach, 256);
        return found == null ? null : new BlockPos(found[0], found[1], found[2]);
    }

    private static int seedKind(Level level, BlockPos pos) {
        if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight() || !level.hasChunkAt(pos)) {
            return FluidReach.BLOCKED;
        }
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (state.getBlock() instanceof LiquidBlock && !fluid.isEmpty()) {
            return isFinite(fluid.getType()) ? FluidReach.FLUID : FluidReach.BLOCKED;
        }
        return state.isAir() || !fluid.isEmpty() ? FluidReach.OPEN : FluidReach.BLOCKED;
    }

    // ------------------------------------------------------------------ the drain of one block

    /**
     * Replaces {@code Utils.drainFluidBlock(level, pos, action)} inside the pump. A thin cell of a finite fluid is given
     * as a stack of exactly the levels it holds (SIMULATE only reports, EXECUTE takes them out of the world); anything
     * else is the pump's own code.
     *
     * @param shortfall receives how many mB the world gave less than the SIMULATE stack promised, so the pump's tank
     *                  can be given the same
     */
    public static FluidStack drainBlock(BlockEntity pump, Level level, BlockPos pos, IFluidHandler.FluidAction action,
                                        int[] shortfall, boolean batch) {
        try {
            if (pumpHooksOn() && FluidCompatModulesConfig.IE_DRAIN_THIN_FLUIDS.get()
                    && ThinFluidCells.isThinManagedCell(level, pos)) {
                FluidStack thin = drainThinCell(pump, level, pos, action, shortfall, batch);
                IePumpHealth.succeeded();
                return thin;
            }
        } catch (RuntimeException | LinkageError error) {
            IePumpHealth.failed("drainThinCell", error);
        }
        return pumpsOwnDrain(level, pos, action);
    }

    // The area search only needs to know "something is here", so it counts the one cell; the pump cycle takes up to a bucket
    // (what IE's pump takes from a source block) from the thin water around the cell, so thin films do not cost one cycle each
    private static FluidStack drainThinCell(BlockEntity pump, Level level, BlockPos pos, IFluidHandler.FluidAction action,
                                            int[] shortfall, boolean batch) {
        int levels = batch
                ? Math.max(1, ThinFluidCells.connectedLevels(level, pos, FluidCompatApi.LEVELS_PER_BUCKET, 40))
                : ThinFluidCells.levelsIn(level, pos);
        Fluid fluid = ThinFluidCells.normalised(level.getFluidState(pos).getType());
        FluidStack promised = new FluidStack(fluid, levels * FluidCompatApi.MILLIBUCKETS_PER_LEVEL);
        if (action.simulate() || !(level instanceof ServerLevel server)) {
            return promised;
        }
        int removed = batch
                ? ThinFluidCells.drainBody(server, pump.getBlockPos(), pos, machineId(pump), levels)
                : ThinFluidCells.drainCell(server, pump.getBlockPos(), pos, machineId(pump), levels);
        shortfall[0] = (levels - removed) * FluidCompatApi.MILLIBUCKETS_PER_LEVEL;
        if (CompatMixinState.markHookReached(FIRST_THIN_HOOK)) {
            FluidCompatLog.info("[immersiveengineering] pump drained a thin {} layer at {} for the first time: {} of {} levels",
                    fluid.getFluidType().getDescriptionId(), pos.toShortString(), removed, levels);
        }
        return new FluidStack(fluid, removed * FluidCompatApi.MILLIBUCKETS_PER_LEVEL);
    }

    private static FluidStack pumpsOwnDrain(Level level, BlockPos pos, IFluidHandler.FluidAction action) {
        try {
            MethodHandle handle = originalDrain;
            if (handle == null) {
                handle = MethodHandles.publicLookup().findStatic(
                        Class.forName(UTILS_CLASS, true, IePumpBridge.class.getClassLoader()), "drainFluidBlock",
                        MethodType.methodType(FluidStack.class, Level.class, BlockPos.class, IFluidHandler.FluidAction.class));
                originalDrain = handle;
            }
            return (FluidStack) handle.invoke(level, pos, action);
        } catch (Throwable error) {
            // Nothing can be drained when the pump's own method cannot be reached; an empty stack is "nothing here"
            IePumpHealth.failed("ownDrain", error);
            return FluidStack.EMPTY;
        }
    }

    private static ResourceLocation machineId(BlockEntity pump) {
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pump.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath(FluidCompatApi.MOD_ID, "unknown_fluid_pump");
    }

    // ------------------------------------------------------------------ the tank fill that follows

    /** The stack the pump's tank receives: what the SIMULATE step promised, less what the world did not give. */
    public static FluidStack stackToFill(FluidStack promised, int shortfall) {
        if (shortfall <= 0) {
            return promised;
        }
        int amount = Math.max(0, promised.getAmount() - shortfall);
        return amount == 0 ? FluidStack.EMPTY : new FluidStack(promised, amount);
    }

    // ------------------------------------------------------------------ cobblestone

    /**
     * Called just before the pump takes the block at the end of its work list. Returns that position when its fluid is
     * finite and the cobblestone that follows must be skipped, otherwise null. The pump works from the end of its list.
     */
    public static BlockPos finiteDrainTarget(Level level, List<BlockPos> workList) {
        try {
            if (level == null || workList.isEmpty() || !pumpHooksOn() || !FluidCompatModulesConfig.IE_NO_COBBLE_FOR_FINITE.get()) {
                return null;
            }
            BlockPos target = workList.get(workList.size() - 1);
            FluidState fluid = level.getFluidState(target);
            return !fluid.isEmpty() && isFinite(fluid.getType()) ? target.immutable() : null;
        } catch (RuntimeException | LinkageError error) {
            IePumpHealth.failed("cobbleTarget", error);
            return null;
        }
    }

    /**
     * Replaces the pump's {@code setBlockAndUpdate(pos, cobblestone)}. Skipped when the block held a finite fluid a moment
     * ago, or when the pump is working on a finite fluid at all: its work list is made some time before it is used, and
     * with Flowing Fluids a thin layer can have flowed away in between, so the pump still "takes" an empty block and puts
     * cobblestone there. The fluid is not put back: the pond is simply emptier, and Flowing Fluids fills the gap.
     */
    public static boolean placeCobble(Level level, BlockPos pos, BlockState cobble, BlockPos finiteTarget, Fluid searchFluid) {
        try {
            if (pumpHooksOn() && FluidCompatModulesConfig.IE_NO_COBBLE_FOR_FINITE.get()) {
                boolean tookFiniteFluidHere = finiteTarget != null && finiteTarget.equals(pos);
                boolean pumpingFiniteFluid = searchFluid != null && isFinite(searchFluid);
                if (tookFiniteFluidHere || pumpingFiniteFluid) {
                    IePumpHealth.succeeded();
                    if (CompatMixinState.markHookReached(FIRST_COBBLE_HOOK)) {
                        FluidCompatLog.info("[immersiveengineering] Fluid Pump cobblestone skipped for the first time at {}", pos.toShortString());
                    }
                    return false;
                }
            }
        } catch (RuntimeException | LinkageError error) {
            IePumpHealth.failed("cobble", error);
        }
        return level.setBlockAndUpdate(pos, cobble);
    }

    private static void markFirstUse(String what) {
        if (CompatMixinState.markHookReached(FIRST_USE_HOOK)) {
            FluidCompatLog.info("[immersiveengineering] Fluid Pump hook reached for the first time: {}", what);
        }
    }
}
