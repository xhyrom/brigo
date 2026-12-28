# ornithe

Compile-time adapter for [Ornithe Standard Libraries' Commands API](https://github.com/OrnitheMC/ornithe-standard-libraries).

The Ornithe mod jars merge this module after Brigadier relocation, so it can call OSL directly while exchanging only Brigadier-free DTOs with the shared libraries. Ornithe targets gate it on the `osl-commands` mod being loaded.
