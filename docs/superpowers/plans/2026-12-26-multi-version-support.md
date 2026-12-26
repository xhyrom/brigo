# Multi-version Support Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship Brigo for Minecraft 1.7.10, 1.8.9, 1.9.4, 1.10.2, 1.11.2 and 1.12.2 on Forge, Legacy Fabric and Ornithe from one branch, with all command/suggestion features implemented once in shared pure-Java libraries.

**Architecture:** Extract version-independent behavior into three pure-Java Gradle libraries — `glyph` (command language/suggestions/config), `relay` (wire payload codec and tab-complete queue), `lattice` (adapter contracts, runtime orchestration and suggestion UI state). Add one shared adapter/mixin tree per Minecraft version, compiled into thin loader modules for Forge, Legacy Fabric and Ornithe. No `net.minecraft`, loader or mixin imports are allowed in `glyph`, `relay` or `lattice`.

**Tech Stack:** Java 8, Gradle Kotlin DSL, Unimined 1.4.2-SNAPSHOT, Brigadier 1.0.18, Commodore File 1.0, tinylog 2.7.0, Mixin / UniMixins, JUnit 5.10.2, Forge 1.7.10–1.12.2, Legacy Fabric, Ornithe/OSL.

**Spec:** `docs/superpowers/specs/2026-12-26-multi-version-support-design.md`

## Global Constraints

- Target matrix: Minecraft `1.7.10`, `1.8.9`, `1.9.4`, `1.10.2`, `1.11.2`, `1.12.2` × loaders `forge`, `fabric` (Legacy Fabric), `ornithe` = 18 artifacts.
- All targets compile to Java 8 (`sourceCompatibility = 1.8`, `targetCompatibility = 1.8`, toolchain Java 8).
- `libs/glyph`, `libs/relay`, `libs/lattice` must have zero `net.minecraft.*`, `net.minecraftforge.*`, `cpw.mods.*`, `net.fabricmc.*` or mixin imports.
- No backward wire compatibility with Brigo 1.2.0: all targets use a new versioned `relay` payload; incompatible/old payloads are rejected and fall back to local/vanilla behavior.
- Existing 1.12.2 gameplay behavior and command coverage must remain intact after migration.
- Baubles/Thaumcraft definitions are 1.12.2-only; other versions use vanilla definitions plus generic server fallback for modded commands.
- One shared adapter/mixin tree per Minecraft version by default; loader modules may contain extra loader-specific sources only when mappings/mixin runtime require it.
- All commits use Conventional Commits; work stays on `feat/multi-version-support`.
- Build test commands below use the Gradle wrapper; never invoke a bare `gradle`.

## Review Focus

- **Old/mixed Brigo payloads:** a 1.2.0 client/server or malformed payload must be rejected without desynchronizing suggestions; decoder throws a handled protocol error and client/vanilla fallback continues.
- **Version-inappropriate commands:** selecting a definition for a command absent from that Minecraft version (or a removed/changed command) must not throw; fallback generic `ASK_SERVER` remains usable.
- **Loader/mapping mismatch on 1.7.10/1.8.9:** Forge + UniMixins and Fabric/Ornithe use different loader/mixin wiring; a target must compile and package its own manifest/refmap with the same shared version adapter logic.
- **Null/absent game data:** missing world/player/scoreboard/advancements/recipes/display slots on older versions must return empty suggestions, never NPE; offline-player permission sync guard stays active.
- **Trailing whitespace and suggestion state:** `/worldborder set ` and other trailing-space inputs show usage hints instead of spurious errors, and mouse/keyboard/scroll state behaves identically on every target.

---

## File Structure

