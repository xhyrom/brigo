package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.SoundHandlerExtras;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundRegistry;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Mixin(SoundHandler.class)
public abstract class SoundHandlerMixin implements SoundHandlerExtras {
    @Shadow @Final private SoundRegistry sndRegistry;

    @Override
    public Collection<String> brigo$soundNames() {
        try {
            Set<ResourceLocation> keys = this.sndRegistry.getKeys();
            if (keys == null) return Collections.emptyList();

            List<String> names = new ArrayList<>(keys.size());
            for (ResourceLocation key : keys) {
                if (key != null) names.add(key.toString());
            }
            return names;
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }
}
