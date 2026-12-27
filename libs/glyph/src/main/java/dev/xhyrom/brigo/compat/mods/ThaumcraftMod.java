package dev.xhyrom.brigo.compat.mods;

import dev.xhyrom.brigo.compat.CompatMod;

import java.util.Collection;
import java.util.Collections;

public class ThaumcraftMod implements CompatMod {
    @Override
    public String identifier() {
        return "thaumcraft";
    }

    @Override
    public Collection<String> commands() {
        return Collections.singletonList("thaumcraft.common.lib.CommandThaumcraft");
    }
}