```
gradle/targets.json                                  # 18-target matrix (versions/loaders/mappings)
settings.gradle.kts                                  # includes libs + targets, exposes matrix via gradle.ext
build.gradle.kts                                     # shared lib/target configuration and publishing
libs/glyph/
  build.gradle.kts
  src/main/java/dev/xhyrom/brigo/glyph/              # pure contracts/DTOs
  src/main/java/dev/xhyrom/brigo/command/            # definitions/argument types/tree conversion
  src/main/java/dev/xhyrom/brigo/compat/             # definition catalog/mod compat
  src/main/java/dev/xhyrom/brigo/config/             # BrigoConfig
  src/main/java/dev/xhyrom/brigo/glyph/io/           # BinaryBuffer
  src/main/resources/assets/brigo/commands/          # version-scoped command definitions
  src/test/java/dev/xhyrom/brigo/                    # JUnit tests
libs/relay/
  build.gradle.kts
  src/main/java/dev/xhyrom/brigo/relay/              # CommandTreeCodec, TabCompleteQueue, protocol types
  src/test/java/dev/xhyrom/brigo/relay/
libs/lattice/
  build.gradle.kts
  src/main/java/dev/xhyrom/brigo/lattice/            # Platform/ClientBackend/Server contracts, runtime
  src/main/java/dev/xhyrom/brigo/lattice/ui/         # SuggestionSession, SuggestionUiAdapter
  src/test/java/dev/xhyrom/brigo/lattice/
versions/<mc>/shared/src/main/java/                  # version adapter + mixins (one per MC version)
versions/<mc>/shared/src/main/resources/
versions/<mc>/forge/src/main/{java,resources}/       # Forge entrypoint/platform/mcmod.info
versions/<mc>/fabric/src/main/{java,resources}/      # Legacy Fabric entrypoint/platform/fabric.mod.json
versions/<mc>/ornithe/src/main/{java,resources}/     # Ornithe entrypoint/platform/fabric.mod.json
```

Target project paths are `:targets:<mc>-<loader>` with project directory `versions/<mc>/<loader>`; source dirs include `versions/<mc>/shared/src/main/{java,resources}` plus loader dirs. `libs/glyph`, `libs/relay`, `libs/lattice` are included from `settings.gradle.kts` as `:libs:glyph`, etc. Temporary old modules `common`, `fabric`, `forge`, `ornithe` stay only until Task 5 then are deleted.

---

### Task 1: Validate the 18-target build matrix

**Files:**
- Create: `gradle/targets.json`
- Modify: `settings.gradle.kts`, `build.gradle.kts`
- Create: `versions/<mc>/shared/src/main/java/dev/xhyrom/brigo/version/VersionMarker.java` for all six versions
- Create: `versions/<mc>/<loader>/src/main/resources/brigo-target.properties` for all 18 targets
- Test: Gradle target builds for all 18 targets

**Interfaces:**
- `gradle/targets.json` entries expose fields: `minecraft`, `loader`, `forge`, `fabricLoader`, `osl`, `mcp`, `unimixins`.
- Settings exposes the parsed matrix as `gradle.ext.get("brigoTargets")`.
- `VersionMarker.MINECRAFT_VERSION` and `LOADER_ID` are temporary probe constants removed in Task 12.

- [ ] **Step 1: Create the target matrix** with exact values:

  - Forge: `1.7.10` → `10.13.4.1614`; `1.8.9` → `11.15.1.2318`; `1.9.4` → `12.17.0.2051`; `1.10.2` → `12.18.3.2511`; `1.11.2` → `13.20.1.2588`; `1.12.2` → `14.23.5.2859`.
  - MCP stable: `1.7.10` → `12-1.7.10`; `1.8.9` → `22-1.8.9`; `1.9.4` → `26-1.9.4`; `1.10.2` → `29-1.10.2`; `1.11.2` → `32-1.11`; `1.12.2` → `39-1.12`.
  - Fabric loader: `0.16.14` for all Legacy Fabric targets.
  - Ornithe: fabric loader `0.16.14`, OSL `0.16.3` for all Ornithe targets.
  - Forge UniMixins coordinate: `com.github.LegacyModdingMC.UniMixins:unimixins-all-1.7.10:0.1.20` for all Forge targets.

- [ ] **Step 2: Wire Gradle target projects.**
  In `settings.gradle.kts`, include `:libs:glyph`, `:libs:relay`, `:libs:lattice`, and each target as `:targets:<mc>-<loader>` with `projectDir = file("versions/<mc>/<loader>")`; keep old modules included for now. In root `build.gradle.kts`, apply Unimined per target with the matrix values, include shared/version source dirs, configure mappings `searge()` + `mcp("stable", mcpVersion)`, Java 8, repositories, shadow exclusions (`META-INF/versions/**`, `module-info.class`), and artifact name `brigo_<loader>-<modVersion>+<mc>`.

- [ ] **Step 3: Add probe sources/resources** for all six versions and 18 targets.

