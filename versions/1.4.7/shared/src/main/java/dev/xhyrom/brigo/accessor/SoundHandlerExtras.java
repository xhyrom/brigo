package dev.xhyrom.brigo.accessor;

import java.util.Collection;

/**
 * Exposes the registered sound event names from the 1.4.7 client sound
 * manager, whose sound pools are backed by private maps.
 */
public interface SoundHandlerExtras {
    Collection<String> brigo$soundNames();
}
