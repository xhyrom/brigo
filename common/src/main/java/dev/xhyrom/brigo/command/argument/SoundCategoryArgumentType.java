package dev.xhyrom.brigo.command.argument;

import net.minecraft.util.SoundCategory;

import java.util.Collection;
import java.util.Collections;

public final class SoundCategoryArgumentType extends BrigoArgumentType {
    private static final SoundCategoryArgumentType INSTANCE = new SoundCategoryArgumentType();

    private SoundCategoryArgumentType() {
    }

    public static SoundCategoryArgumentType soundCategory() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        try {
            return SoundCategory.getSoundCategoryNames();
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