- [ ] **Step 4: Verify every target compiles and remaps.**

  Command:
  ```bash
  for mc in 1.7.10 1.8.9 1.9.4 1.10.2 1.11.2 1.12.2; do
    for loader in forge fabric ornithe; do
      ./gradlew :targets:$mc-$loader:build || exit 1
    done
  done
  ```
  Expected: all 18 builds `BUILD SUCCESSFUL`. If an upstream loader/mapping coordinate fails resolution, replace that matrix entry with the working upstream version and update `gradle/targets.json`; never leave a target disabled.

- [ ] **Step 5: Commit.**

  ```bash
  git add settings.gradle.kts build.gradle.kts gradle/targets.json versions
  git commit -m "build: scaffold multi-version target matrix"
  ```

---

### Task 2: Extract `glyph` command and suggestion core

**Files:**
- Create: `libs/glyph/build.gradle.kts`
- Create: `libs/glyph/src/main/java/dev/xhyrom/brigo/glyph/BlockCoordinates.java`
- Create: `libs/glyph/src/main/java/dev/xhyrom/brigo/glyph/RegistryKind.java`
- Create: `libs/glyph/src/main/java/dev/xhyrom/brigo/glyph/SuggestionDataProvider.java`
- Create: `libs/glyph/src/main/java/dev/xhyrom/brigo/glyph/io/BinaryBuffer.java`
- Create: `libs/glyph/src/main/java/dev/xhyrom/brigo/compat/VersionedDefinitions.java`
- Move/refactor: `common/src/main/java/dev/xhyrom/brigo/command/argument/*` and `serialization/*` into `libs/glyph/src/main/java/...`
- Move/refactor: `common/src/main/java/dev/xhyrom/brigo/compat/*` and `config/BrigoConfig.java` into `libs/glyph/src/main/java/...`
- Move: `common/src/main/resources/assets/brigo/commands/**` into `libs/glyph/src/main/resources/assets/brigo/commands/**`
- Create tests: `libs/glyph/src/test/java/dev/xhyrom/brigo/CommandDefinitionsTest.java`, `ArgumentSuggestionTest.java`, `CommandTreeConverterTest.java`, `BrigoConfigTest.java`

**Interfaces:**
- `SuggestionDataProvider` methods (exact names): `Collection<String> getPlayerNames()`, `getScoreboardObjectives()`, `getScoreboardTeams()`, `getRecipes()`, `getAdvancements()`, `getCommandNames()`, `getGameRules()`, `getRegistryValues(RegistryKind kind)`, `getScoreboardDisplaySlots()`, `getScoreCriteria()`, `getStatTypes()`, `getSoundCategories()`, `getTeamOptionValues(String option)`; `boolean isBooleanGameRule(String rule)`; `BlockCoordinates getTargetedBlock()`.
- `BlockCoordinates` has public final `int x, y, z` constructor `(int x, int y, int z)`.
- `RegistryKind` enum: `ITEM`, `BLOCK`, `EFFECT`, `ENCHANTMENT`, `SOUND`, `ENTITY`, `PARTICLE`.
- `BinaryBuffer` methods: `int readVarInt()`, `void writeVarInt(int)`, `int readByte()`, `void writeByte(int)`, `String readString(int max)`, `void writeString(String)`, `int[] readVarIntArray()`, `void writeVarIntArray(int[])`, `int readableBytes()`, `int readUnsignedByte()`, `int readInt()`, `void writeInt(int)`, `byte[] readBytes(int len)`, `void writeBytes(byte[] bytes)`.
- `ISuggestionProvider` (pure) extends `SuggestionDataProvider` and has `CompletableFuture<Suggestions> getSuggestionsFromServer(CommandContext<ISuggestionProvider>, SuggestionsBuilder)` + `getSuggestionsFromServer()`.
- `VersionedDefinitions.load(String minecraftVersion, Predicate<String> modLoaded)` returns a catalog selected for that version; `getCompatCommand(String commandLiteral)` and `getCompatCommandForClass(String className)` return client/server definition nodes; `getCommandNames()` returns the available definition literals. `CompatRegistry.init(...)` remains a thin facade over the loaded `VersionedDefinitions`.
- `BrigoConfig.load(Path file)` and existing getters stay unchanged.

- [ ] **Step 1: Create `libs/glyph` Gradle module** with Brigadier/Commodore/tinylog API dependencies, `compileOnly`+`testImplementation` Guava, JUnit Jupiter 5.10.2, Java 8 toolchain, `useJUnitPlatform()`.

