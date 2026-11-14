# Fluid Compat, Forge 1.20.1 line: handoff (state at 1.4.2)

Paste or attach this at the start of a new chat. It is self-contained for the Forge 1.20.1 project. The NeoForge 1.21.1
line (Fluid Compat 2.2.3) is a different project with its own handoff; this file only mentions it where it matters.

## 0. How to work with me (the user)

- Reply to the user in **Vietnamese**. All code, code comments, logs, changelog, README, CREDITS and docs in **English**.
- The user is a modder using IntelliJ IDEA, Windows, SKLauncher test instance. He is not a Gradle expert: give full file
  paths and numbered steps when files are involved, and always deliver a real zip plus a SHORT English changelog in chat.
  **Call present_files**, otherwise he cannot see the zip.
- **Never "just do it".** Judge advice from other AIs (he often pastes ChatGPT/Gemini text) and from himself against the
  real code, jars and logs. Accept what is right, reject what is wrong, say which is which. He explicitly allows pushback,
  allows doing better than a pasted plan, and does not force a remake or a split into rounds. Chats cost many tokens, so he
  prefers everything in one pass, using numbered steps inside one task. (These preferences are also in his memory.)
- Be honest about verification. The sandbox cannot build the mod (no Minecraft or Forge jars, no Maven). Never say something
  builds or works in game before his log shows it. Separate "verified (bytecode/source/log)" from "inferred".
- Expensive features need their own **guard with a config switch** that force-stops them when the server lags.
- Version rule for this line: new mod support = X.Y.0, fix = X.Y.Z. Started at 1.0.0.
- Standing architecture rules he wrote for this mod: API-first (separate API and core packages); no hardcoded gameplay
  values (ForgeConfigSpec) and tags for block/fluid checks; short single-purpose methods with early returns; never cache
  Level in statics; correct event bus (MOD for setup, FORGE for gameplay); self-documenting names; private fields; comments
  in English explaining *why*; Java 17 only; no NeoForge/Fabric APIs; Mojang mappings. Other mods are referenced by name
  (mixin targets, reflection), never linked at compile time (Flowing Fluids and YACL jars in libs/ are the exceptions).
- Supreme isolation rule (from the NeoForge line, still applies): each mod compat lives in its own package
  `compat/<mod>`, registered only behind `ModList.isLoaded`, with its own mixin config and its own guard plugin. Do not edit
  earlier modules' code unless the bug is there. Config only grows: new sections, never reset old keys.

## 1. What it is

**Fluid Compat (Forge 1.20.1)**: modid `fluidcompat`, package `me.thanhtnt2.fluidcompat`, author thanhtnt2, MIT. An
unofficial intermediary mod that lets **Flowing Fluids** (Traben, LGPL-3.0, required dependency, never bundled, only its
public API is called and four patches are applied with mixins) understand other mods' fluid machines so water stays finite.
Unit: **1 level = 1/8 bucket = 125 mB** (`FluidCompatApi.LEVELS_PER_BUCKET` = 8, `MILLIBUCKETS_PER_LEVEL` = 125).

- Repo (source of truth): https://github.com/thanhttn1/fluidcompat-forge . `git clone` works in the sandbox (github.com is on
  the allow-list). HEAD `cfa503a` = 1.2.0 when 1.3.0 was made. 1.3.0 was built and uploaded by the user; 1.3.1 is delivered as a zip (cumulative since
  1.3.0, which may or may not be pushed) and may or may not be pushed yet: diff a fresh clone against the zip tree first, the user edits the repo between sessions.
- Build: ModDevGradle Legacy (`net.neoforged.moddev.legacyforge` 2.0.77, from his MultiLoader-Template, flattened to one
  Forge-only module), Forge 47.4.28, Minecraft 1.20.1, Java 17, Gradle wrapper 8.11. Jar name
  `fluidcompat-forge-1.20.1-<version>.jar`. A successful build was confirmed by the user for 1.1.x.
- Test instance (his, `instances\forge-test`): Forge 47.4.28, Flowing Fluids 1.0.8, Mekanism 10.4.16, YACL, Embeddium; Mekanism Elements and
  Alex's Caves 2.0.2 (needs Citadel) were not in it for 1.2.0; Create not tested. Logs: `logs/fluidcompat.log` (+ `-previous`), `latest.log`, `debug.log`.
- Relation to the NeoForge 1.21.1 line (repo thanhttn1/fluidcompat, 2.2.3): same API names, same patches, different
  platform glue. Differences are listed in section 5.

## 2. Architecture

