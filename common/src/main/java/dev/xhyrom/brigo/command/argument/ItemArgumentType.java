package dev.xhyrom.brigo.command.argument;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;

import java.util.Set;

public final class ItemArgumentType extends ResourceRegistryArgumentType {
    private static final ItemArgumentType INSTANCE = new ItemArgumentType();

    private ItemArgumentType() {
    }

    public static ItemArgumentType item() {
        return INSTANCE;
    }

    @Override
    protected Set<ResourceLocation> getRegistryKeys() {
        return Item.REGISTRY.getKeys();
    }
}
