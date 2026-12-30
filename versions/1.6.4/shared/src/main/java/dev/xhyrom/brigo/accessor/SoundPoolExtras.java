package dev.xhyrom.brigo.accessor;

import java.util.Collection;

/**
 * Exposes the registered sound names from the 1.6.4 sound pool, whose map
 * field is private and has no public key listing.
 */
public interface SoundPoolExtras {
    Collection<String> brigo$soundNames();
}
