/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import app.l2nx.engine.core.loop.Loop;
import java.util.function.Consumer;

public final class Audience {
    private Audience() {}

    /**
     * The one way to emit an event to many. Whoever it cannot be sent to costs only itself: the others get it, and what the caller
     * does goes on.
     *
     * @param receivers hands the port of every receiver to the consumer it is given
     */
    public static void emit(ViewEvent event, Consumer<Consumer<ClientPort>> receivers) {
        try (Broadcast broadcast = new Broadcast(event)) {
            receivers.accept(port -> {
                try {
                    port.emitShared(broadcast);
                } catch (RuntimeException | StackOverflowError | LinkageError e) {
                    if (!survives(event, "to " + port, e)) {
                        throw e;
                    }
                }
            });
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            if (!survives(event, "to its receivers", e)) {
                throw e;
            }
        }
    }

    /** Only a loop counts and logs a failure: elsewhere it goes on to the caller. */
    private static boolean survives(ViewEvent event, String whom, Throwable failure) {
        final Loop loop = Loop.current();
        if (loop == null) {
            return false;
        }
        final String kind = event.getClass().getName();
        loop.survived(kind, "Sending " + kind + " " + whom + " failed", failure);
        return true;
    }
}
