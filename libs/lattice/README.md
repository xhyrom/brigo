<h1 align="center">
  <img src="../../.github/lattice.png" alt="lattice thumbnail" width="300">
</h1>

**Lattice** is Brigo's shared client/server runtime and suggestion state. It connects `glyph` command trees and `relay` packets to thin Minecraft and loader adapters.

It owns the per-connection runtime, adapter contracts and pure suggestion popup logic — filtering, selection, scrolling, ghost preview, usage hints and parsing errors. Version adapters only supply mixins, game data lookups and rendering through the `ClientBackend` and `SuggestionUiAdapter` contracts.
