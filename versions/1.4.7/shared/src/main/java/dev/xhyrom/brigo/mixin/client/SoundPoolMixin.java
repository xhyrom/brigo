package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.SoundPoolExtras;
import net.minecraft.client.audio.SoundPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;

@Mixin(SoundPool.class)
public abstract class SoundPoolMixin implements SoundPoolExtras {
    @Shadow private Map nameToSoundPoolEntriesMapping;

    @Override
    public Collection<String> brigo$soundNames() {
        try {
            if (this.nameToSoundPoolEntriesMapping == null) return Collections.emptyList();
            Collection<?> keys = this.nameToSoundPoolEntriesMapping.keySet();
            if (keys == null) return Collections.emptyList();

            ArrayList<String> names = new ArrayList<>(keys.size());
            for (Object key : keys) {
                if (key != null) names.add(key.toString());
            }
            return names;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }
}
