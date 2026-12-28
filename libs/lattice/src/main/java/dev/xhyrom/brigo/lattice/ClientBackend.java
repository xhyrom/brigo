package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

/**
 * Client-side bridge implemented by the version adapters: packet transport for
 * server tab completion plus the pure game-data lookups the local suggestion
 * argument types need.
 *
 * <p>Responses to every request sent through this backend are drained by
 * {@link BrigoRuntime#handleTabComplete(String[])} in request order.</p>
 */
public interface ClientBackend extends SuggestionDataProvider {
    /**
     * Sends the tab-complete request packet for {@code command} to the server.
     *
     * <p>Transport only: no response bookkeeping happens here; the runtime
     * pairs responses with requests through its FIFO queue.</p>
     */
    void sendTabCompleteRequest(String command);

    /**
     * Sends the request that makes the server report its full command list, so
     * local fallback commands can be built before any command tree payload has
     * arrived.
     *
     * <p>This must actually send a request whose response is drained through
     * {@link BrigoRuntime#handleTabComplete(String[])}: the runtime pairs that
     * response with the queued fallback request. Every target can serve this
     * with the bare {@code "/"} tab-complete packet, so adapters without a
     * version-specific hook should send exactly that (for example by calling
     * {@code sendTabCompleteRequest("/")}). Never leave this empty: a silent
     * no-op would leave the fallback request dangling at the head of the FIFO
     * queue, mis-pairing the next real response.</p>
     */
    void sendForcedSuggestions();

    /**
     * Requests server suggestions for {@code command}, returning a future that
     * completes when the matching response is drained.
     *
     * <p>The default implementation routes through {@link BrigoRuntime}'s
     * shared FIFO queue so responses stay paired with requests even when
     * several are in flight; adapters may override it.</p>
     */
    default CompletableFuture<Suggestions> requestTabComplete(String command) {
        return BrigoRuntime.requestTabComplete(command);
    }

    /**
     * Names of client-side commands registered through a loader API that
     * bypasses vanilla command registration, for example Ornithe's OSL client
     * commands or Forge's client command handler.
     */
    default Collection<String> getExternalCommandNames() {
        return Collections.emptyList();
    }

    /**
     * Requests suggestions from a loader-specific client command provider.
     * Returns {@code null} when the command is not handled locally and should
     * fall back to server tab completion.
     */
    default CompletableFuture<Suggestions> getExternalCommandSuggestions(String command) {
        return null;
    }
}
