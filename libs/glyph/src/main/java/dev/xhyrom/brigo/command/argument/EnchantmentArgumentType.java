package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;

public final class EnchantmentArgumentType extends ResourceRegistryArgumentType {
    private static final EnchantmentArgumentType INSTANCE = new EnchantmentArgumentType();

    private EnchantmentArgumentType() {
    }

    public static EnchantmentArgumentType enchantment() {
        return INSTANCE;
    }

    @Override
    protected RegistryKind getRegistryKind() {
        return RegistryKind.ENCHANTMENT;
    }
}
