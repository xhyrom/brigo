package dev.xhyrom.brigo.command.argument;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

import java.util.Set;

public final class SoundArgumentType extends ResourceRegistryArgumentType {
    private static final SoundArgumentType INSTANCE = new SoundArgumentType();

    private SoundArgumentType() {
    }

    public static SoundArgumentType sound() {
        return INSTANCE;
    }

    @Override
    protected Set<ResourceLocation> getRegistryKeys() {
        return SoundEvent.REGISTRY.getKeys();
    }
}
