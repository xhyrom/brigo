<h1 align="center">
  <img src="../../../.github/forge.png" alt="forge thumbnail" width="300">
</h1>

This module contains the MinecraftForge 1.4.7 (6.6.2.534) adapter skeleton, shared with [`versions/1.4.7/shared`](../shared). It is not enabled in `gradle/targets.json` yet: Forge 1.4.7 exposes the older two-argument FML `IClassTransformer` API and a different coremod/mod-container setup, so it still needs its own adapter to the Mixin bridge introduced for Forge 1.5.2. Unimined's FG1 path can compile and remap these sources once that bridge is added.
