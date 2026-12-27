<h1 align="center">
  <img src=".github/logo.png" alt="brigo thumbnail" width="300">
</h1>

<div align="center">

[![modrinth](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/modrinth_vector.svg)](https://modrinth.com/mod/brigo)
[![curseforge](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/curseforge_vector.svg)](https://www.curseforge.com/minecraft/mc-mods/brigo)
[![github](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/github_vector.svg)](https://github.com/xhyrom/brigo)

![fabric](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/fabric_vector.svg)
![forge](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/forge_vector.svg)

[![ko-fi](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/donate/kofi-singular-alt_vector.svg)](https://ko-fi.com/xhyrom)

</div>

**Brigo** brings modern Brigadier-style command suggestions and autocomplete to legacy Minecraft versions.

<div align="center">
  <img src=".github/gallery/command_time.png" alt="brigo command time">
</div>

## What is brigo?

Brigo is a mod that brings Brigadier-style command suggestions, syntax highlighting, and argument previews to older Minecraft versions.
It works on the **client side** to improve the command UI on most servers, but can also be installed **server-side** to provide deeper integration, such as custom command trees and better suggestion accuracy.

## How do I use it?

Brigo works out of the box on most legacy servers, but installing it on both client and server provides the best experience.

## Supported versions

| Minecraft | Forge | Legacy Fabric | Ornithe |
| --- | :---: | :---: | :---: |
| 1.7.10 | ✅ | ✅ | ✅ |
| 1.8.9 | ✅ | ✅ | ✅ |
| 1.9.4 | ✅ | ✅ | ✅ |
| 1.10.2 | ✅ | ✅ | ✅ |
| 1.11.2 | ✅ | ✅ | ✅ |
| 1.12.2 | ✅ | ✅ | ✅ |

Download the jar matching your Minecraft version and loader:

- **Forge:** `brigo_forge-<version>+<minecraft>.jar` (requires [UniMixins](https://modrinth.com/mod/unimixins))
- **Legacy Fabric:** `brigo_fabric-<version>+<minecraft>.jar` (requires [Legacy Fabric API](https://modrinth.com/mod/legacy-fabric-api))
- **Ornithe:** `brigo_ornithe-<version>+<minecraft>.jar` (requires [Ornithe Standard Libraries](https://modrinth.com/mod/osl))

## Architecture

Multi-version support is developed on the `feat/multi-version-support` branch. Shared logic lives in pure Java libraries: `libs/glyph` holds command definitions and suggestion data, `libs/relay` holds the versioned command-tree protocol, and `libs/lattice` holds the client runtime and suggestion UI state.
Each Minecraft version provides a shared adapter under `versions/<minecraft>/shared`, with thin loader-specific entrypoints under `versions/<minecraft>/<loader>`. The full 18-target matrix (six Minecraft versions across Forge, Legacy Fabric and Ornithe) is declared in `gradle/targets.json`.
