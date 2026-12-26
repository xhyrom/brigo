# Brigo multi-version support design

## Intent and why

Brigo currently ships only for Minecraft 1.12.2 (Forge, Legacy Fabric and
Ornithe). Issue #6 asks for 1.11.x support, and we want to cover the legacy
era down to 1.7.10. Maintaining one branch per Minecraft version would make
features and fixes drift apart, so all supported targets must live in this
repository on one branch and share one feature implementation.

The user wants all three current loaders on every target version:

- Forge
- Legacy Fabric (`fabric`)
- Ornithe (`ornithe`)

Target Minecraft versions are the last release of each legacy minor line:

| Minecraft | Forge | Legacy Fabric | Ornithe |
| --- | --- | --- | --- |
| 1.7.10 | yes | yes | yes |
| 1.8.9 | yes | yes | yes |
| 1.9.4 | yes | yes | yes |
| 1.10.2 | yes | yes | yes |
| 1.11.2 | yes | yes | yes |
| 1.12.2 | yes | yes | yes |

Adjacent patch coverage is not promised until it is verified; the target
matrix above is the compatibility contract of this work.

## Goals

- Support Brigadier-style command suggestions, syntax highlighting and the
  existing chat UX on all 18 loader/version targets above.
- Keep all feature/suggestion/command-definition logic in shared libraries so
  a behavior is implemented once, not per version or loader.
- Preserve all 1.12.2 features and behavior while moving them into the new
  structure.
- Keep server-side Brigo tree sync, permission filtering, local fallback trees
  and server-authoritative suggestions working on every target.
- Keep config (`config/brigo.properties`), command definitions and the custom
  tree payload available on every target, with graceful degradation when a
  command or game feature does not exist in that Minecraft version.
- Keep the repository buildable from one branch with one `./gradlew build`,
  producing one artifact per target.

## Non-goals

- Java Edition versions outside 1.7.10–1.12.2 (including snapshots, Bedrock,
  or 1.13+).
- A single universal jar that runs on multiple Minecraft versions. Minecraft
  internals and loader APIs changed too much across 1.7.10–1.12.2.
- Backporting 1.13+ command syntax (such as `/execute as/at/run`, block states
  or resource tags) to versions whose server does not support it.
- Rewriting Brigadier or implementing a full server command parser: Brigo
  still forwards command execution and server-only tab completion to Minecraft.
- Publishing separate repositories for every version or maintaining long-lived
  version branches.
- Backward wire compatibility with already-released Brigo 1.2.0 clients or
  servers; mixed peers fall back to local/vanilla behavior.
- Dedicated Thaumcraft/Baubles compatibility definitions outside 1.12.2.

## Constraints

- Different Minecraft versions have different loader entrypoints, packet
  classes, GUI/text-field internals, command handler APIs, registry APIs and
  server login/permission hooks. 1.7.10 additionally uses the old `cpw.mods.fml`
  loader API and lacks advancements/recipes and several later vanilla commands.
- The project already uses Unimined 1.4.2-SNAPSHOT. Unimined supports FG2-era
  Forge 1.7.10–1.12.2, Legacy Fabric and Ornithe; exact loader/mapping
  coordinates still need validating per target.
- All targets must compile to Java 8 bytecode and run on Java 8, matching the
  oldest supported Minecraft versions.
- Mixins must work on all loaders: Forge uses UniMixins, while Legacy Fabric
  and Ornithe use the Fabric mixin loader.
- Brigadier, Commodore and tinylog are shaded into the final mod jars today and
  should remain relocated/self-contained per artifact.

## Approaches considered

### 1. Pure shared libraries + thin version/loader targets (chosen)

Extract version-independent logic into named pure-Java Gradle libraries and
keep Minecraft-specific code in small per-version adapters with thin loader
modules.

Pros: feature code is genuinely shared, targets compile independently, failures
are isolated to one version/loader, tests run on plain JVM, and adding another
version is mostly a new adapter + build target. Cons: requires an upfront
refactor of the current `common` module (which currently mixes 1.12.2 APIs into
almost every package) and more Gradle modules.

### 2. Single multi-environment Unimined project

Use one project with shared base sources and per-version overlay source sets.

