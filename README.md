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
| 1.4.7 | — | ✅ | ✅ |
| 1.5.2 | ✅ | ✅ | ✅ |
| 1.6.4 | ✅ | ✅ | ✅ |
| 1.7.10 | ✅ | ✅ | ✅ |
| 1.8.9 | ✅ | ✅ | ✅ |
| 1.9.4 | ✅ | ✅ | ✅ |
| 1.10.2 | ✅ | ✅ | ✅ |
| 1.11.2 | ✅ | ✅ | ✅ |
| 1.12.2 | ✅ | ✅ | ✅ |

Download the jar matching your Minecraft version and loader:

- **Forge:** `brigo_forge-<version>+<minecraft>.jar` (requires [UniMixins](https://modrinth.com/mod/unimixins) on 1.7.10+; 1.5.2 and 1.6.4 bundle Mixin. On 1.5.2, place the jar in the `coremods` folder)
- **Legacy Fabric:** `brigo_fabric-<version>+<minecraft>.jar` (requires [Legacy Fabric API](https://modrinth.com/mod/legacy-fabric-api))
- **Ornithe:** `brigo_ornithe-<version>+<minecraft>.jar` (requires [Ornithe Standard Libraries](https://modrinth.com/mod/osl))

## Architecture

Brigo builds one jar for each Minecraft version and mod loader, but all of them share the same command and suggestion code.

### Shared libraries

Code that does not depend on a specific Minecraft version lives in `libs/`:

- **`glyph`** — command definitions, argument types, suggestions and configuration.
- **`relay`** — the versioned command-tree packet format and server suggestion requests.
- **`lattice`** — client/server runtime orchestration and suggestion popup behaviour.
- **`plume`** — compile-time adapter for Ornithe's OSL Commands API, merged unrelocated into Ornithe jars.

### Version adapters

Each Minecraft version has one shared adapter in `versions/<minecraft>/shared/` that connects the shared libraries to that version's game code (mixins, packets, commands and data lookups). The small modules under `versions/<minecraft>/{forge,fabric,ornithe}/` only add the loader entrypoint and metadata.

```text
chat input
    │
    ▼
lattice ──uses──► glyph  (command definitions & suggestions)
    │
    └──uses──► relay   (command-tree packets & requests)
    │
    ▼
versions/<minecraft>/shared ──► forge / fabric / ornithe
```

The supported Minecraft versions, loader versions and mappings are listed in `gradle/targets.json`. Adding a new target means adding an entry there and a version adapter — command and suggestion features only need to be implemented once in `libs/`.
