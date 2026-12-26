package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;

public final class EntityNameArgumentType extends ResourceRegistryArgumentType {
    private static final EntityNameArgumentType INSTANCE = new EntityNameArgumentType();

    private EntityNameArgumentType() {
    }

    public static EntityNameArgumentType entityName() {
        return INSTANCE;
    }

    @Override
    protected RegistryKind getRegistryKind() {
        return RegistryKind.ENTITY;
    }
}