- [ ] **Step 2: Move and purify the command core.** Replace `net.minecraft.util.ResourceLocation` with `String` IDs, replace static Minecraft registry/scoreboard/player lookups in argument types with `SuggestionDataProvider`, change `CommandTreeConverter` to generic `<S>` using `S source` and pure Brigadier nodes, and remove Minecraft references from `ArgumentTypes`, serializers and `BrigoConfig`. Keep all existing argument type IDs and suggestion semantics.

- [ ] **Step 3: Make `CompatRegistry` version-aware by literal name.** Keep a baseline 1.12.2 definition catalog and class-name compatibility for Baubles/Thaumcraft; vanilla definitions resolve by literal name and a version scope. Keep the generic greedy `ASK_SERVER` fallback for unknown commands.

- [ ] **Step 4: Add tests**:
  - `CommandDefinitionsTest` parses all 67 bundled `.commodore` files with Brigadier + Brigo parsers; expected `parsed=67, failed=0`.
  - `ArgumentSuggestionTest` uses a fake `SuggestionDataProvider` to assert command names, gamerules, registry IDs, item slots, selector options/values, coordinate target and `~`, team option values, objective server fallback, and that empty/absent provider data returns empty suggestions without exceptions.
  - `CommandTreeConverterTest` asserts redirects, aliases, permission filtering, unknown argument type downgrade and local suggestions survive conversion.
  - `BrigoConfigTest` asserts default file creation, overrides, color parsing (`#RRGGBB`, `0xAARRGGBB`, decimal) and line-limit clamping.

- [ ] **Step 5: Run `./gradlew :libs:glyph:test`; expect all tests pass.**

- [ ] **Step 6: Commit.**

  ```bash
  git add libs/glyph
  git commit -m "refactor(glyph): extract pure command and suggestion core"
  ```

---

### Task 3: Extract `relay` protocol and server-request queue

**Files:**
- Create: `libs/relay/build.gradle.kts`
- Create: `libs/relay/src/main/java/dev/xhyrom/brigo/relay/CommandTreeCodec.java`
- Create: `libs/relay/src/main/java/dev/xhyrom/brigo/relay/ProtocolException.java`
- Create: `libs/relay/src/main/java/dev/xhyrom/brigo/relay/TabCompleteQueue.java`
- Create: `libs/relay/src/main/java/dev/xhyrom/brigo/relay/PayloadChannel.java`
- Create tests: `libs/relay/src/test/java/dev/xhyrom/brigo/relay/CommandTreeCodecTest.java`, `TabCompleteQueueTest.java`
- Delete/replace: `common/src/main/java/dev/xhyrom/brigo/client/network/CommandsPacket.java` when 1.12.2 targets migrate

**Interfaces:**
- `PayloadChannel.COMMANDS = "brigo:commands"`; payload header = 4-byte magic `0x4252474F` (`BRGO`) + 1-byte protocol version `1`.
- `CommandTreeCodec.encode(RootCommandNode<ISuggestionProvider>) : byte[]`; `CommandTreeCodec.decode(byte[] bytes) : RootCommandNode<ISuggestionProvider> throws ProtocolException`.
- `TabCompleteQueue.request(String command, Consumer<String> sendPacket) : CompletableFuture<Suggestions>` and `complete(String[] matches) : void`; preserves FIFO order and computes suggestion range from last space.

- [ ] **Step 1: Create `libs/relay` module** depending on `api(project(":libs:glyph"))`, JUnit 5, Java 8.

- [ ] **Step 2: Implement `CommandTreeCodec`** using `BinaryBuffer`; reject missing/old headers and invalid entry counts; keep node semantics (unknown argument type downgrades to greedy string with server suggestions, redirects resolved, custom suggestion IDs as strings).

- [ ] **Step 3: Implement `TabCompleteQueue`** and tests: request/complete order, pending future cleanup, range calculation with `/` prefix and trailing spaces.

- [ ] **Step 4: Tests:**
  - `CommandTreeCodecTest` round-trips literal/argument/redirect/unknown-type trees; asserts old unheadered payload throws `ProtocolException`; asserts truncated payload throws `ProtocolException`.
  - `TabCompleteQueueTest` verifies FIFO completion and empty/null matches.

- [ ] **Step 5: Run `./gradlew :libs:relay:test`; expect pass.**

- [ ] **Step 6: Commit.**

  ```bash
  git add libs/relay
  git commit -m "refactor(relay): extract versioned command tree protocol"
  ```

