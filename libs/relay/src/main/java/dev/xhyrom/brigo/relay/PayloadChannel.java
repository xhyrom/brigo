package dev.xhyrom.brigo.relay;

/**
 * Custom payload channel identifiers shared by every Brigo version.
 */
public final class PayloadChannel {
    /**
     * Channel carrying the versioned client command tree payload.
     */
    public static final String COMMANDS = "brigo:commands";

    private PayloadChannel() {
    }
}
