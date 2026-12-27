<h1 align="center">
  <img src="../../.github/glyph.png" alt="glyph thumbnail" width="300">
</h1>

**Glyph** is Brigo's shared command core. It contains the command definitions, argument types and serializers, suggestion logic and configuration model used by every Minecraft version.

It has no Minecraft, mod-loader or user-interface dependencies. Version adapters pass game data in through the `SuggestionDataProvider` contract, keeping vanilla command syntax and autocomplete behavior in one place across all supported versions.
