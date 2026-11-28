# Credits

- **Flowing Fluids** by Traben, GNU LGPL 3.0. Required dependency, never bundled. Fluid Compat only calls its public
  API and patches it with mixins; no Flowing Fluids code or assets are copied.
- **Alex's Caves** by Alexthe668 and Noonyeyz (its 1.20.1 `mods.toml` says GNU LGPL): one hook on the Drain. Nothing is
  copied; the hook only names a class and a method, and the Drain's sound message is sent by name.
- **Immersive Engineering** by BluSunrize (Blu's License of Common Sense): the Fluid Pump hooks only name classes, methods and
  descriptors of the pump and call its own drain method by name. Nothing is copied.
- **GregTech CEu Modern** by the GregTech CEu team (LGPL-3.0): one hook after the pump cycle; the pump's private state is read
  by name. Nothing is copied.
- **PneumaticCraft: Repressurized** by desht and MineMaarten (GNU GPLv3): one hook on its shared fluid pickup routine and one
  after the Liquid Hopper's import. They only name classes and methods of PneumaticCraft. Nothing is copied.
- **Ad Astra** by Alex Nijjar (Terrarium License): one hook on the Water Pump. It only names a class and its methods; nothing is
  copied. **Botarium** by CodexAdrian (MIT), which Ad Astra uses for its tanks, is read by name and never linked.
- **Fluidlogged** by Leximon (MIT; the 1.20.1 build credits MoreThanHidden): optional. One hook adds the listed blocks to
  its "can hold a fluid" and "fluid passes through" answers, and its level extension is called by name to store water.
  Nothing is copied.
- **Mekanism Elements** (MIT): one hook on the Seawater Pump. Nothing is copied; the hook only names a class, a method and
  a call.
- **Mekanism** (MIT): one hook on the Electric Pump. Fluid Compat copies nothing from it; the hook only names a class,
  a method and a setting.
- **YetAnotherConfigLib** by isxander (LGPL-3.0-or-later): optional, only for the settings screen. Never bundled.
- **MultiLoader-Template** by Jared (CC0 1.0): the build scaffolding this project started from.
- **Minecraft Forge** (LGPL 2.1) and **ModDevGradle** by NeoForged: build and runtime platform.
- Fluid Compat itself is MIT licensed, by thanhtnt2.

Bug reports about Fluid Compat go to thanhtnt2, never to the authors of Flowing Fluids or of any other mod.