---

### Task 4: Create `lattice` runtime and pure suggestion UI state

**Files:**
- Create: `libs/lattice/build.gradle.kts`
- Create: `libs/lattice/src/main/java/dev/xhyrom/brigo/lattice/Platform.java`
- Create: `libs/lattice/src/main/java/dev/xhyrom/brigo/lattice/ClientBackend.java`
- Create: `libs/lattice/src/main/java/dev/xhyrom/brigo/lattice/BrigoRuntime.java`
- Create: `libs/lattice/src/main/java/dev/xhyrom/brigo/lattice/ui/SuggestionUiAdapter.java`
- Create: `libs/lattice/src/main/java/dev/xhyrom/brigo/lattice/ui/SuggestionSession.java`
- Create tests: `libs/lattice/src/test/java/dev/xhyrom/brigo/lattice/BrigoRuntimeTest.java`, `SuggestionSessionTest.java`

**Interfaces:**
- `Platform`: `String minecraftVersion()`, `String loaderId()`, `Path configDir()`, `boolean isModLoaded(String modId)`.
- `ClientBackend` extends `SuggestionDataProvider`: `CompletableFuture<Suggestions> requestTabComplete(String command)`, `void sendTabCompleteRequest(String command)`, `void sendForcedSuggestions()`.
- `BrigoRuntime`: `static void init(Platform platform, ClientBackend clientBackend)`; `static VersionedDefinitions definitions()`, `static BrigoConfig config()`, `static CommandDispatcher<ISuggestionProvider> dispatcher()`, `static ISuggestionProvider suggestions()`, `static void handlePayload(byte[] bytes)`, `static void handleTabComplete(String[] matches)`, `static void ensureFallbackCommands()`. `VersionedDefinitions` is the Task 2 catalog class.
- `SuggestionUiAdapter`: `String getText()`, `int getCursorPosition()`, `void setText(String)`, `void setCursorPosition(int)`, `void setSelectionPos(int)`, `int screenX(int position)`, `void setGhostSuggestion(String)`, `void setTextFormatter(BiFunction<String,Integer,String>)`, `int getScreenWidth()`, `int getScreenHeight()`, `int getStringWidth(String)`, `void drawRect(int x1,int y1,int x2,int y2,int color)`, `void drawString(String,int,int,int)`, `void drawHoveringText(String,int,int)`.
- `SuggestionSession`: `SuggestionSession(SuggestionUiAdapter ui, CommandSuggestionsConfig config)`; methods `allowSuggestions(boolean)`, `updateCommandInfo()`, `showSuggestions()`, `render(int mouseX,int mouseY)`, `handleKeyPress(int keyCode)`, `handleMouseScroll(double delta)`, `handleMouseClick(double mouseX,double mouseY,int button)`; nests `CommandSuggestionsConfig` with existing fields.

- [ ] **Step 1: Create `lattice` module** depending on `api(project(":libs:glyph"))`, `api(project(":libs:relay"))`, JUnit 5, Java 8.

- [ ] **Step 2: Port `CommandSuggestions` non-render logic** into `SuggestionSession`, replacing `GuiTextField`/`Minecraft`/`FontRenderer`/`Gui` calls with `SuggestionUiAdapter`; preserve trailing-whitespace error fix, usage hints, ghost preview, click-outside close, scroll-anywhere behavior, selection tracking and config values.

- [ ] **Step 3: Implement `BrigoRuntime`** with config load from `Platform.configDir().resolve("brigo.properties")`, definition catalog init for `Platform.minecraftVersion()`, client dispatcher/provider/fallback commands, payload decode via `CommandTreeCodec`, and `TabCompleteQueue`.

- [ ] **Step 4: Tests:**
  - `SuggestionSessionTest` covers trailing space `/worldborder set ` gives no parse error, usage hint, selection/scroll/mouse state, left-click-only apply.
  - `BrigoRuntimeTest` covers fallback command generation from server command names, payload decode failure leaves local dispatcher intact, config path initialization.

- [ ] **Step 5: Run `./gradlew :libs:lattice:test`; expect pass.**

- [ ] **Step 6: Commit.**

  ```bash
  git add libs/lattice
  git commit -m "refactor(lattice): add pure runtime and suggestion state"
  ```

---

### Task 5: Migrate 1.12.2 targets onto the new libraries

