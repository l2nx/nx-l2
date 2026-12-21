/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.gslink;

import io.grpc.Status;
import io.grpc.SynchronizationContext;
import io.grpc.stub.CallStreamObserver;
import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;

/**
 * A {@link StreamObserver} is not thread-safe, so every call runs in a {@link SynchronizationContext}. Nothing is sent
 * after the stream ended. gRPC buffers what the peer does not read without bound, so a peer that stops reading for
 * {@link #MAX_BACKLOG} messages gets its stream ended with {@code UNAVAILABLE}, a transient end, and reconnects.
 */
@Slf4j
public final class GsLinkStreamWriter<T> {
    // Above the largest burst a reading peer sees: one message per online account, e.g. every logout at shutdown.
    static final int MAX_BACKLOG = 65_536;

    private final CallStreamObserver<T> stream;
    private final Runnable overflowed;
    private final SynchronizationContext context =
            new SynchronizationContext((thread, error) -> log.warn("A GS-link send failed.", error));

    // Read and written only inside the context.
    private boolean ended;
    private int backlog;

    /** For a client stream: gRPC reports the cancelled call to the stream's own response observer. */
    public GsLinkStreamWriter(StreamObserver<T> stream) {
        this(stream, () -> {});
    }

    /**
     * Call during the call's start ({@code connect} or {@code beforeStart}): gRPC takes an on-ready handler only then.
     *
     * @param overflowed runs once after the stream is ended for a non-reading peer; a service ends its link here, as
     *     gRPC reports nothing for a call it closed itself
     */
    public GsLinkStreamWriter(StreamObserver<T> stream, Runnable overflowed) {
        this.stream = (CallStreamObserver<T>) stream;
        this.overflowed = overflowed;
        this.stream.setOnReadyHandler(() -> context.execute(() -> backlog = 0));
    }

    public void send(T message) {
        context.execute(() -> {
            if (ended) {
                return;
            }
            if (!stream.isReady() && (++backlog > MAX_BACKLOG)) {
                overflow();
                return;
            }
            stream.onNext(message);
        });
    }

    public void complete() {
        context.execute(() -> {
            if (!ended) {
                ended = true;
                stream.onCompleted();
            }
        });
    }

    public void fail(Status status) {
        context.execute(() -> {
            if (!ended) {
                ended = true;
                stream.onError(status.asRuntimeException());
            }
        });
    }

    /** The peer ended the stream: drops every later send instead of writing to a closed call. */
    public void abandon() {
        context.execute(() -> ended = true);
    }

    private void overflow() {
        ended = true;
        log.warn("The GS-link peer stopped reading: {} messages wait, ending the stream.", MAX_BACKLOG);
        stream.onError(Status.UNAVAILABLE
                .withDescription("The peer stopped reading: " + MAX_BACKLOG + " messages wait.")
                .asRuntimeException());
        overflowed.run();
    }
}
