package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.SoundPoolExtras;
import net.minecraft.client.audio.SoundPool;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Mixin(SoundPool.class)
public abstract class SoundPoolMixin implements SoundPoolExtras {
    @Shadow @Final private Map nameToSoundPoolEntriesMapping;

    @Override
    public Collection<String> brigo$soundNames() {
        try {
            if (this.nameToSoundPoolEntriesMapping == null) return Collections.emptyList();

            List<String> names = new ArrayList<>(this.nameToSoundPoolEntriesMapping.size());
            for (Object key : this.nameToSoundPoolEntriesMapping.keySet()) {
                if (key != null) names.add(key.toString());
            }
            return names;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }
}
