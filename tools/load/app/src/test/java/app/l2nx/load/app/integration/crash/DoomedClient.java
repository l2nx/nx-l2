/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Comes as far as the list of its characters, and may delete the first one there. */
final class DoomedClient extends GameClient {
    private static final int DELETE_CHARACTER = 0x0D;
    private static final Duration LIST_TIMEOUT = Duration.ofSeconds(60);

    private final CompletableFuture<Void> listed = new CompletableFuture<>();

    DoomedClient(EventLoop loop, String account) {
        super(loop, account, account, null, 0);
    }

    void showList(P267Protocol protocol) throws Exception {
        enter(protocol);
        CompletableFuture.anyOf(listed, stopped()).get(LIST_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        if (!listed.isDone()) {
            throw new IllegalStateException(account() + " got no list of its characters");
        }
    }

    void deleteTheFirst() {
        write(out -> out.writeByte(DELETE_CHARACTER).writeIntLE(0));
    }

    @Override
    public void stateChanged(LoadBotState state) {
        if (state == LoadBotState.CHARACTER_SELECT) {
            listed.complete(null);
        } else {
            super.stateChanged(state);
        }
    }
}
