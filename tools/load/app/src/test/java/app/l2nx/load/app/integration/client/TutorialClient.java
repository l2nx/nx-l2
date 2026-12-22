/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.EnterWorld;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Login;
import app.l2nx.load.bot.intent.SelectCharacter;
import app.l2nx.load.bot.intent.SelectServer;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.observation.Observation;
import app.l2nx.load.protocol.ClientSession;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.load.protocol.c621.GameFrames;
import app.l2nx.load.protocol.p557.P557Protocol;
import app.l2nx.protocol.game.p557.wire.CTutorialLinkHtml;
import app.l2nx.protocol.game.p557.wire.STutorialCloseHtml;
import app.l2nx.protocol.game.p557.wire.STutorialShowHtml;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** A 557 client with a new account and a new human fighter, for whom the server opens the tutorial. */
public final class TutorialClient implements SessionListener, GameFrames, AutoCloseable {
    /** What {@link #answer} gives when the server closed the window. */
    public static final String CLOSED = "closed";

    private final String name;
    private final BlockingQueue<String> answers = new LinkedBlockingQueue<>();
    private final EventLoop loop;
    private volatile Consumer<Consumer<ByteBuf>> sender;
    private volatile Throwable failure;
    private ClientSession session;

    public TutorialClient(EventLoop loop, String name) {
        this.loop = loop;
        this.name = name;
    }

    /** {@code protocol} must fit the event loop of this client. */
    public void enter(P557Protocol protocol) {
        loop.execute(() -> session = protocol.open(loop, this, this));
    }

    /** @param link as the client sends it: what the page writes behind the word {@code link}, or {@code close} */
    public void click(String link) {
        sender.accept(CTutorialLinkHtml.builder().window(1).link(link).build()::write);
    }

    /** @return the next page of the window or {@link #CLOSED}, {@code null} when neither came in time */
    public String answer(Duration timeout) throws InterruptedException {
        final String answer = answers.poll(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (failure != null) {
            throw new IllegalStateException(name + " failed", failure);
        }
        return answer;
    }

    @Override
    public void close() {
        loop.execute(() -> session.close());
    }

    @Override
    public void opened(Consumer<Consumer<ByteBuf>> sender) {
        this.sender = sender;
    }

    @Override
    public void received(ByteBuf frame) {
        final ByteBuf body = frame.slice();
        switch (body.readUnsignedByte()) {
            case STutorialShowHtml.OPCODE ->
                answers.add(STutorialShowHtml.read(body).html());
            case STutorialCloseHtml.OPCODE -> answers.add(CLOSED);
            default -> {}
        }
    }

    @Override
    public void stateChanged(LoadBotState state) {
        switch (state) {
            case LOGIN_AUTH -> session.send(new Login(name, name));
            case SERVER_LIST -> session.send(new SelectServer());
            case CHARACTER_SELECT ->
                session.send(CreateCharacter.builder().name(name).build());
            case ENTERING -> session.send(new EnterWorld());
            case STOPPED -> failed(new IllegalStateException("disconnected"));
            default -> {}
        }
    }

    @Override
    public void acknowledged(IntentKind kind) {
        if (kind == IntentKind.CREATE_CHARACTER) {
            session.send(new SelectCharacter(0));
        }
    }

    @Override
    public void acknowledged(IntentKind kind, Object correlation) {}

    @Override
    public void observed(Observation observation) {}

    @Override
    public void rejected(IntentKind kind) {
        failed(new IllegalStateException("refused " + kind));
    }

    @Override
    public void failed(Throwable cause) {
        failure = cause;
    }
}