- **api** (supported addon surface): `FluidCompatApi` (`service()`, `sweeps()`, `isReady()`, `bind`/`bindSweeps` internal),
  `FiniteFluidService` (`isFinite`, `requestIntake`, `activeBackendFor`), `DrainBackend` + registry + ids,
  `FluidIntakeRequest/Result`, `api.event.FluidIntakeEvent.Pre/Post` (on `MinecraftForge.EVENT_BUS`, Pre is `@Cancelable`),
  `api.compat` (CompatModule, registry, CompatStatus), `FluidCompatTags`, **`api.sweep`** (`FluidSweepService`,
  `FluidSweepRequest`, `FluidSweepResult` with Status DRAINED / NOTHING_FOUND / SEARCHING / THROTTLED / DISABLED /
  UNMANAGED, `SweepCursor`).
  Platform difference: `FluidIntakeEvent.Post.getIntakeResult()` here (Forge's `Event` already has `getResult()`).
- **core**: `FiniteFluidServiceImpl` (clamps so a bad backend cannot create fluid), backends (`FlowingFluidsDrainBackend`
  priority 1000 via `removeFluidAmountFromPos`, `VanillaDrainBackend` priority 0 via `BucketPickup.pickupBlock(level, pos,
  state)`, no Player parameter on 1.20.1), `FluidCompatBootstrap`, `OptionalBackends`, `core.balance.AutoBalance` (pull API:
  `slowdown(server)`, `averageTickMillis(server)` reads `server.tickTimes`), **`core.sweep`**: `SweepGovernor`,
  `ReachTable`, `SweepPlanner`, `FluidSweepServiceImpl`.
- **config**: `FluidCompatConfig` (`fluidcompat-common.toml`: finite water/lava/tagged, drain percent, backend preference),
  `FluidCompatModulesConfig` (`fluidcompat-compat.toml`: general.compatEnabled, logging, auto_balanced, flowing_fluid_patches,
  mekanism_electric_pump, mekanism_elements_seawater_pump, sweep), enums `BackendPreference`, `ShortfallBehavior`.
- **logging**: `FluidCompatLog` (synchronous file log, 16 MB rollover, `errorThrottled`), `IntakeAuditLogger`, `DebugSnapshot`.
- **compat**: `CompatBootstrap` (module registration, environment report, guard reset on `ServerStartingEvent`),
  `CompatMixinState` (two separate facts: guard verdict `isApplied` and runtime proof `markHookReached`),
  `GuardedCompatMixinPlugin` (base for per-mod plugins: reads the target class with ASM, applies a shape predicate, records
  the verdict), `common.CompatGate`, `info.InfoCompatModule`.
- **compat modules**: `flowingfluids.patches` (four patches, own plugin, `PatchSwitch` reads the toml directly because
  ForgeConfigSpec is not loaded when mixins are chosen), `flowingfluids.probe` (start-up GATE 0 self check),
  `mekanism` (water forcing hook + sweep hook, **two mixin configs and two plugins** so one failing never disables the
  other), `mekanismelements` (Seawater Pump), **`alexscaves`** (1.3.0: Drain; `DrainFillPlan` pure planner, `AlexsCavesDrainBridge`,
  `DrainWorldEffects` by reflection, `guard.DrainLogicShape`, own mixin config and plugin, verdict id `alexscaves_drain`).
- **client**: `FluidCompatClient` + `client.yacl.YaclConfigScreenFactory` (tabs Core / Mod Compat List / Logging; YACL is
  optional and compile-only from libs/).
- Mixin configs (all `required:false`, `defaultRequire:0`, listed in the jar manifest `MixinConfigs`, the attribute that is known to
  work on Forge 1.20.1; a `[[mixins]]` block in mods.toml is not used here): `fluidcompat.compat.flowingfluidspatches.mixins.json`,
  `...mekanism.mixins.json`, `...mekanism.sweep.mixins.json`, `...mekanismelements.mixins.json`, `...alexscaves.mixins.json`.
  **A new config must be added in THREE places: the file, the `mixin { config ... }` block and the manifest `MixinConfigs` list in
  build.gradle** (1.2.0 forgot two of them, see section 3). One shared refmap
  `fluidcompat.refmap.json` (written by the Mixin annotation processor; MDG `mixin { add sourceSets.main, ... }`).

### Key design decisions (do not redo without new evidence)

1. **SRG at runtime.** Forge 1.20.1 runs vanilla and every released mod with SRG names (`m_6425_`...), the IDE shows Mojang
   names. Every bytecode guard therefore carries both spellings (`ObfNames`, plus per-guard constants). SRG ids used were all
   read from real bytecode or Forge patch files. Vanilla-targeting mixins need the refmap.
2. **Guard before mixin.** Each hook has a pure-ASM shape guard run by a per-mod `IMixinConfigPlugin`; if the target mod
   changes, the hook switches itself off with a log line. Guards were tested on the real jars and on mutations.
3. **"Allowed" is not "applied".** A verdict only means the guard accepted the code; Mixin can still fail to inject. Logs
   say "allowed", and the hook itself logs "reached for the first time" when the running game uses it.
4. **State lives in the machine.** Per-pump state is a `@Unique` field added by the mixin (`PumpSweepState`,
   `SweepCursor`): no static maps, nothing to clean up. Forge 1.20.1 has no attachments.
5. **Fail open.** A broken hook falls back to the mod's original behaviour and logs via `errorThrottled`.
6. **World is charged exactly what a machine gains** (levels x 125 mB; Heavy Water yield scaled the same way).
7. Java 17: no `Math.ceilDiv` (Java 18), no `List.getFirst` etc. Scan for them; `javac -source 17` does not catch API use.
8. **New facts (1.3.0):** `CompatMixinState.hasVerdict(id)` tells "plugin never ran" (config not loaded) from "guard said no"; modules must use it
   before saying "NOT allowed". Flowing Fluids `placeFluidAmountFromPos` cannot place into an empty cell; `modifyFluidAmountAtPos` can.
   Plan the destination, then charge the world, then pour: a failure can only lose fluid.
9. Mixin facts learned the hard way: **name vanilla calls by their SRG id with `remap = false`** (Forge 1.20.1 runs SRG; a `remap = true` `@At` needs a refmap entry that was never proven for INVOKE targets); a `@Redirect` handler's first parameter must be the **exact** owner type (a supertype
   is rejected); an `@At` **inherits the injector's `remap` flag**, so with `@Redirect(remap=false)` the `@At` must say
   `remap=true` to reach the refmap; `@Pseudo` is needed when the target class is not on the compile classpath;
   `@SuppressWarnings("public-target")` silences the "target is public" note; `@Shadow` of a private method uses a
   non-private abstract declaration.

