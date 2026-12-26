package dev.xhyrom.brigo.command.argument;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.util.ResourceLocation;

import java.util.Set;

public final class EnchantmentArgumentType extends ResourceRegistryArgumentType {
    private static final EnchantmentArgumentType INSTANCE = new EnchantmentArgumentType();

    private EnchantmentArgumentType() {
    }

    public static EnchantmentArgumentType enchantment() {
        return INSTANCE;
    }

    @Override
    protected Set<ResourceLocation> getRegistryKeys() {
        return Enchantment.REGISTRY.getKeys();
    }
}
