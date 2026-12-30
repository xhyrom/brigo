package dev.xhyrom.brigo.core;

import cpw.mods.fml.relauncher.RelaunchClassLoader;
import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.LaunchClassLoader;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.URL;
import java.util.Collections;
import java.util.List;

/**
 * Delegates Mixin's LaunchWrapper class-loader operations to Forge 1.5.2's
 * {@link RelaunchClassLoader} so Mixin transforms the classes FML actually
 * loads.
 */
public class ForgeLaunchClassLoader extends LaunchClassLoader {
    private final RelaunchClassLoader delegate;

    public ForgeLaunchClassLoader(RelaunchClassLoader delegate) {
        super(new URL[0]);
        this.delegate = delegate;

        try {
            shareField(delegate, "cachedClasses");
            shareField(delegate, "invalidClasses");
        } catch (Exception e) {
            throw new IllegalStateException("Unable to bridge Forge 1.5.2 class loader state", e);
        }
    }

    private void shareField(RelaunchClassLoader source, String name) throws Exception {
        Field sourceField = RelaunchClassLoader.class.getDeclaredField(name);
        sourceField.setAccessible(true);
        Object value = sourceField.get(source);

        Field targetField = LaunchClassLoader.class.getDeclaredField(name);
        targetField.setAccessible(true);
        targetField.set(this, value);
    }

    @Override
    public Class<?> findClass(String name) throws ClassNotFoundException {
        return delegate.findClass(name);
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        Class<?> type = delegate.loadClass(name);
        if (resolve) {
            resolveClass(type);
        }
        return type;
    }

    @Override
    public byte[] getClassBytes(String name) throws IOException {
        return delegate.getClassBytes(name);
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        InputStream stream = delegate.getResourceAsStream(name);
        return stream != null ? stream : super.getResourceAsStream(name);
    }

    @Override
    public URL getResource(String name) {
        URL url = delegate.getResource(name);
        return url != null ? url : super.getResource(name);
    }

    @Override
    public List<URL> getSources() {
        return delegate.getSources();
    }

    @Override
    public List<IClassTransformer> getTransformers() {
        return Collections.emptyList();
    }

    @Override
    public void registerTransformer(String className) {
        // Mixin's Proxy is registered through the coremod transformer list instead.
    }
}
