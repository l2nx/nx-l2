/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.protocol.game.p557.wire.CTutorialLinkHtml;
import app.l2nx.protocol.game.p557.wire.STutorialCloseHtml;
import app.l2nx.protocol.game.p557.wire.STutorialShowHtml;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** A 557 client with a new account and a new human fighter, for whom the server opens the tutorial. */
public final class TutorialClient extends P557Client {
    /** What {@link #answer} gives when the server closed the window. */
    public static final String CLOSED = "closed";

    private final BlockingQueue<String> answers = new LinkedBlockingQueue<>();

    public TutorialClient(EventLoop loop, String name) {
        super(loop, name, true);
    }

    /** @param link as the client sends it: what the page writes behind the word {@code link}, or {@code close} */
    public void click(String link) {
        write(CTutorialLinkHtml.builder().window(1).link(link).build()::write);
    }

    /** @return the next page of the window or {@link #CLOSED}, {@code null} when neither came in time */
    public String answer(Duration timeout) throws InterruptedException {
        final String answer = answers.poll(timeout.toMillis(), TimeUnit.MILLISECONDS);
        assertPlaying();
        return answer;
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        switch (opcode) {
            case STutorialShowHtml.OPCODE ->
                answers.add(STutorialShowHtml.read(body).html());
            case STutorialCloseHtml.OPCODE -> answers.add(CLOSED);
            default -> {}
        }
    }
}
