# Changelog

## 1.3.1

- Fixed commands registered through Ornithe's OSL Commands API not being discovered or suggested on Ornithe targets; server and client commands now appear in completion, with permission filtering and local argument suggestions
- Fixed Forge client commands registered through `ClientCommandHandler` not being discovered or suggested on Forge targets
- Server command definitions now take precedence over same-name client commands for parsing, syntax highlighting, completion and suggestion routing
- Added `plume`, a compile-time OSL Commands adapter merged into Ornithe jars
- Legacy Fabric targets are unchanged and stay on 1.3.0

## 1.3.0

- Added multi-version support for Minecraft 1.7.10, 1.8.9, 1.9.4, 1.10.2, 1.11.2 and 1.12.2 on Forge, Legacy Fabric and Ornithe (18 targets)
- Split shared command definitions, protocol and runtime logic into reusable `glyph`, `relay` and `lattice` libraries with per-version adapters and loader-specific entrypoints
- Added a shared target matrix producing `brigo_<loader>-<version>+<minecraft>.jar` artifacts for every target
- Updated publishing to release each target to Modrinth with its exact Minecraft version and loader metadata, and Forge targets to CurseForge with client/server environment flags
- Updated CI to upload all built target jars

## 1.2.0

- Added complete command definitions for all vanilla Minecraft 1.12.2 commands with typed argument suggestions and syntax highlighting
- Added client-side fallback command trees for vanilla servers without Brigo installed, plus server command tree sync with permission filtering and live Tab refresh
- Added local suggestions for command names, players and entity selectors, items, blocks, entities, effects, enchantments, sounds, particles, scoreboard objectives/teams/operations/slots, recipes, advancements, gamerules, item slots and command modes
- Added context-aware suggestions for targeted block coordinates and `~`, gamerule booleans, scoreboard team option values and block/entity `replaceitem` slots
- Scoreboard objective suggestions now query the server so newly created objectives appear before they are displayed
- Added configurable client settings in `config/brigo.properties` for enabling Brigo, auto-opening suggestions, line limit, anchor position, fill color, ghost preview, usage hints and server suggestion requests
- Improved suggestion UI with click-outside dismissal, scrolling anywhere, visible selection tracking and left-click-only selection
- Fixed command tree handling for unknown and custom argument types, offline player list updates and Forge's Java 9+ module descriptor compatibility
- Fixed `/stats`, `/scoreboard`, `/advancement`, `/teleport` and trailing-whitespace command parsing and suggestion issues

## 1.1.1

- Fixed history scrolling to skip commands when no suggestions are shown

## 1.1.0

- Added mod compatibility system with predefined command definitions for Minecraft, Baubles, and Thaumcraft
- Added support for additional Brigadier argument types (bool, float, double, integer, long)
- Improved command registration to support aliases and redirects
- Fixed mouse scroll handling in chat interface to properly cancel events when suggestions are scrolled
- Fixed text field rendering to use correct offset for syntax highlighting

## 1.0.1

- Fixed root command resolution and node dependencies during command tree parsing.
