package dev.xhyrom.brigo.relay;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * FIFO queue pairing server tab-completion requests with their responses.
 *
 * <p>Each {@link #request} enqueues a pending request and immediately asks the
 * caller (via {@code sendPacket}) to transmit the request packet; responses
 * arriving later are drained in request order by {@link #complete}, so a
 * response can never be matched to the wrong request.</p>
 *
 * <p>If sending throws, the just-enqueued entry is drained and the returned
 * future completes with an empty result, so a later response can never pair
 * with a request that never reached the server.</p>
 */
public final class TabCompleteQueue {
    private static final TaggedLogger LOGGER = Logger.tag("brigo");

    private final Deque<PendingRequest> pendingRequests = new ArrayDeque<>();

    /**
     * Requests server suggestions for {@code command}. The command is handed to
     * {@code sendPacket} to transmit; the returned future completes when the
     * matching response is drained from the queue.
     *
     * <p>A {@code sendPacket} that throws never leaves a pending entry behind:
     * the entry is removed and the returned future completes empty, keeping the
     * FIFO pairing intact for later requests.</p>
     */
    public CompletableFuture<Suggestions> request(String command, Consumer<String> sendPacket) {
        if (sendPacket == null) {
            // Nowhere to send the request; mirror the empty local suggestion result.
            return Suggestions.empty();
        }

        String normalized = command == null ? "" : command;

        PendingRequest request = new PendingRequest(normalized);
        synchronized (this.pendingRequests) {
            this.pendingRequests.addLast(request);
        }

        try {
            sendPacket.accept(normalized);
        } catch (Exception e) {
            // The request never reached the server. Drain the just-enqueued
            // entry so the next response cannot pair with it, and resolve the
            // caller's future with an empty result instead of leaving it
            // pending forever. If a response already drained this entry, the
            // removal and the empty completion are both no-ops.
            synchronized (this.pendingRequests) {
                this.pendingRequests.remove(request);
            }
            request.complete(new String[0]);
            LOGGER.warn(e, "Failed to send tab-complete request for {}", normalized);
        }

        return request.future;
    }

    /**
     * Clears every pending request, completing its future with an empty
     * result. Used when the owning connection is replaced so responses from a
     * new connection can never pair with requests sent on the old one.
     */
    public void clear() {
        List<PendingRequest> drained;
        synchronized (this.pendingRequests) {
            if (this.pendingRequests.isEmpty()) return;
            drained = new ArrayList<>(this.pendingRequests);
            this.pendingRequests.clear();
        }

        for (PendingRequest request : drained) {
            request.complete(new String[0]);
        }
    }

    /**
     * Completes the oldest pending request with the server's matches. Extra
     * responses arriving without a pending request are ignored.
     */
    public void complete(String[] matches) {
        PendingRequest request;
        synchronized (this.pendingRequests) {
            request = this.pendingRequests.pollFirst();
        }

        if (request == null) return;

        request.complete(matches);
    }

    private static final class PendingRequest {
        private final String command;
        private final CompletableFuture<Suggestions> future = new CompletableFuture<>();

        private PendingRequest(String command) {
            this.command = command;
        }

        private void complete(String[] matches) {
            if (this.future.isDone()) return;

            // The server matched the word currently being typed: everything
            // after the last space (the command may start with a "/" and may
            // end with a space, meaning an empty word).
            int lastWordStart = this.command.lastIndexOf(' ') + 1;
            StringRange range = StringRange.between(lastWordStart, this.command.length());

            List<Suggestion> suggestions = new ArrayList<>();
            if (matches != null) {
                for (String match : matches) {
                    if (match == null || match.isEmpty()) continue;
                    suggestions.add(new Suggestion(range, match));
                }
            }

            this.future.complete(new Suggestions(range, suggestions));
        }
    }
}
