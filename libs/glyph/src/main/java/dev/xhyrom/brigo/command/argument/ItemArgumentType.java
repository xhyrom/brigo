package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;

public final class ItemArgumentType extends ResourceRegistryArgumentType {
    private static final ItemArgumentType INSTANCE = new ItemArgumentType();

    private ItemArgumentType() {
    }

    public static ItemArgumentType item() {
        return INSTANCE;
    }

    @Override
    protected RegistryKind getRegistryKind() {
        return RegistryKind.ITEM;
    }
}
