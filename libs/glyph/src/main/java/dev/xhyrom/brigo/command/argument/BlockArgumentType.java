package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;

public final class BlockArgumentType extends ResourceRegistryArgumentType {
    private static final BlockArgumentType INSTANCE = new BlockArgumentType();

    private BlockArgumentType() {
    }

    public static BlockArgumentType block() {
        return INSTANCE;
    }

    @Override
    protected RegistryKind getRegistryKind() {
        return RegistryKind.BLOCK;
    }
}