## 3. Version history

- **1.0.0** skeleton: API/core ported from NeoForge 2.2.3, four Flowing Fluids patches, GATE 0 probe. Tested in game:
  probe passed, negative-removal and erase patches active, water-wheel patch correctly skipped (fixed in FF 1.0.8).
- **1.1.0** Mekanism Electric Pump hook (`@Redirect` on `CachedBooleanValue.get()`). **Never applied**: Mixin rejected the
  handler signature, the log still said "active".
- **1.1.1** Mekanism rebuilt: hook on the read of `Fluids.WATER` in `suck(BlockPos,boolean,boolean)` so water takes the lava
  pickup path; LiquidBlock guard accepts `getFluid()`; YACL screen; build warnings removed; honest log lines. Tested:
  hook reached and forced; fast-interaction patch active; pump still stopped at thin water.
- **1.2.0** (built and run by the user; the log showed `[mekanism] Electric Pump leftover sweep is NOT allowed`): leftover sweep (api.sweep,
  core.sweep, Mekanism sweep mixin, sweep guard, `[sweep]` config), Mekanism Elements Seawater Pump, YACL groups for both, docs.
  **Packaging bug found in the 1.3.0 session:** build.gradle listed only two mixin configs, so the sweep and Seawater configs were
  never loaded; the plugin never ran (no `[FluidCompat/Mixin]` line in latest.log) and the module blamed the pump. Fixed in 1.3.0.
- **1.3.0** (built, uploaded and run: all five mixin configs loaded, Drain hook reached, Seawater hook reached): Alex's Caves Drain compat (section 12); all five mixin configs registered; module logs
  distinguish "no verdict" from "refused"; sweep guard says which part of the Mekanism pump is missing and accepts `invokespecial` and any
  Mekanism tank owner; README, CHANGELOG, CREDITS, PORT_NOTES, YACL group, lang keys.

## 4. Verified facts (bytecode of the real jars; "source" = Forge branch 1.20.1 / Mixin repo cloned from GitHub)

**Forge 47.4.28 (1.20.1).** `LiquidBlock.neighborChanged/onPlace` body (seen in the real game): `canInteract` (Forge), `ifne`,
`BlockState.getFluidState`, `FluidState.getType`, `LiquidBlock.getFluid()`, `getTickDelay`, `scheduleTick`. SRG ids:
`m_6861_` neighborChanged, `m_6807_` onPlace, `m_6425_` Level.getFluidState, `m_60819_` BlockState.getFluidState, `m_76152_`
getType, `m_76178_` FluidState.isEmpty, `m_6718_` getTickDelay, `m_186469_` scheduleTick, `m_7702_` getBlockEntity, `m_7731_`
setBlock, `m_142598_` BucketPickup.pickupBlock, `f_50016_` Blocks.AIR, `f_76193_` Fluids.WATER. APIs present (source):
`ResourceLocation.fromNamespaceAndPath` (backport), constructor injection of `FMLJavaModLoadingContext`,
`ModContainer.addConfig`, `ConfigScreenHandler.ConfigScreenFactory`, `ForgeConfigSpec.save()/getDefault()`. No attachments.
`MinecraftServer.tickTimes` is the tick-time source (no `getAverageTickTimeNanos`).

