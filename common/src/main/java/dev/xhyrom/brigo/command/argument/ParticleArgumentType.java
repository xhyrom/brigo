package dev.xhyrom.brigo.command.argument;

import net.minecraft.util.EnumParticleTypes;

import java.util.Collection;
import java.util.Collections;

public final class ParticleArgumentType extends BrigoArgumentType {
    private static final ParticleArgumentType INSTANCE = new ParticleArgumentType();

    private ParticleArgumentType() {
    }

    public static ParticleArgumentType particle() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        try {
            return EnumParticleTypes.getParticleNames();
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
