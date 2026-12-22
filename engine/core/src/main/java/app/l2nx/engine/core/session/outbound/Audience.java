/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import java.util.function.Consumer;

public final class Audience {
    private Audience() {}

    /**
     * The one way to emit an event to many.
     *
     * @param receivers hands the port of every receiver to the consumer it is given
     */
    public static void emit(ViewEvent event, Consumer<Consumer<ClientPort>> receivers) {
        try (Broadcast broadcast = new Broadcast(event)) {
            receivers.accept(port -> port.emitShared(broadcast));
        }
    }
}
