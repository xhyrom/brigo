<h1 align="center">
  <img src="../../.github/relay.png" alt="relay thumbnail" width="300">
</h1>

**Relay** is Brigo's shared protocol layer. It encodes and decodes the versioned command-tree payload and tracks server-suggestion requests in a FIFO queue.

It builds on `glyph` and a small `BinaryBuffer` abstraction, so Minecraft packet classes stay in the version adapters. Payloads carry a protocol header; old or incompatible payloads are rejected and the client falls back to local suggestions.
