<h1 align="center">
  <img src="../../.github/plume.png" alt="plume thumbnail" width="300">
</h1>

**Plume** is Brigo's compile-time adapter for Ornithe's OSL Commands API. It reads OSL's server and client command dispatchers directly and converts their suggestions into Brigadier-free data for `lattice`.

It is compiled against OSL and unrelocated Brigadier, then merged into Ornithe mod jars after Brigadier relocation, so it can call OSL directly without reflection. Ornithe targets only load it when the `osl-commands` mod is present.