**Flowing Fluids 1.0.6 and 1.0.8 (1.20.1 Forge).** Same class list; SRG-named, no refmap. API `FlowingFluidsAPI` (VERSION 3).
1.0.6 had the water-wheel listener bug (`notifyListeners` looked the wheel up at the fluid cell); **1.0.8 fixed it**.
`removeFluidAmountFromPos(level,pos,fluid,min,max)`: origin without fluid returns 0; origin holding at least `max` removes
`max` from the origin alone; else a list-based search over at most 40 cells; nothing removed if the total is below `min`.
`FlowingFluidsApiImpl.removeFluidAmountFromPos` still has no validation of negative `max`; `removeAllFluidAtPos` still erases
any non-air block. FF's own `MixinLiquidBlock` targets `m_54696_` (vanilla `shouldSpreadLiquid`), which Forge's patch no
longer calls: unverified lead that part of FF's obsidian/cobble handling may be inert on Forge 1.20.1.

**Mekanism 10.4.16.80, `TileEntityElectricPump`.** No `shouldPump`. `onUpdateServer` calls `suck()Z` once per work cycle (`ticksRequired`,
about 20 ticks at base speed; its exact value was not read) only if the tank is empty or `estimateIncrementAmount() <= tank.getNeeded()`. `suck()` calls `suck(BlockPos,hasFilter,addNode)`
on the block below, then copies and shuffles `recurringNodes`, checks six neighbours of each within range, removes the node.
`suck(BlockPos,ZZ)Z`: acts only on `isSource()`; for a `BucketPickup` fluid: `if (fluid == Fluids.WATER && !pumpWaterSources.get())`
skip `pickupBlock`, else pickup; default of the setting is false, hence endless water. `getOutput(Fluid, hasFilter)`: Heavy
Water amount with a Filter Upgrade, else 1000 mB. `suck(FluidStack,BlockPos,addNode)` sets `activeType`, optionally adds the node,
inserts into the tank (EXECUTE, remainder ignored) and fires a game event. `recurringNodes` only ever holds sources that were
pumped, so it cannot find thin water.

**Mekanism Elements 3.0.1.** `fixdol.mekanismelements.common.tile.machine.TileEntitySeawaterPump.onUpdateServer()V`: ocean biome and
a water source below, one call `fluidTank.insert(SEAWATER_STACK, Action.EXECUTE, AutomationType.INTERNAL)`.

**YACL 3.6.6 Forge 1.20.1.** modId `yet_another_config_lib_v3`; all builder methods used were checked in the jar
(`range`/`step` live in `SliderControllerBuilder`).

**ModDevGradle Legacy (docs in its repo, LEGACY.md).** `mod*` configurations remap SRG jars but accept coordinates only (a
file collection fails with "Cannot convert ... DependencyConstraint"): libs/ is used as a `flatDir` repository and the
coordinate is derived from the file name. jar reobf is automatic.

## 5. Differences from the NeoForge 1.21.1 line

Config classes `ForgeConfigSpec`; events `MinecraftForge.EVENT_BUS`, `@Cancelable`; no attachments (so no PumpStatistics, no
Jade line); `getIntakeResult()`; `pickupBlock` without Player; tick time from `tickTimes`; YACL via the Forge config screen
extension point; `compat` modules differ because Mekanism 10.4 has no `shouldPump`. The NeoForge line still has its own
Mekanism hook (`shouldPump`), pipes module, PNC, IE, MI, Alex's Caves, MDG: none ported yet.

## 6. Config summary (`fluidcompat-compat.toml`, new sections only; never reset old keys)

general.compatEnabled; logging.*; auto_balanced.*; flowing_fluid_patches.disablePatches / fastInteractionChecks (restart);
mekanism_electric_pump.enabled / water / drainLeftovers; alexscaves_drain.enabled / maxLevelsPerCycle (512) / intervalTicks (20) / fillSpread (10) / worldEffects (true); mekanism_elements_seawater_pump.enabled / drainPercent (100) /
minTicksBetweenIntakes (0) / shortfallBehavior (SCALE_DOWN); sweep.enabled, maxSweepsPerTick (8), maxMicrosPerTick (1500),
emergencyMspt (90), tripCooldownSeconds (30), maxTripsPerSession (3), idleBackoffMaxCycles (4), reach (8), scanCellsPerCall (24).

## 7. The sweep, in one page

