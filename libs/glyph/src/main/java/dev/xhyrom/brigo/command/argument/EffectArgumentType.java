package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;

public final class EffectArgumentType extends ResourceRegistryArgumentType {
    private static final EffectArgumentType INSTANCE = new EffectArgumentType();

    private EffectArgumentType() {
    }

    public static EffectArgumentType effect() {
        return INSTANCE;
    }

    @Override
    protected RegistryKind getRegistryKind() {
        return RegistryKind.EFFECT;
    }
}
