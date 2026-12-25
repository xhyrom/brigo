package dev.xhyrom.brigo.command.argument;

import com.google.common.collect.Lists;
import net.minecraft.util.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public abstract class ResourceRegistryArgumentType extends BrigoArgumentType {
    protected abstract Set<ResourceLocation> getRegistryKeys();

    @Override
    protected Collection<String> getCandidates(Object source) {
        try {
            Set<ResourceLocation> keys = getRegistryKeys();
            if (keys == null) return Collections.emptyList();

            List<String> names = Lists.newArrayListWithCapacity(keys.size());
            for (ResourceLocation key : keys) {
                if (key != null) names.add(key.toString());
            }
            return names;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