Problem: a vanilla-style pump only sees full source blocks; Flowing Fluids drains a pond into thin layers that stop moving at
a small height difference, so the pump stopped at about 2 levels and never resumed.
Mechanism: when `suck()` returns false, `TileEntityElectricPumpSweepMixin` (RETURN inject) asks `MekanismSweepBridge`, which
(1) skips cycles while the pump backs off, (2) reads the tank through the Forge fluid capability (fail closed) and limits the
request to levels that fit, (3) calls `FluidCompatApi.sweeps().sweep(...)`. The service checks the fluid is finite, asks the
`SweepGovernor` (per-tick cap shrunk by Auto Balance, cost trip, emergency trip, permanent stop after N trips), then
`SweepPlanner`: five seed cells + the cell below, then the next `scanCellsPerCall` entries of the shared `ReachTable` (disc
sorted by distance, two layers, `SweepCursor` int in the pump, chunks never loaded), then one drain through the normal
`requestIntake` (so events, backend choice and clamping apply). The pump inserts exactly the levels drained, converted at the
same rate as a full bucket, via its own `suck(FluidStack, BlockPos, false)`.
Costs: at most 6 + 2 x 24 block reads per call plus one capped Flowing Fluids collector call; idle pumps back off; all state is
a few ints in the pump. Model results (not the real game): conserved, everything within reach drained, later inflow drained,
at most 29 reads per search. Known limit: water beyond `reach` that does not flow closer stays.

- **1.3.1** (delivered, **not run yet**): (1) Seawater Pump thin water: the pump needs `FluidState.isSource()` and `getType()==Fluids.WATER` below it
  and the 1.3.0 intake took 2 levels out of that same cell, so it stopped after 1-2 cycles; new own mixin config `mekanismelements.thinwater`
  (two `@Redirect` on those two FluidState calls, guard `SeawaterWaterCheckShape`, config `drainThinWater`), the world is still charged for all
  seawater. (2) Drain: `intakeReach` (default 3) takes fluid from the nearest fluid cell around the cell above (pure `FluidReach`), and an idle
  poll (x4 interval) keeps a switched-on Drain awake; the original sleeps when the cell above is dry. (3) New optional module `fluidlogged`
  (section 13). Three configs registered in the three places.

- **1.4.0** (built and run: IE and GT hooks allowed, IE canConvertToSource hook reached, GT sweep reached; the cobblestone was still placed): (1) logs moved to `logs/fluidcompat/` (`FluidCompatLog`, same file names and rollover). (2) New module
  `immersiveengineering` (section 14). (3) New module `gtceu` (section 15). (4) New core class `core.thin.ThinFluidCells` (per-cell thin-layer rule).
  Two configs registered in the three places (now nine mixin configs).