**Files:**
- Create: `versions/1.12.2/shared/src/main/java/dev/xhyrom/brigo/version/v1_12_2/ClientBridge.java`, `ServerBridge.java`, `SuggestionDataProviderImpl.java`, `GuiSuggestionUiAdapter.java`
- Move: mixins `versions/1.12.2/shared/src/main/java/dev/xhyrom/brigo/mixin/client/*` and `server/*` (adapted to `lattice`/`relay`)
- Create: `versions/1.12.2/forge/src/main/java/dev/xhyrom/brigo/BrigoClientForge.java`, `platform/ForgePlatform.java`, resources `mcmod.info`, `pack.mcmeta`
- Move/create: `versions/1.12.2/fabric/...` and `versions/1.12.2/ornithe/...` entrypoints/platform/resources
- Delete: old `common/`, `fabric/`, `forge/`, `ornithe/` modules and old root config for them
- Modify: `build.gradle.kts`, `settings.gradle.kts` (remove old includes; initial `publishMods` config for 1.12.2 targets)

**Interfaces:**
- `ClientBridge` implements `ClientBackend`; wraps `NetHandlerPlayClient`, packet requests, advancement/recipe/registry/scoreboard/raytrace lookups; sends `CommandTreeCodec.encode` payload via `SPacketCustomPayload` with `PayloadChannel.COMMANDS`.
- `ServerBridge` uses `VersionedDefinitions` + `CommandTreeConverter<S>` to build trees from `CommandHandler`'s `ICommand` instances by command name, applies permission predicates/aliases, sends payload to players and guards null/offline players.
- Mixins delegate to `BrigoRuntime`; GUI mixins create/forward `SuggestionSession` with `GuiSuggestionUiAdapter`.

- [ ] **Step 1: Add 1.12.2 shared adapter/mixins** using current `common` files as the behavior reference; remove all direct Minecraft imports from libs (only version adapter imports MC).

- [ ] **Step 2: Add 1.12.2 loader modules** with entrypoints/platform services and mixin manifests (`brigo.mixins.json`, `fabric.mod.json`, `mcmod.info`). Ensure target `shadowJar`/`remapJar` shade `lattice`, `glyph`, `relay`, Brigadier, Commodore, tinylog and relocate Brigadier/tinylog as before.

- [ ] **Step 3: Update `build.gradle.kts`** to configure target projects with library dependencies, source dirs, remap/shadow jars and temporary 1.12.2 publishing blocks; remove old `common/fabric/forge/ornithe` project includes after files are migrated.

- [ ] **Step 4: Verify**:
  ```bash
  ./gradlew :libs:glyph:test :libs:relay:test :libs:lattice:test \
    :targets:1.12.2-forge:build :targets:1.12.2-fabric:build :targets:1.12.2-ornithe:build
  ```
  Expected: tests pass, three jars produced, each jar contains `fabric.mod.json`/`mcmod.info`, `brigo.mixins.json`, command definitions and no `module-info.class`.

- [ ] **Step 5: Commit.**

  ```bash
  git add build.gradle.kts settings.gradle.kts versions/1.12.2 libs
  git commit -m "refactor(targets): migrate 1.12.2 targets to shared libraries"
  ```

---

### Task 6: Add Minecraft 1.11.2 adapters and version-scoped definitions

**Files:**
- Create: `versions/1.11.2/shared/src/main/java/...` version adapter, mixins, UI adapter
- Create/modify: `versions/1.11.2/{forge,fabric,ornithe}` entrypoints/resources
- Modify: `libs/glyph/src/main/resources/assets/brigo/commands/**` version scopes/overrides; `libs/glyph/src/test/java/.../VersionedDefinitionsTest.java`

**Interfaces:**
- Consumes Task 4 `ClientBackend`/`Platform`/`SuggestionSession` and Task 5 adapter patterns.
- Produces version-specific mappings and `VersionMarker` for `1.11.2`; definition selection returns 1.11.2-compatible definitions.

