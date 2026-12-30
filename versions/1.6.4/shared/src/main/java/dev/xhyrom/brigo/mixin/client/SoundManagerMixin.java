package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.SoundHandlerExtras;
import dev.xhyrom.brigo.accessor.SoundPoolExtras;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.audio.SoundPool;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Collection;
import java.util.Collections;

@Mixin(SoundManager.class)
public abstract class SoundManagerMixin implements SoundHandlerExtras {
    @Shadow @Final private SoundPool soundPoolSounds;

    @Override
    public Collection<String> brigo$soundNames() {
        try {
            if (this.soundPoolSounds instanceof SoundPoolExtras) {
                Collection<String> names = ((SoundPoolExtras) this.soundPoolSounds).brigo$soundNames();
                return names == null ? Collections.<String>emptyList() : names;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }
}
