package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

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
     * Sends the version-specific "report your full command list" request used
     * to build local fallback commands before any command tree payload has
     * arrived (a bare {@code "/"} tab completion in the vanilla protocol).
     *
     * <p>The server's response is drained like any other tab completion;
     * adapters without such a hook may leave this empty.</p>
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
}