- **1.4.1** (built and run: cobblestone hook applied and skipped cobblestone; pipes module matched immersiveengineering:fluid_pipe and set waterlog mode IGNORE; IE config does have `machines.pump.placeCobble` in the server config): (1) IE cobblestone moved to its own mixin `FluidPumpCobbleMixin` with its own config `...immersiveengineering.cobble.mixins.json`, plugin and strict guard `CobbleContract`
  (order drain-simulate, tank, drain-execute, cobblestone, tank fill; `Blocks.COBBLESTONE` read just before the single `setBlockAndUpdate`); decision as in the NeoForge line (`finiteDrainTarget` before the second drain,
  or the pump's `searchFluid` finite). (2) Every hook on a vanilla call now names it by its SRG id with `remap = false` (`m_46597_`, `m_76152_`, `m_76170_`): the 1.4.0 `remap = true` + refmap route is unproven and is the
  likely reason the cobblestone hook never applied; guards check the SRG spelling only. The "refmap carries" log lines were removed. (3) New pipes module `compat.flowingfluids.pipes` ported from the NeoForge line
  (non-displacers through the FF API, waterlog flow mode IGNORE in memory, `OrphanPipeWaterJanitor`, `CleanupBudget`, `PipeBlockMatcher`, config `flowing_fluids_pipes` incl. `blockClasses` default IE/GT/Mekanism/XNet,
  tag `fluidcompat:fluid_passable_blocks`). Fixes water stuck inside a waterlogged pipe after the pond dropped to it. Three mixin configs registered in the three places (now ten).

- **1.4.2** (current, **not built or run yet**): IE pump stopped when only thin water was left in front of it: `prepareAreaCheck` seeds the search with the block in front of each INPUT side and `checkAreaTick` only walks fluid blocks, so a dry seed ends the search.
  New hook `IePumpBridge.extendSeeds` (RETURN of `prepareAreaCheck`, `openList` shadowed) moves a dry seed to the nearest finite fluid within `immersive_engineering.intakeReach` (default 8) using `core.thin.FluidReach` (moved from alexscaves).
  Pump-cycle thin drain now takes up to a bucket from the connected thin body (`ThinFluidCells.connectedLevels` / `drainBody`); the area search still counts one cell. Model: 54 -> 12 cycles to empty a thin film, tank equals world loss.

## 8. Test status and what to confirm for 1.4.2 (then 1.4.1) (then 1.4.0, 1.3.1, 1.3.0, 1.2.0)

**To confirm for 1.4.1:** `[immersiveengineering] cobblestone hook allowed`, then `Fluid Pump cobblestone skipped for the first time`; no cobblestone from the pump. If cobblestone still appears and the first line is missing,
send latest.log (a `Mixin apply failed` or `[immersiveengineering_cobble] guard refused ...` line). `[flowing_fluids_pipes] N pipe block(s) matched` (N > 0 with IE/GT installed), `registered ... non-displacers`, `waterlog flow mode changed ... -> IGNORE`;
a pump with a pipe on top in a pond: after the pond drops to the pipe the stuck water disappears without breaking the pipe (`cleaned N orphan waterlogged pipe(s)` at debug level). Seawater thin water hook as in 1.3.1.

## 8d. What to confirm for 1.4.0

**To confirm for 1.4.0:** logs now in `logs/fluidcompat/`. IE (needs IE 10.2.0 + Flowing Fluids): `[immersiveengineering] Fluid Pump hooks allowed`, `refmap carries
FluidState.getType (m_76152_): true, Level.setBlockAndUpdate (m_46597_): true` (if false tell me), then `Fluid Pump hook reached for the first time`; a pump on a pond
drains it (source and thin blocks), the pond total drops by what the tank gains, no free water from two source blocks, no cobblestone, `drained a thin ... layer`
line appears. GT (needs gtceu 7.5.3): `[gtceu] Pump hook allowed`, and after the source blocks are gone `Pump leftover sweep reached for the first time`; puddles around
the pump head disappear and the tank gains exactly their levels. No `Mixin apply failed` mentioning fluidcompat in latest.log.

## 8c. What to confirm for 1.3.1

**To confirm for 1.3.1:** log lines `[mekanism_elements] Seawater Pump thin water hook allowed`, `refmap carries FluidState.isSource (m_76170_): true,
FluidState.getType (m_76152_): true` (if false the hook cannot work in the real game: tell me), then `kept running on a thin water layer for the first
time`; the pump keeps making seawater for minutes in an ocean. Drain: with thin water two blocks away the Drain starts pulling it, nothing duplicated.
`[fluidlogged] block list hook allowed`, `flooding started`, then `flooded alexscaves:copper_valve ... for the first time`; a valve beside a pond
(with at least 8 levels of connected water around it) becomes waterlogged and the pond loses 8 levels; a valve on top of a Drain keeps refilling.
No `Mixin apply failed` mentioning fluidcompat in latest.log.

## 8a. What to confirm for 1.3.0

**To confirm for 1.3.0** (add Alex's Caves 2.0.2 + Citadel to the instance; Mekanism Elements optional): `fluidcompat.log` shows
`[mekanism] Electric Pump leftover sweep allowed` (or, if it still refuses, a `[mekanism_sweep] guard refused the pump: <part>` line in latest.log:
send it, and the Mekanism jar), `[alexscaves] Drain hook allowed`, and after a Drain works `[alexscaves] Drain hook reached for the first time`.
Gameplay: a Drain with a redstone signal under a pond moves water to the room below and the total stays the same (count buckets or compare the
source blocks before and after); thin water above it is drained too; a full room below stops it (no water destroyed, nothing duplicated); a Copper
Valve above a Drain still lets it work; lava with `finiteLava` off still behaves like the original; sound and particles still play. No
`Mixin apply failed` mentioning fluidcompat in latest.log.

## 8b. What to confirm for 1.2.0 (its sweep only started loading in 1.3.0)

Confirmed in game (1.1.1): GATE 0, refmap entries, negative-removal and erase patches, fast-interaction patch active, Electric
Pump water hook reached and forced.
**To confirm for 1.2.0** (log lines in `fluidcompat.log`):
`[mekanism] Electric Pump leftover sweep allowed`, `[mekanism_elements] Seawater Pump hook allowed`, after a pump runs:
`[mekanism] Electric Pump leftover sweep reached for the first time: <status>`, `[mekanism_elements] Seawater Pump hook reached for
the first time`. No `Mixin apply failed` mentioning fluidcompat in `latest.log` (a failure of the sweep config alone means the
`@Shadow` of Mekanism's private methods needs another approach). Gameplay: a pond drains to nothing within the reach; breaking a
dam so water flows in makes the pump drain again without breaking/replacing a block; a Seawater Pump removes water from the
ocean cell below; Filter Upgrade still gives Heavy Water; spark: `FluidSweepServiceImpl` should be negligible; try
`sweep.maxMicrosPerTick` very low to see the guard log `[sweep] guard stopped ...`.
Unverified: the whole of 1.2.0 in game, the build, how real Flowing Fluids levels thin water toward a drained spot (only modelled).

## 13. Fluidlogged module (1.3.1)

Fluidlogged 2.0.1-beta.2 on Forge 1.20.1 has no addon API (only its own `Config` lists). Hook: `FluidloggedConfigMixin` adds "yes" to the static
`Config.isFluidloggable` / `isFluidPermeable` for listed blocks (guard `FluidloggedConfigShape`, verdict id `fluidlogged_lists`, tested on the real
class). Flooding: `FluidloggedFlooder` (Forge events: `ChunkEvent.Load` queue scanned 2 chunks per tick with a palette check, `EntityPlaceEvent`, level tick
pass every `floodIntervalTicks`, `FloodQueue` rotating batches of `maxBlocksPerPass`). A listed block whose cell holds no fluid (`Level.getFluidState`
sees Fluidlogged storage) and that touches a free-standing water cell gets `removeFluidAmountFromPos(source, WATER, 8, 8)` (all or nothing); on success
it is waterlogged (blocks with the property) or filled through `LevelExtension.setFluid` by reflection. Config `fluidlogged.*`, default list
`alexscaves:copper_valve`, applied live (list identity). Do not store water twice: never flood a cell that already has a fluid. Water only; the module
needs Flowing Fluids to be the active backend. Known limits: FF's own waterlog flow mode may move the water out again (then it is re-flooded, no net
change); stored (non-waterlogged) water is not taken back by the Drain; no YACL control for the list (edit the toml). Findings about the Copper Valve
(it does switch the Drain on from the side; the Drain needs fluid in the cell above) are in docs/PORT_NOTES_1.20.1.md.

## 14. Immersive Engineering Fluid Pump (1.4.0)

IE 10.2.0-183, `FluidPumpBlockEntity`; verified facts in docs/PORT_NOTES_1.20.1.md. One mixin class, `FluidPumpBlockEntityMixin`, nine `@Redirect`s (all `require = 0`):
`canConvertToSource` x3 (area search start, neighbour, infinite rule) returns false for finite fluids; `getType` and `Utils.getRelatedFluid` in the area search return the
source variant (the search compares with `==`); `Utils.drainFluidBlock` x3 (search SIMULATE, cycle SIMULATE, cycle EXECUTE) answers thin cells with a stack of exactly their
levels (`ThinFluidCells`), anything else goes to IE's own method by MethodHandle; tank `fill` ordinal 1 gives the tank what the world really gave (the shortfall of the EXECUTE
drain; without this an intake listener that gives less duplicates water, simulated); cobblestone `setBlockAndUpdate` is skipped for finite fluids (`searchFluid` is `@Shadow`ed).
Guard `PumpContract` (all or nothing: exact call counts in the three methods, tested on the real class and on mutations), `IePumpHealth` breaker (5 failures in a row).
Config `immersive_engineering.finitePump / noCobbleForFiniteFluids / drainThinFluids`. IE's own cobblestone switches: server config `pump_placeCobble` and a per-pump toggle.
Known limits: one cell per 40 ticks per pump (IE's own rate); fluids other than water follow `FiniteFluidService.isFinite`; source blocks go through IE's own drain.

IE cobblestone (1.4.1): `immersive_engineering.noCobbleForFiniteFluids` is the only switch (IE 10.2.0 has no config for it). The main hooks and the cobblestone hook are two mixin classes with two guards on purpose.

## 15. GregTech CEu Modern Pump (1.4.0)

GTCEu 7.5.3, `PumpMachine`. Hook `PumpMachineMixin`: RETURN of `pumpCycle()` calls `GtPumpBridge.afterPumpCycle`. When the pump's queue is empty and the pump head cell holds a finite
fluid (thin allowed), the sweep service (`api.sweep`) drains up to a bucket of levels around the head; the tank gets `levels x 125 mB` through `cache.fillInternal` (SIMULATE first,
largest amount that fits), energy `V[tier] x 2` as in GT's own cycle. GT is reached by reflection (`GtPumpAccess`: `pumpQueue`, `cache`, `pumpHeadY`, `energyContainer`, `getTier`).
State is a `@Unique` field (`GtPumpState`: cursor and idle backoff). Guard `PumpMachineShape` tested on the real class. Config `gtceu_pump.enabled / drainLeftovers`.
Source blocks stay on GT's own path (already finite). Not done: a hook that gives thin cells inside the pump's own queue (GT's `BucketPickupHandlerWrapper` always reports a full bucket).

## 12. Alex's Caves Drain (1.3.0)

Original (bytecode of 2.0.2, section 4 of docs/PORT_NOTES_1.20.1.md): moves fluid from above to below, but `count` goes up for every liquid cell met
whatever its level, and the cells are met repeatedly; a model of it gained water in 261 of 300 random ponds. Replacement: `AlexsCavesDrainBridge.handle`
(HEAD inject with cancel on `drainLogic`): phase one is read only (fluid above must be finite and the active backend must be Flowing Fluids, a real
free-standing fluid cell is found, also through a waterlogged valve, the destination is planned with `DrainFillPlan`); phase two charges the world through
`requestIntake` for exactly the planned levels and pours exactly what came out with `modifyFluidAmountAtPos`, reading back each cell. Next tick after
`intervalTicks` (x4 when nothing moved). Anything not handled returns false and the original runs. Since 1.3.1 it also takes fluid from the nearest fluid cell within `intakeReach` and polls slowly while on. Limits: waterlogged blocks and `drain_breaks` blocks are
not handled by the replacement. Tested: guard on the real class and four mutations; planner model (300 worlds, conservation exact, 0 invariant
violations); planner cost 11 us worst case, 54 us for a full cave. Not tested: build, injection, real game.

## 9. Candidates for the next compat (research, web listings + earlier bytecode work)

No large industrial mod with a world pump exists **only** on 1.20.1; the useful targets are the shared ones where 1.20.1 packs are
biggest. Suggested order by value x cost: (1) **Alex's Caves Drain / Copper Valve** (the 1.20.1 original; a CurseForge player
asked for it; the NeoForge hook can be re-derived from bytecode), (2) **Immersive Engineering 11.x Fluid Pump** (older line than
12.4.2; the NeoForge guard design is all-or-nothing), (3) **PneumaticCraft Liquid Hopper / Gas Lift**, (4) **Industrial Foregoing
Fluid Pump** (replaces drained blocks with cobblestone per an old wiki, re-check), (5) **Ranged Pumps**, (6) **Cyclic Fluid
Collector** (exists on 1.20.1 and 1.21.1, mechanism unverified), (7) **Modern Industrialization** pumps (different major
version, may be a rewrite), (8) **Ad Astra Water Pump**, **Oritech Pump** (wiki: drains a whole connected body, loader and
version unverified). 1.20.1-only but small: **Simple Sponge Mod** (OpenBlocks-style sponges, 1.20.1/1.19.2 Forge), **Fluid Drain**
(1.20.1 Forge, water/lava drain and fill blocks, about 1.5K downloads), Mega Sponge (1.20.1), Waterdog's Simple Pumps, Hydro
Machines, Factocrafty Fluid Pump (old), Mechanical Pump (loader unverified). Sponges delete fluid (a sink, not a duplicator);
**Permanent Sponges** (3.2M downloads, all loaders) keeps an area dry and may fight Flowing Fluids' flow: worth a look. Rejected
categories: infinite generators (Atmospheric Water Generator, Sourceflow Infinite) are infinite by design; Create has its own
Flowing Fluids settings. Thermal Series is 1.20.1-only on the listings found but no world-draining device is known (unverified).
Before any of them: get the real jar and read the bytecode, as done for Mekanism.

## 10. Sandbox and tooling notes

- `git clone` of github.com repos works (own repo, MinecraftForge `1.20.1` branch, ModDevGradle, SpongePowered/Mixin). Maven and
  mod hosts are not reachable; mod jars must come from the user (upload names have dots turned into underscores).
- Bytecode: `java -m jdk.jdeps/com.sun.tools.javap.Main -p -c -s -cp <dir> <class>` (the image has no `javap` binary).
  Syntax pass: `java -m jdk.compiler/com.sun.tools.javac.Main -Xmaxerrs 9000 -source 17 -target 17 -proc:none ...` then check
  that no error is a syntax error and no unresolved symbol is a project class (`--release 17` is unavailable, it is a JRE).
- Guard tests on real jars: copy the guard classes to a temp dir, `sed` `org.objectweb.asm` to `jdk.internal.org.objectweb.asm`,
  compile and run with `--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED` and `.tree`; load the extracted
  class with `ClassReader`, mutate the `ClassNode` (rename, remove, flip a branch) to prove the guard turns the hook off.
- Pure-logic simulations (governor, back-off, reach table, a toy Flowing Fluids pond) compile directly from the project sources
  because those classes have no Minecraft types; stub nothing else.
- Bash tool runs `sh`: avoid brace expansion and `<(...)` in one-liners, write a script file and run it with `bash`.
- Zip to `/mnt/user-data/outputs` and call `present_files`. A zip cannot delete files: list removals in the chat.

## 11. Open items

1. Run 1.4.0 and read the logs (section 8). 2. Pick the next compat from section 9 (Alex's Caves Drain is done; Immersive
Engineering 11.x pump and PneumaticCraft are next by value/cost). 3. Replacement for attachments before any module needs persistent per-machine data. 4. README tested-
versions table after more tests. 5. Optional: unit tests in `src/test` for the pure classes (governor, reach table, back-off).
6. Possible Flowing Fluids upstream notes (not Fluid Compat's job): `MixinLiquidBlock` targeting `m_54696_` on Forge; issue #195
(slabs vanish) and #157 (Infinity Cave / world-gen plugging) remain unanalysed.
