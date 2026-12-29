<h1 align="center">
  <img src="../../../.github/forge.png" alt="forge thumbnail" width="300">
</h1>

This module contains the MinecraftForge 1.5.2 adapter sources, shared with [`versions/1.5.2/shared`](../shared). It is not enabled in `gradle/targets.json`: Forge 1.5.2 predates LaunchWrapper and has no compatible Mixin bootstrap (UniMixins targets 1.7.10+, and Sponge Mixin / MixinBooter require LaunchWrapper or ModLauncher), so a runtime target cannot apply the shared mixins. Unimined's FG1 path can still compile and remap these sources if a bootstrap is introduced later.
