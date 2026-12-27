package dev.xhyrom.brigo.relay;

/**
 * Thrown when a relay payload has an invalid or unsupported header, or a
 * malformed body. Callers must fall back to local handling instead of
 * desynchronizing with the peer.
 */
public class ProtocolException extends Exception {
    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
