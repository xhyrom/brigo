package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;

public final class SoundArgumentType extends ResourceRegistryArgumentType {
    private static final SoundArgumentType INSTANCE = new SoundArgumentType();

    private SoundArgumentType() {
    }

    public static SoundArgumentType sound() {
        return INSTANCE;
    }

    @Override
    protected RegistryKind getRegistryKind() {
        return RegistryKind.SOUND;
    }
}
