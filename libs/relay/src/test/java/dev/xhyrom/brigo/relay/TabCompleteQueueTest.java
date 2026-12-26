package dev.xhyrom.brigo.relay;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabCompleteQueueTest {
    @Test
    void sendsPacketsAndCompletesRequestsInFifoOrder() {
        TabCompleteQueue queue = new TabCompleteQueue();
        List<String> sent = new ArrayList<>();

        CompletableFuture<Suggestions> first = queue.request("/give ", sent::add);
        CompletableFuture<Suggestions> second = queue.request("/tp ", sent::add);

        assertEquals(Arrays.asList("/give ", "/tp "), sent);
        assertFalse(first.isDone());
        assertFalse(second.isDone());

        queue.complete(new String[]{"stone", "dirt"});

        assertTrue(first.isDone());
        assertFalse(second.isDone());
        assertEquals(StringRange.between(6, 6), first.join().getRange());
        assertEquals(Arrays.asList("stone", "dirt"), texts(first.join()));

        queue.complete(new String[]{"somewhere"});

        assertTrue(second.isDone());
        assertEquals(StringRange.between(4, 4), second.join().getRange());
        assertEquals(Collections.singletonList("somewhere"), texts(second.join()));
    }

    @Test
    void ignoresCompletionsWithoutPendingRequests() {
        TabCompleteQueue queue = new TabCompleteQueue();

        queue.complete(new String[]{"stone"});

        // Draining the queue leaves room for later requests again.
        CompletableFuture<Suggestions> later = queue.request("/next ", ignored -> {
        });
        queue.complete(new String[]{"value"});

        assertTrue(later.isDone());
        assertEquals(Collections.singletonList("value"), texts(later.join()));
    }

    @Test
    void nullMatchesCompleteWithEmptySuggestions() {
        TabCompleteQueue queue = new TabCompleteQueue();
        CompletableFuture<Suggestions> future = queue.request("/help ", ignored -> {
        });

        queue.complete(null);

        assertTrue(future.isDone());
        assertTrue(future.join().getList().isEmpty());
        assertEquals(StringRange.between(6, 6), future.join().getRange());
    }

    @Test
    void skipsNullAndEmptyMatches() {
        TabCompleteQueue queue = new TabCompleteQueue();
        CompletableFuture<Suggestions> future = queue.request("/give st", ignored -> {
        });

        queue.complete(new String[]{null, "", "stone", "stick"});

        assertEquals(Arrays.asList("stone", "stick"), texts(future.join()));
        // "/give st": the matched word starts after the last space.
        assertEquals(StringRange.between(6, 8), future.join().getRange());
    }

    @Test
    void rangeCoversWordAfterLastSpaceForTrailingSpaces() {
        TabCompleteQueue queue = new TabCompleteQueue();
        CompletableFuture<Suggestions> future = queue.request("/worldborder set ", ignored -> {
        });

        queue.complete(new String[]{"10", "20"});

        assertEquals(StringRange.between(17, 17), future.join().getRange());
        assertEquals(Arrays.asList("10", "20"), texts(future.join()));
    }

    @Test
    void nullSendPacketFallsBackToEmptySuggestionsWithoutQueueing() {
        TabCompleteQueue queue = new TabCompleteQueue();

        CompletableFuture<Suggestions> fallback = queue.request("/give ", null);

        assertTrue(fallback.isDone());
        assertTrue(fallback.join().getList().isEmpty());

        // The unsent request never entered the queue: the next response belongs
        // to the first real request, not the abandoned one.
        CompletableFuture<Suggestions> real = queue.request("/tp ", ignored -> {
        });
        queue.complete(new String[]{"somewhere"});

        assertTrue(real.isDone());
        assertEquals(Collections.singletonList("somewhere"), texts(real.join()));
    }

    @Test
    void nullCommandIsTreatedAsEmptyString() {
        TabCompleteQueue queue = new TabCompleteQueue();
        List<String> sent = new ArrayList<>();

        CompletableFuture<Suggestions> future = queue.request(null, sent::add);

        assertEquals(Collections.singletonList(""), sent);
        queue.complete(new String[]{"a"});

        assertEquals(StringRange.between(0, 0), future.join().getRange());
        assertEquals(Collections.singletonList("a"), texts(future.join()));
    }

    @Test
    void throwingSenderDrainsTheEntryAndKeepsTheQueueUsable() {
        TabCompleteQueue queue = new TabCompleteQueue();

        CompletableFuture<Suggestions> failed = queue.request("/fail ", command -> {
            throw new IllegalStateException("connection gone");
        });

        // The failed request resolves empty instead of dangling at the head.
        assertTrue(failed.isDone());
        assertTrue(failed.join().getList().isEmpty());

        // The next response must pair with the next real request, never with
        // the drained one.
        List<String> sent = new ArrayList<>();
        CompletableFuture<Suggestions> real = queue.request("/give ", sent::add);

        assertEquals(Collections.singletonList("/give "), sent);
        assertFalse(real.isDone());

        queue.complete(new String[]{"diamond"});

        assertTrue(real.isDone());
        assertEquals(StringRange.between(6, 6), real.join().getRange());
        assertEquals(Collections.singletonList("diamond"), texts(real.join()));
    }

    @Test
    void responseRacingAFailedSendStillCompletesTheRequest() {
        TabCompleteQueue queue = new TabCompleteQueue();

        // The sender "fails" after the response was already drained: the real
        // response must win and the failure cleanup must not overwrite it.
        CompletableFuture<Suggestions> future = queue.request("/give ", command -> {
            queue.complete(new String[]{"diamond"});
            throw new IllegalStateException("send failed after write");
        });

        assertTrue(future.isDone());
        assertEquals(Collections.singletonList("diamond"), texts(future.join()));

        // The queue stayed consistent: the next request pairs with the next response.
        CompletableFuture<Suggestions> next = queue.request("/tp ", ignored -> {
        });
        queue.complete(new String[]{"somewhere"});
        assertEquals(Collections.singletonList("somewhere"), texts(next.join()));
    }

    @Test
    void clearCompletesPendingRequestsAndKeepsQueueUsable() {
        TabCompleteQueue queue = new TabCompleteQueue();

        CompletableFuture<Suggestions> first = queue.request("/give ", ignored -> {
        });
        CompletableFuture<Suggestions> second = queue.request("/tp ", ignored -> {
        });

        queue.clear();

        assertTrue(first.isDone());
        assertTrue(second.isDone());
        assertTrue(first.join().getList().isEmpty());
        assertTrue(second.join().getList().isEmpty());

        // A response arriving after the reset must not pay out a cleared request.
        queue.complete(new String[]{"stale"});

        CompletableFuture<Suggestions> fresh = queue.request("/help ", ignored -> {
        });
        assertFalse(fresh.isDone());
        queue.complete(new String[]{"list"});
        assertEquals(Collections.singletonList("list"), texts(fresh.join()));
    }

    private static List<String> texts(Suggestions suggestions) {
        List<String> result = new ArrayList<>();
        for (Suggestion suggestion : suggestions.getList()) {
            result.add(suggestion.getText());
        }
        return result;
    }
}
