package dev.xhyrom.brigo.accessor;

import java.util.Collection;

/**
 * Exposes the registered sound event names from the 1.7.10 client sound
 * handler, whose registry field is private and has no public key listing.
 */
public interface SoundHandlerExtras {
    Collection<String> brigo$soundNames();
}
