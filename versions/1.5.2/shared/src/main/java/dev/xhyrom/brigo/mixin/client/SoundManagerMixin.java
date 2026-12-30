package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.SoundHandlerExtras;
import dev.xhyrom.brigo.accessor.SoundPoolExtras;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.audio.SoundPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Collection;
import java.util.Collections;

@Mixin(SoundManager.class)
public abstract class SoundManagerMixin implements SoundHandlerExtras {
    @Shadow public SoundPool soundPoolSounds;

    @Override
    public Collection<String> brigo$soundNames() {
        try {
            SoundPool pool = this.soundPoolSounds;
            if (pool instanceof SoundPoolExtras) {
                Collection<String> names = ((SoundPoolExtras) pool).brigo$soundNames();
                return names == null ? Collections.<String>emptyList() : names;
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }
}
