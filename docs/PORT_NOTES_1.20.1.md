# Port notes: Forge 1.20.1 line (state at 1.1.1)

Nothing here has been built or run in a game. Facts are tagged.

## Verified (read from real files)
- Flowing Fluids 1.0.6 (Forge 1.20.1 jar): class names, the public `FlowingFluidsAPI` and the `FFConfig` fields used
  by the core are present; the three bugs patched on the 1.21.1 line are still there (bytecode read).
- That jar uses SRG names for vanilla members (`m_6425_`, `m_7702_`, `m_7731_`, `f_50016_`, `m_142598_` ...) and ships
  no refmap. Forge 1.20.1 runs vanilla with SRG names in a real game; only the IDE shows Mojang names.
- Guard test: the unchanged 2.2.3 guard on this bytecode would switch off 2 of 3 patches (listener, erase); the
  `ObfNames` version applies all three, and turns off on four mutations of the real classes.
- Forge 1.20.1 source: `FluidInteractionRegistry.canInteract` and the `LiquidBlock` patch have the same shape as on
  NeoForge, with SRG ids (`m_6861_`, `m_6807_`, `m_6718_`, `m_186469_`, `m_60819_`, `m_76152_`).
- Forge 1.20.1 has no data attachments; `BucketPickup.pickupBlock` takes no Player; `MinecraftServer` has no
  `getAverageTickTimeNanos` (Forge's own `/forge tps` reads `tickTimes`).
- ModDevGradle Legacy docs (LEGACY.md of the plugin repo): `mod*` configurations remap SRG jars, `mixin { add / config }`
  for refmaps, `MixinConfigs` in the jar manifest, automatic reobf of `jar`.

## Not verified
- The Gradle build itself (plugin 2.0.77, `modImplementation files(...)`, refmap generation, Forge 47.4.28 download).
- `m_6718_`, `m_6861_`, `m_6807_` come from Forge patch text, not from bytecode. The LiquidBlock guard was tested only
  on a synthetic class with that body (both name sets).
- That the refmap really lands in the jar and maps `LiquidBlock` (the probe logs this at start-up).
- Everything in game.

## Expected log lines (logs/fluidcompat.log), first start with Flowing Fluids
- `[probe] vanilla names at runtime: SRG names ...` in a launcher, `Mojang names ...` in the IDE
- `[probe] refmap present: neighborChanged->m_6861_ true onPlace->m_6807_ true`
- `[probe] GATE 0 PASSED`
- `[flowing_fluid_patches] patch active: ...` four times

## Open
- Replacement for attachments (capability or block entity NBT) before the first machine compat.
- Config screen (Forge 1.20.1 has no built-in one; YACL optional).
- Flowing Fluids on 1.20.1 requires Create 0.6+ (issue 159 asks for 0.5): not something Fluid Compat can fix.

## 1.0.0 in game (log sent by the user, Forge 47.4.28, Flowing Fluids 1.0.8)
- Verified in game: SRG names at runtime, refmap present and mapped, GATE 0 passed, negative-removal and erase patches
  active. The water wheel patch was skipped and that is correct: Flowing Fluids 1.0.8 passes the listener position to
  `getBlockEntity` (bytecode of the 1.0.8 jar).
- Open: the fast interaction patch was skipped ("LiquidBlock does not have the expected shape"). The guard passes on a
  synthetic class built from the Forge patch text, so the real runtime class differs somewhere. 1.1.0 logs the calls
  it finds (`observed:` line in latest.log) so the cause can be read next time.

## 1.1.0 test in game (logs and screenshots sent by the user)
- Result: the Electric Pump still duplicated water. latest.log: `Mixin apply failed ... @Redirect handler ... invalid
  signature. Found BooleanSupplier, expected CachedBooleanValue`. Mixin 0.8.5 wants the exact owner type as the first
  parameter of a `@Redirect` on an instance call; a supertype is rejected. fluidcompat.log still said "hook active",
  because that line only reflected the guard verdict.
- The same log printed the real LiquidBlock shape: `canInteract, ifne, getFluidState, getType, LiquidBlock.getFluid,
  getTickDelay, scheduleTick`. Forge 1.20.1 calls `getFluid()`, not a field read.

## 1.1.1 Mekanism (read from the real Mekanism 10.4.16.80 jar)
- `TileEntityElectricPump` has no `shouldPump(Level, Fluid)` on 1.20.1 (that method belongs to the 10.7 line).
- `suck(BlockPos, boolean, boolean)`: for a source block of a `BucketPickup` fluid, `if (fluid == Fluids.WATER &&
  !pumpWaterSources.get()) skip pickupBlock`. The setting defaults to false, so water is never removed and the pump
  re-reads the same block for ever. `suck(FluidStack, BlockPos, boolean)` then puts 1000 mB (or the Heavy Water amount
  with a Filter Upgrade) into the tank.
- New hook: `@Redirect` of the single `GETSTATIC Fluids.WATER` in `suck`, returning `Fluids.FLOWING_WATER` when water is
  finite. `if_acmpne` then jumps to the pickup branch that Mekanism already runs for lava. Only vanilla types are used.
- Guard `ElectricPumpShape`: exactly one read of `Fluids.WATER`, right after an `aload` and straight into `if_acmpne`;
  the jump target reaches `BucketPickup.pickupBlock` before any other call; the fall-through holds the
  `pumpWaterSources` read and an `ifeq`. Tested on the real class and on seven mutations.
- Mixin AP fact (read in the Mixin source): an `@At` inherits the `remap` flag of its injector. With
  `@Redirect(remap = false)` the `@At` must say `remap = true` itself, or the refmap gets no entry for `Fluids.WATER`
  and the hook cannot find the field in a real game.
- Not verified: the redirect applying in game. The log must show `[mekanism] refmap carries the SRG id of Fluids.WATER
  ... true` at start-up and `[mekanism] Electric Pump hook reached for the first time` after the pump runs once.
- YACL: every method used by the screen was checked against the 3.6.6 jar (`range`/`step` live in the parent
  `SliderControllerBuilder`). The screen itself has not been opened in a game.

## Alex's Caves 2.0.2 (1.20.1), added in 1.3.0
Verified (bytecode of the real jar):
- `DrainBlock.drainLogic(BlockState, Level, BlockPos)` (public, not obfuscated): needs fluid above and air or fluid below;
  climbs to the top of the column, `findHighestWater`, then `removeWaterBreadthFirstSearch` (down plus four sides, depth 10,
  at most 64 processed cells, no visited set) and pours `count` copies of the top cell's fluid state below
  (`getFirstEmptyNeighborPosition`, depth 20, cells that are air or not a source), then `scheduleTick(pos, block, 20)`.
- `count` goes up once for every liquid cell the search meets, whatever its level: in 1.20.1 `LiquidBlock` is a
  `BucketPickup`, so the first branch handles it, and vanilla `pickupBlock` removes only a full source. Thin layers are
  counted but stay, and the search can meet the same cell again. Powder snow (a `BucketPickup` without fluid) is counted too.
- The Drain's message ids: 3 when it sucks, 4 when it pours (`WorldEventMessage(int, x, y, z)`, `AlexsCaves.sendMSGToAll`).
- Alex's own mixin config has `FlowingFluidMixin` (two injects, spreading into its own fluids); nothing on `DrainBlock`.
- The 1.20.1 `mods.toml` license line says GNU LGPL (the NeoForge notes said GPL-3.0 for a later build).
Flowing Fluids 1.0.8: `placeFluidAmountFromPos` only adds to a cell that already holds that fluid (an empty cell answers
"nothing placed"); `modifyFluidAmountAtPos(level, pos, fluid, amount)` sets the amount of a cell, air included, so the
Drain pours with that one.
Tested: the guard on the real `DrainBlock` (accepts) and on four mutations (refuses); a model of the original logic gained
water in 261 of 300 random ponds, the new logic conserved it in all 300 (`DrainFillPlan`, 8 cell planner invariants held).
Not verified: the build, the injection in a real game, how Flowing Fluids' own `pickupBlock` change alters the original.
Known limits of the replacement: fluid stored in waterlogged blocks and blocks in the `drain_breaks` tag are not touched
while the replacement runs (the original treated them); a Drain with only waterlogged fluid above still runs the original.

## 1.3.1 findings
Verified (bytecode of the real jars):
- Mekanism Elements 3.0.1 `TileEntitySeawaterPump.onUpdateServer()`: ocean biome tag, then the cell below must satisfy
  `FluidState.isSource()` and `getType() == Fluids.WATER` (both checked on every tick, before the pump even ejects its tank),
  then one `fluidTank.insert(SEAWATER_STACK, ...)` every 19 ticks of work (200 mB). The 1.3.0 hook charged 2 levels per cycle
  out of that same cell, so it left a thin layer and the pump stopped. The 1.3.0 log shows two intakes and then nothing.
- Alex's Caves Copper Valve: `getSignal` gives 15 in every direction while turned, `getDirectSignal` 15 only toward its facing,
  so a valve next to the Drain does switch it on. The Drain then needs fluid IN the cell above it, which a valve beside it
  does not give; a valve on top does, because it is waterlogged (`getFluidState` is water). Placement sets `WATERLOGGED` only when
  the fluid in the cell is `== Fluids.WATER`, so a thin (flowing) layer there does not waterlog the valve. The Drain's tick only calls
  `drainLogic` while the block is OPEN, and `drainLogic` returns without scheduling when the cell above is dry, so the original
  chain sleeps until the next redstone change.
- Fluidlogged 2.0.1-beta.2 (Forge, 1.20.1) has NO addon API (the NeoForge beta.8 one does). Block lists are its own `Config`
  (`isFluidloggable`, `isFluidPermeable`, `isShapeIndependentFluidPermeable`, static, `BlockState -> boolean`), reached through
  `Fluidlogged.isFluidloggable/canPlaceFluid/isFluidPermeable`. Fluid is stored per chunk section; `LevelExtension.setFluid(pos,
  FluidState, flags)` is added to every level by a mixin; `Level.getFluidState` sees the stored fluid. Its flooding relies on vanilla
  `FlowingFluid.spreadTo`, which Flowing Fluids replaces, so listed blocks stay dry next to Flowing Fluids water.
- Flowing Fluids 1.0.8 `removeFluidAmountFromPos(level, pos, fluid, min, max)` removes nothing when the connected water is below `min`:
  `min = max = 8` is an all-or-nothing "one block of water" request.
Tested: the two new guards on the real Mekanism Elements class and the real Fluidlogged `Config` (accept) and on mutations
(refuse); simulations of the reach search, the rotating block queue, a thin pond beside a Drain (total unchanged in 200 worlds),
the Seawater Pump on a draining cell (twice the productive cycles at 1 level of refill) and the all-or-nothing flood.
Not tested: the build, the injections in a real game (the new `@At` targets need their SRG ids in the refmap; the module logs
whether they are there), how Flowing Fluids' own waterlog flow mode treats a flooded valve.

## 1.4.0 findings
Verified (bytecode of the real jars):
- Immersive Engineering 1.20.1-10.2.0-183, `FluidPumpBlockEntity`: same design as 12.4.2 on NeoForge. `gatherInfiniteFluidFromWorld(Direction)`
  fills 1000 mB for free when the adjacent cell is a source that `canConvertToSource` and has two or more horizontal source
  neighbours of the same fluid. `checkAreaTick()` (2048 cells, 64 per call) skips every cell whose fluid `canConvertToSource` (twice: the
  visited cell and each neighbour), so water was never searched, and it compares fluids with `==` (`FluidState.getType`,
  `Utils.getRelatedFluid`, field `searchFluid`): water and flowing water are two objects. It adds a cell to `closedList` only when
  `Utils.drainFluidBlock(SIMULATE)` is not empty, and that method takes only `isSource()` blocks. `tickServer()` works every 40 ticks
  from the end of `closedList`: drain SIMULATE, tank fill SIMULATE must take it all, energy, drain EXECUTE (its result is ignored),
  `Level.setBlockAndUpdate(pos, Blocks.COBBLESTONE)` (config `pump_placeCobble` and a per-pump flag), then the tank fill EXECUTE
  with the SIMULATE stack. Hook ordinals checked against the instruction order: area search `canConvertToSource` 0 and 1,
  `getType` 0, `getRelatedFluid` 0, `drainFluidBlock` 0; pump cycle `drainFluidBlock` 0 (SIMULATE) and 1 (EXECUTE), tank `fill` 1
  (EXECUTE), cobblestone call 0; infinite rule `canConvertToSource` 0.
- GregTech CEu Modern 7.5.3, `common.machine.electric.PumpMachine`: a real world pump (not the primitive one). `pumpCycle()` re-checks the
  cells of the first queued deque, and only for `FluidState.isSource()` blocks asks `BucketPickupHandlerWrapper.drain` (SIMULATE), fills the
  `cache` tank (`NotifiableFluidTank.fillInternal`), drains (EXECUTE) and sets the block to air; non-source cells are dropped silently. It
  charges `V[tier] * 2` energy once per cycle in which something was pumped. Flowing Fluids' own `pickupBlock` change makes a bucket from
  a thin cell too (partial bucket), but GregTech's wrapper reports a full 1000 mB whatever the bucket holds, so the `isSource` gate must
  stay: the sweep after the cycle is the safe way to reach thin water. Source blocks were already finite.
- Flowing Fluids 1.0.8 `MixinLiquidBlock` changes `pickupBlock` on return: when vanilla gives nothing (a non-source cell) it collects up
  to a bucket from the connected body and returns a (possibly partial) bucket item.
Tested: both guards on the real classes (accept) and on mutations (refuse); a model of IE's infinite rule (74,000 buckets from nothing)
against the hooks (tank equals world loss in 300/300 ponds; an intake listener that gives less than promised creates 8.4 million mB
unless the shortfall is applied to the fill, so it is).
Not verified: the build, the injections in a real game (`getType` and `setBlockAndUpdate` need their SRG ids in the refmap, the module
logs whether they are there), how IE's pump behaves with Flowing Fluids' ocean refilling, GregTech's `getTier` and energy by reflection.
