package dev.xhyrom.brigo.core;

import cpw.mods.fml.relauncher.FMLRelauncher;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import cpw.mods.fml.relauncher.RelaunchClassLoader;
import dev.xhyrom.brigo.core.common.launcher.FMLServerTweaker;
import dev.xhyrom.brigo.core.common.launcher.FMLTweaker;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Forge 1.5.2 coremod bootstrap. Forge 1.5.2 uses the pre-LaunchWrapper FML
 * reload class loader, so Brigo bridges Mixin's LaunchWrapper service onto it
 * and boots Mixin before Minecraft classes load.
 */
@SuppressWarnings("unused")
@IFMLLoadingPlugin.MCVersion("1.5.2")
@IFMLLoadingPlugin.TransformerExclusions({
        "dev.xhyrom.brigo.core.",
        "dev.xhyrom.brigo.mixin.",
        "org.spongepowered.asm.",
        "me.lucko.commodore.",
        "org.tinylog.",
        "org.apache.logging.log4j.",
        "com.google.gson.",
        "org.jetbrains.annotations."
})
public class BrigoForgeCore implements IFMLLoadingPlugin {
    public BrigoForgeCore() {
    }

    static {
        excludeBundledClassesFromFmlTransformers();
        preloadLegacyAsmBridgeClasses();
        setupLaunchWrapperBridge();
        initializeMixin();
    }

    @SuppressWarnings("unchecked")
    private static void preloadLegacyAsmBridgeClasses() {
        ClassLoader classLoader = BrigoForgeCore.class.getClassLoader();
        if (!(classLoader instanceof RelaunchClassLoader)) {
            return;
        }

        RelaunchClassLoader loader = (RelaunchClassLoader) classLoader;
        String[] names = {
                "cpw.mods.fml.common.asm.transformers.AccessTransformer",
                "cpw.mods.fml.common.asm.transformers.MarkerTransformer",
                "cpw.mods.fml.common.asm.transformers.SideTransformer",
                "cpw.mods.fml.common.asm.transformers.DeobfuscationTransformer",
                "cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper",
                "cpw.mods.fml.common.asm.transformers.deobf.FMLRemappingAdapter",
                "net.minecraftforge.transformers.EventTransformer"
        };

        try {
            Field cachedField = RelaunchClassLoader.class.getDeclaredField("cachedClasses");
            cachedField.setAccessible(true);
            Map<String, Class<?>> cached = (Map<String, Class<?>>) cachedField.get(loader);
            Method defineClass = ClassLoader.class.getDeclaredMethod(
                    "defineClass", String.class, byte[].class, int.class, int.class);
            defineClass.setAccessible(true);

            FMLTransformer bridge = new FMLTransformer();
            for (String name : names) {
                if (cached.containsKey(name)) {
                    continue;
                }
                byte[] raw = loader.getClassBytes(name);
                if (raw == null) {
                    continue;
                }
                byte[] transformed = bridge.transform(name, name, raw);
                Class<?> type = (Class<?>) defineClass.invoke(
                        loader, name, transformed, 0, transformed.length);
                cached.put(name, type);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Unable to preload FML deobf ASM bridge", e);
        }
    }

    private static void excludeBundledClassesFromFmlTransformers() {
        ClassLoader classLoader = BrigoForgeCore.class.getClassLoader();
        if (!(classLoader instanceof RelaunchClassLoader)) {
            return;
        }

        try {
            Method method = RelaunchClassLoader.class.getDeclaredMethod("addTransformerExclusion", String.class);
            method.setAccessible(true);
            method.invoke(classLoader, "dev.xhyrom.brigo.core.");
            method.invoke(classLoader, "org.spongepowered.asm.");
            method.invoke(classLoader, "dev.xhyrom.brigo.mixin.");
            method.invoke(classLoader, "me.lucko.commodore.");
            method.invoke(classLoader, "org.tinylog.");
            method.invoke(classLoader, "org.apache.logging.log4j.");
            method.invoke(classLoader, "com.google.gson.");
            method.invoke(classLoader, "org.jetbrains.annotations.");
        } catch (Throwable ignored) {
            // The @TransformerExclusions annotation still protects the coremod classes.
        }
    }

    private static void setupLaunchWrapperBridge() {
        ClassLoader loader = BrigoForgeCore.class.getClassLoader();
        if (!(loader instanceof RelaunchClassLoader)) {
            throw new IllegalStateException("Brigo Forge 1.5.2 must be loaded by FML's RelaunchClassLoader");
        }

        ClassLoader originalContext = Thread.currentThread().getContextClassLoader();
        Launch.classLoader = new ForgeLaunchClassLoader((RelaunchClassLoader) loader);
        Thread.currentThread().setContextClassLoader(originalContext);

        List<ITweaker> tweaks = new ArrayList<ITweaker>();
        if ("CLIENT".equals(FMLRelauncher.side())) {
            tweaks.add(new FMLTweaker());
        } else {
            tweaks.add(new FMLServerTweaker());
        }
        BrigoGlobalProperties.put("Tweaks", tweaks);
        BrigoGlobalProperties.put("TweakClasses", new ArrayList<String>());
    }

    private static void initializeMixin() {
        MixinBootstrap.init();
        Mixins.addConfiguration("brigo.mixins.json");

        // Mixin configs registered during PREINIT belong to the DEFAULT
        // environment, which Forge 1.5.2 never transitions to on its own.
        try {
            Method gotoPhase = MixinEnvironment.class.getDeclaredMethod(
                    "gotoPhase", MixinEnvironment.Phase.class);
            gotoPhase.setAccessible(true);
            gotoPhase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to enter Mixin DEFAULT phase", e);
        }
    }

    @Override
    public String[] getLibraryRequestClass() {
        return new String[0];
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[]{
                "dev.xhyrom.brigo.core.FMLTransformer",
                "dev.xhyrom.brigo.core.ForgeMixinTransformer"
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
