package dev.xhyrom.brigo.core;

import cpw.mods.fml.relauncher.IClassTransformer;
import org.spongepowered.asm.mixin.transformer.Proxy;

/**
 * Adapts Mixin's LaunchWrapper transformer to Forge 1.5.2's FML transformer
 * interface.
 */
@SuppressWarnings("unused")
public class ForgeMixinTransformer implements IClassTransformer {
    private final Proxy proxy = new Proxy();

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        // Mixin transforms the raw class bytes before FML's deobfuscation
        // transformer, so both names must use the untransformed namespace.
        return proxy.transform(name, name, bytes);
    }
}