Pros: fewer Gradle projects. Cons: Unimined 1.4.2 is configured around one
Minecraft environment per project; version/loader compile differences leak
across source sets, build configuration becomes fragile and every target build
is coupled to all others. Rejected.

### 3. Separate branches or repositories per version group

Pros: each target is independent. Cons: duplicates features and fixes, which
the user explicitly wants to avoid and which caused the request for this
redesign. Rejected.

## Architecture

### Shared libraries

Three pure-Java libraries with rybar-style lowercase names contain no
`net.minecraft.*`, loader or mixin imports:

- **`glyph`** — command language core:
  - Brigadier/Commodore command definitions, version-scoped definition catalog,
    argument types, argument type IDs/serializers, command tree conversion and
    suggestion providers/ordering/error formatting.
  - Pure `SuggestionDataProvider` contract for player names, scoreboard data,
    recipes, advancements, gamerules, registries, entity names, command names
    and targeted block coordinates. Values are plain Java types/DTOs, not
    Minecraft classes.
  - Config model and `brigo.properties` loader taking a supplied path.
- **`relay`** — wire/protocol core:
  - Version-independent command-tree payload codec using a small buffer
    abstraction (`ByteSink`/`ByteSource`) instead of `PacketBuffer`.
  - Custom payload channel/protocol version, server tab-completion request queue
    ordering and tree decode/fallback conversion.
- **`lattice`** — Minecraft-facing contracts and shared runtime:
  - `BrigoRuntime` lifecycle/orchestration, adapter interfaces for client and
    server bridges, loader/platform service contracts, suggestion UI state
    (filtering, selection, scroll, ghost preview, usage/error lines), and shared
    rendering-neutral formatting tokens.
  - Version/loader targets implement these contracts and render with their
    Minecraft GUI classes; they do not duplicate suggestion logic.

`glyph` depends on no internal modules; `relay` depends on `glyph`; `lattice`
depends on `glyph` and `relay`. Targets shade all three libraries plus
Brigadier, Commodore and tinylog, with existing relocation rules.

### Target modules and source sharing

Each Minecraft version gets one version-adapter source tree shared by all three
loaders, plus thin loader-specific modules. A target module:

1. Applies Unimined with its Minecraft version, mappings and loader.
2. Includes the shared version-adapter sources for that Minecraft version.
3. Includes tiny loader-specific sources/resources (entrypoint, platform
   `Agnos` implementation, `fabric.mod.json`/`mcmod.info`, mixin manifest).
4. Depends on `:libs:lattice` (and transitively `glyph`/`relay`).
5. Produces `brigo_<loader>-<modVersion>+<minecraftVersion>.jar`.

A root Gradle version-matrix table (Minecraft version, Forge version, Legacy
Fabric loader version, Ornithe/OSL versions, MCP mapping coordinates, artifact
suffix, Modrinth/CurseForge game versions) drives all target projects so adding
a target is data, not 18 copy-pasted build scripts. Loader modules for the same
Minecraft version share adapter/mixin code by default; entrypoint/platform
wiring is loader-specific. If a target's loader mappings or mixin runtime (for
example Forge 1.7.10 with UniMixins versus the Fabric mixin loader) require
extra loader-specific adapter or mixin sources, those may live in that loader
module rather than forcing a mapping-transform layer or duplicating the shared
tree.

### Version adapters

Each `versions/<mcVersion>` adapter implements the `lattice` bridges:

- **Client bridge:** custom payload receive/send, tab-complete packet
  request/response, initial server command list retrieval (using a hook that
  exists in that Minecraft version instead of `SPacketEntityStatus` where
  necessary), and GUI/text-field mixins for chat input, keyboard/mouse
  handling, cursor/ghost-text rendering, syntax colors, usage hints and
  suggestion list rendering.
- **Server bridge:** register a Brigo command tree node when Minecraft's
  command handler registers an `ICommand`, permission predicate, alias
  redirects, resend on login/permission change, guard offline/null players, and
  send the `relay` payload to players. Command definitions are matched by
  command name/literal rather than hardcoded 1.12.2 class names.
- **Suggestion data provider:** player names, scoreboard objectives/teams/display
  slots, recipes and advancements (only where the game has them), gamerules,
  targeted block position (ray trace), entity/block/item/effect/enchantment/
  sound/particle registry IDs, and version-appropriate selector options.
