package dev.xhyrom.brigo.command.argument;

import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;

import java.util.Set;

public final class EntityNameArgumentType extends ResourceRegistryArgumentType {
    private static final EntityNameArgumentType INSTANCE = new EntityNameArgumentType();

    private EntityNameArgumentType() {
    }

    public static EntityNameArgumentType entityName() {
        return INSTANCE;
    }

    @Override
    protected Set<ResourceLocation> getRegistryKeys() {
        return EntityList.getEntityNameList();
    }
}