- [ ] **Step 1: Audit 1.11.2 vanilla commands** from the downloaded MC mappings/jar and record expected command names in `libs/glyph/src/test/resources/version-commands/1.11.2.txt`. Mark current definitions with `minVersion`/`maxVersion` or add overrides where syntax differs; remove `/advancement` and `/recipe` from 1.11.2 scope when absent.
- [ ] **Step 2: Implement 1.11.2 adapters/mixins** for command registration, login/permission sync, tab-complete packets, chat/text-field rendering, and data provider; reuse `lattice` state.
- [ ] **Step 3: Add loader entrypoints/resources** for Forge, Legacy Fabric and Ornithe 1.11.2.
- [ ] **Step 4: Verify**:
  ```bash
  ./gradlew :libs:glyph:test \
    :targets:1.11.2-forge:build :targets:1.11.2-fabric:build :targets:1.11.2-ornithe:build
  ```
  Expected: version definition test passes for 1.11.2; all three builds succeed.
- [ ] **Step 5: Commit: `feat(targets): add Minecraft 1.11.2 support`.**

---

### Task 7: Add Minecraft 1.10.2 adapters and version-scoped definitions

**Files:** `versions/1.10.2/**`, `libs/glyph/src/main/resources/assets/brigo/commands/**`, `libs/glyph/src/test/resources/version-commands/1.10.2.txt`, `VersionedDefinitionsTest`.

**Interfaces:** consumes Task 4 contracts and Task 6 definition scoping; produces 1.10.2 target adapters/resources.

- [ ] **Step 1: Audit 1.10.2 commands/APIs**, save expected command list, scope definitions and add overrides.
- [ ] **Step 2: Implement 1.10.2 shared adapter/mixins and loader entrypoints**.
- [ ] **Step 3: Verify**:
  ```bash
  ./gradlew :libs:glyph:test \
    :targets:1.10.2-forge:build :targets:1.10.2-fabric:build :targets:1.10.2-ornithe:build
  ```
- [ ] **Step 4: Commit: `feat(targets): add Minecraft 1.10.2 support`.**

---

### Task 8: Add Minecraft 1.9.4 adapters and version-scoped definitions

**Files:** `versions/1.9.4/**`, `libs/glyph/src/main/resources/assets/brigo/commands/**`, `libs/glyph/src/test/resources/version-commands/1.9.4.txt`, `VersionedDefinitionsTest`.

- [ ] **Step 1: Audit 1.9.4 commands/APIs**, save expected command list, scope definitions and add overrides.
- [ ] **Step 2: Implement 1.9.4 shared adapter/mixins and loader entrypoints**.
- [ ] **Step 3: Verify**:
  ```bash
  ./gradlew :libs:glyph:test \
    :targets:1.9.4-forge:build :targets:1.9.4-fabric:build :targets:1.9.4-ornithe:build
  ```
- [ ] **Step 4: Commit: `feat(targets): add Minecraft 1.9.4 support`.**

---

### Task 9: Add Minecraft 1.8.9 adapters and version-scoped definitions

**Files:** `versions/1.8.9/**`, `libs/glyph/src/main/resources/assets/brigo/commands/**`, `libs/glyph/src/test/resources/version-commands/1.8.9.txt`, `VersionedDefinitionsTest`.

- [ ] **Step 1: Audit 1.8.9 commands/APIs**, save expected command list, scope definitions and add overrides (including command package/class differences and scoreboard/selector options available in 1.8.9).
- [ ] **Step 2: Implement 1.8.9 shared adapter/mixins and loader entrypoints**.
- [ ] **Step 3: Verify**:
  ```bash
  ./gradlew :libs:glyph:test \
    :targets:1.8.9-forge:build :targets:1.8.9-fabric:build :targets:1.8.9-ornithe:build
  ```
- [ ] **Step 4: Commit: `feat(targets): add Minecraft 1.8.9 support`.**

---

### Task 10: Add Minecraft 1.7.10 adapters and version-scoped definitions

**Files:** `versions/1.7.10/**`, `libs/glyph/src/main/resources/assets/brigo/commands/**`, `libs/glyph/src/test/resources/version-commands/1.7.10.txt`, `VersionedDefinitionsTest`.

- [ ] **Step 1: Audit 1.7.10 commands/APIs**, save expected command list, scope definitions and add overrides; keep commands absent in 1.7.10 out of scope and keep generic server fallback working.
- [ ] **Step 2: Implement 1.7.10 shared adapter/mixins** using `cpw.mods.fml` Forge entrypoint, UniMixins/Fabric mixin wiring, version-specific GuiChat/GuiTextField/network handlers, and login/permission sync hooks.
- [ ] **Step 3: Add Forge, Legacy Fabric and Ornithe 1.7.10 loader entrypoints/resources**.
- [ ] **Step 4: Verify**:
  ```bash
  ./gradlew :libs:glyph:test \
    :targets:1.7.10-forge:build :targets:1.7.10-fabric:build :targets:1.7.10-ornithe:build
  ```
