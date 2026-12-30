<h1 align="center">
  <img src="../../../.github/forge.png" alt="forge thumbnail" width="300">
</h1>

This module implements Brigo for [MinecraftForge](https://files.minecraftforge.net/) on Minecraft 1.5.2. The shared adapter and mixins for this version live in [`versions/1.5.2/shared`](../shared).

Forge 1.5.2 loads coremods from the `coremods` folder, so place `brigo_forge-<version>+1.5.2.jar` there rather than in `mods`. The coremod provides a small LaunchWrapper compatibility bridge for Mixin 0.7.11, preloads FML's legacy ASM transformers on Mixin's shaded ASM 5, and bundles Gson, Commons IO, Log4j 2 and Mixin because Forge 1.5.2 predates UniMixins.
