package dev.xhyrom.brigo;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;

@Mod(modid = BrigoClient.MOD_ID, useMetadata = true)
public class BrigoClientForge {
    private boolean initialized;

    @Mod.Init
    public void init(FMLInitializationEvent event) {
        if (this.initialized) return;
        this.initialized = true;
        BrigoClient.init();
    }
}