- [ ] **Step 5: Commit: `feat(targets): add Minecraft 1.7.10 support`.**

---

### Task 11: Update publishing, CI and documentation for the target matrix

**Files:**
- Modify: `build.gradle.kts`, `.github/workflows/build.yml`, `README.md`, `CHANGELOG.md`
- Create/modify: target publishing configuration in root build script / target config
- Test: Gradle build/task and artifact-name checks

**Interfaces:**
- Each target artifact is `brigo_<loader>-<modVersion>+<minecraft>.jar`.
- Modrinth publishes all 18 targets with exact Minecraft version + loader; CurseForge publishes 6 Forge targets with client/server environments.
- Changelog/readme list the supported matrix and multi-version branch/architecture.

- [ ] **Step 1: Refactor `publishMods`** to configure one publication per target (Modrinth all 18, CurseForge Forge 6) with target-specific version `modVersion+<minecraft>`, exact `minecraftVersions` entry, loader name (`forge`, `fabric`/`legacy-fabric`, `ornithe`), dependencies (`unimixins`, `legacy-fabric-api`, `osl`) and existing changelog extraction.
- [ ] **Step 2: Update GitHub build workflow** artifact glob to include all target jars and keep `./gradlew build` building all targets.
- [ ] **Step 3: Update README** with supported versions/loaders table and note the shared library architecture.
- [ ] **Step 4: Add changelog entry** for multi-version support (under next release section, without editing `mod_version`).
- [ ] **Step 5: Verify**:
  ```bash
  ./gradlew viewLatestChangelog
  ./gradlew :targets:1.7.10-forge:build :targets:1.8.9-forge:build :targets:1.9.4-forge:build \
    :targets:1.10.2-forge:build :targets:1.11.2-forge:build :targets:1.12.2-forge:build
  ```
  Expected: changelog printed, all Forge targets build; inspect `build/libs` and target build dirs for `brigo_<loader>-<modVersion>+<mc>.jar` names; `./gradlew tasks --all | grep publish` shows target publication tasks.

- [ ] **Step 6: Commit: `chore(build): publish and document multi-version targets`.**

---

### Task 12: Remove temporary scaffolding and run full verification

**Files:**
- Delete: temporary `VersionMarker.java` probe classes and `brigo-target.properties` marker files if unused
- Delete: any remaining old `common/`, `fabric/`, `forge/`, `ornithe/` directories/config
- Modify: `.gitignore` if needed for target build outputs
- Test: full lib test suite + all 18 target builds

**Interfaces:** none new; verifies the final tree against the design spec.

- [ ] **Step 1: Remove temporary probe files** and ensure every remaining file has a production purpose.
- [ ] **Step 2: Run full tests and all target builds**:
  ```bash
  ./gradlew :libs:glyph:test :libs:relay:test :libs:lattice:test
  for mc in 1.7.10 1.8.9 1.9.4 1.10.2 1.11.2 1.12.2; do
    for loader in forge fabric ornithe; do
      ./gradlew :targets:$mc-$loader:build || exit 1
    done
  done
  ```
  Expected: all lib tests pass and all 18 builds succeed.
- [ ] **Step 3: Verify artifact contents** for one jar per version/loader: expected manifest/mod metadata, `brigo.mixins.json`, version-scoped command definitions, no `module-info.class` or `META-INF/versions`.
- [ ] **Step 4: Runtime smoke** where the dev runtime launches: open chat and verify local suggestions, Tab apply, command execution, syntax highlighting and config on each Minecraft version; verify server-side tree sync/permission filtering on Forge and Fabric/Ornithe targets.
- [ ] **Step 5: Commit cleanup/final fixes and report any runtime smoke limitations.**

  ```bash
  git add -A
  git commit -m "chore: finalize multi-version support"
  ```

---

## Self-Review Notes

- Spec coverage: matrix, libraries, adapters, version-scoped definitions, protocol, publishing and phases each have a task.
- Review-focus failure modes are tested in `CommandTreeCodecTest`, `VersionedDefinitionsTest`/`ArgumentSuggestionTest`, target builds and `SuggestionSessionTest`.
- Interfaces are shared through `libs/glyph`, `libs/relay`, `libs/lattice`; later version tasks consume those contracts rather than redefining them.
