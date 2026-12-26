package dev.xhyrom.brigo.command.argument;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;

import java.util.Set;

public final class BlockArgumentType extends ResourceRegistryArgumentType {
    private static final BlockArgumentType INSTANCE = new BlockArgumentType();

    private BlockArgumentType() {
    }

    public static BlockArgumentType block() {
        return INSTANCE;
    }

    @Override
    protected Set<ResourceLocation> getRegistryKeys() {
        return Block.REGISTRY.getKeys();
    }
}
