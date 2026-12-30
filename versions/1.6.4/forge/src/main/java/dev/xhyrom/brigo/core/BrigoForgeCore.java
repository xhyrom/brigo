package dev.xhyrom.brigo.core;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.Mixins;

import java.util.Map;

/**
 * Forge 1.6.4 coremod bootstrap. 1.6.4 cannot use UniMixins (1.7.10+ only),
 * so Forge 1.6.4 bundles Mixin 0.7.11 and boots it from this coremod. FML's
 * 1.6.4 ASM 4.1 transformers must also skip the mod's Java 8 non-mixin code.
 */
@SuppressWarnings("unused")
@IFMLLoadingPlugin.TransformerExclusions({
        "dev.xhyrom.brigo.core",
        "dev.xhyrom.brigo.accessor",
        "dev.xhyrom.brigo.command",
        "dev.xhyrom.brigo.compat",
        "dev.xhyrom.brigo.config",
        "dev.xhyrom.brigo.glyph",
        "dev.xhyrom.brigo.lattice",
        "dev.xhyrom.brigo.platform",
        "dev.xhyrom.brigo.relay",
        "dev.xhyrom.brigo.util",
        "dev.xhyrom.brigo.version",
        "dev.xhyrom.brigo.BrigoClient",
        "dev.xhyrom.brigo.BrigoClientForge",
        "dev.xhyrom.brigo.shadow",
        "me.lucko.commodore",
        "org.tinylog",
        "org.apache.logging.log4j",
        "org.jetbrains.annotations"
})
@IFMLLoadingPlugin.SortingIndex(Integer.MIN_VALUE + 2)
public class BrigoForgeCore implements IFMLLoadingPlugin {
    public BrigoForgeCore() {}

    static {
        MixinBootstrap.init();
        Mixins.addConfiguration("brigo.mixins.json");
    }

    @Override
    public String[] getLibraryRequestClass() {
        return new String[0];
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[]{
                "dev.xhyrom.brigo.core.MethodParametersStripper",
                "dev.xhyrom.brigo.core.FMLTransformer"
        };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }
}
