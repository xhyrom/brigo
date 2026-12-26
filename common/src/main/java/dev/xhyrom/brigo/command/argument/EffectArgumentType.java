package dev.xhyrom.brigo.command.argument;

import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;

import java.util.Set;

public final class EffectArgumentType extends ResourceRegistryArgumentType {
    private static final EffectArgumentType INSTANCE = new EffectArgumentType();

    private EffectArgumentType() {
    }

    public static EffectArgumentType effect() {
        return INSTANCE;
    }

    @Override
    protected Set<ResourceLocation> getRegistryKeys() {
        return Potion.REGISTRY.getKeys();
    }
}