- **Command definitions:** `glyph` contains a canonical definition catalog with
  explicit Minecraft version scopes/overrides. Definitions whose syntax did not
  change are shared; changed or version-only commands (for example
  advancements/recipes on 1.12+, worldborder/title/stats availability, command
  class moves, selector/option syntax) have scoped variants. A command with no
  matching definition keeps the existing generic greedy `ASK_SERVER` fallback,
  so missing definitions never break a command. Existing 1.12.2 Baubles and
  Thaumcraft compatibility definitions remain scoped to 1.12.2; other versions
  ship vanilla definitions plus generic server fallback for modded commands,
  with scoped mod definitions addable later without changing the catalog model.
- **Protocol:** all versions use `brigo:commands` with the new versioned
  `relay` payload format. Payloads carry an explicit protocol version/header;
  old unversioned payloads and incompatible/mixed Brigo versions are rejected
  by the command-tree decoder and fall back to local/client-side suggestions
  and vanilla handling instead of desynchronizing. Wire compatibility with
  already-released 1.2.0 peers is intentionally not preserved. Server-only
  suggestion requests/responses adapt per version but preserve FIFO ordering
  in `relay`.

### Compatibility between client and server

Brigo's client-only mode must keep working on vanilla servers of every target
version, using the client adapter's local definitions and server tab completion.
When Brigo is installed on both sides for the same Minecraft version, the
server sends its permission-filtered tree and the client uses it; the same
versioned tree payload format is shared across all targets. Mixing different
Minecraft versions on one connection is not supported by Minecraft itself;
mixing Brigo versions with an incompatible protocol falls back gracefully.

### Publishing and releases

- One shared `mod_version` and changelog; artifacts are versioned per target:
  `brigo_<loader>-<modVersion>+<mcVersion>.jar`.
- Modrinth publishes all 18 targets (each declaring its own Minecraft version
  and loader); CurseForge publishes the 6 Forge targets, matching the current
  platform coverage.
- GitHub releases attach all target jars. Existing 1.12.x release artifacts
  remain valid; new releases use exact target versions.

## Verification

- Pure JVM unit tests for `glyph`, `relay` and `lattice`: all bundled command
  definitions parse per version, argument serialization, tree payload roundtrip
  and protocol rejection, suggestion ordering/error state, config defaults and
  overrides, server fallback conversion.
- `./gradlew build` compiles and packages every one of the 18 targets (Java 8).
- Runtime smoke tests for each Minecraft version and loader where the dev
  runtime launches: load the mod, open chat, verify local suggestions, Tab apply,
  command execution, syntax highlighting and config loading; on at least one
  Forge target and one Fabric/Ornithe target also verify server-side tree sync,
  permission filtering and offline-player safety.
- Release dry run via Gradle `viewLatestChangelog`/publish configuration checks
  so publishing knows every target's Minecraft versions.

## Implementation phases (for the plan)

1. Validate Unimined loader/mapping coordinates and a minimal compile for all
   six Minecraft versions × three loaders; record working coordinates and any
   version-specific quirks.
2. Create `libs/glyph`, `libs/relay`, `libs/lattice` and extract the existing
   pure logic from `common`, preserving 1.12.2 behavior.
3. Convert the existing 1.12.2 Forge/Legacy Fabric/Ornithe targets to the new
   libraries and version-adapter structure; keep existing tests/behavior green.
4. Add version adapters and version-scoped command definitions for 1.11.2,
   1.10.2, 1.9.4, 1.8.9 and 1.7.10 across all three loaders.
5. Update CI/build scripts, publishing configuration, docs/changelog and run the
   verification matrix.

## Open items left to the builder

- Exact Forge/MCP/Legacy Fabric/Ornithe coordinates per target and whether any
  target needs a mapping transform or mixin workaround.
- Exact source directory and Gradle module naming under the chosen layout.
- The per-version vanilla command inventory and which definition files need
  scoped overrides.
- Concrete mixin target names/APIs for each Minecraft version (chat screen, text
  field, network handler, command handler, login/permission hooks).
- Which runtime smoke tests can run headlessly in the available environment
  versus needing manual client/server checks.
