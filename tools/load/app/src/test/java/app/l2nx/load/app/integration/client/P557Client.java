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
import app.l2nx.protocol.game.p557.clientpackets.CLogout;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.function.Consumer;

/** One player of protocol 557, with an account and a character of the same name. */
public abstract class P557Client implements SessionListener, GameFrames, AutoCloseable {
    private final String name;
    private final boolean newcomer;
    private final EventLoop loop;
    private volatile Consumer<Consumer<ByteBuf>> sender;
    private volatile Throwable failure;
    private volatile boolean left;
    private volatile boolean waits;
    private volatile boolean inTheLobby;
    private ClientSession session;

    /** @param newcomer whether the character is created first */
    P557Client(EventLoop loop, String name, boolean newcomer) {
        this.loop = loop;
        this.name = name;
        this.newcomer = newcomer;
    }

    /** {@code protocol} must fit the event loop of this client. */
    public final void enter(P557Protocol protocol) {
        loop.execute(() -> session = protocol.open(loop, this, this));
    }

    /** As {@link #enter}, up to the list of its characters: it goes on with {@link #goOn}. */
    public final void enterTheLobby(P557Protocol protocol) {
        waits = true;
        enter(protocol);
    }

    public final boolean isInTheLobby() {
        return inTheLobby;
    }

    /** From the lobby into the world. */
    public final void goOn() {
        loop.execute(this::choose);
    }

    private void choose() {
        session.send(newcomer ? CreateCharacter.builder().name(name).build() : new SelectCharacter(0));
    }

    protected final void write(Consumer<ByteBuf> packet) {
        sender.accept(packet);
    }

    /** The server saves the character and closes the connection: {@link #hasLeft}. */
    public final void leave() {
        write(new CLogout()::encode);
    }

    public final boolean hasLeft() {
        return left;
    }

    /** @throws IllegalStateException when this client was refused or cut off */
    public final void assertPlaying() {
        if (failure != null) {
            throw new IllegalStateException(name + " failed", failure);
        }
    }

    /**
     * Called on the event loop.
     *
     * @param body without the opcode
     */
    protected abstract void received(int opcode, ByteBuf body);

    @Override
    public final void close() {
        loop.execute(() -> session.close());
    }

    @Override
    public final void opened(Consumer<Consumer<ByteBuf>> sender) {
        this.sender = sender;
    }

    @Override
    public final void received(ByteBuf frame) {
        final ByteBuf body = frame.slice();
        received(body.readUnsignedByte(), body);
    }

    @Override
    public final void stateChanged(LoadBotState state) {
        switch (state) {
            case LOGIN_AUTH -> session.send(new Login(name, name));
            case SERVER_LIST -> session.send(new SelectServer());
            case CHARACTER_SELECT -> {
                inTheLobby = true;
                if (!waits) {
                    choose();
                }
            }
            case ENTERING -> session.send(new EnterWorld());
            case STOPPED -> {
                left = true;
                failed(new IllegalStateException("disconnected"));
            }
            default -> {}
        }
    }

    @Override
    public final void acknowledged(IntentKind kind) {
        if (kind == IntentKind.CREATE_CHARACTER) {
            session.send(new SelectCharacter(0));
        }
    }

    @Override
    public final void acknowledged(IntentKind kind, Object correlation) {}

    @Override
    public final void observed(Observation observation) {}

    @Override
    public final void rejected(IntentKind kind) {
        failed(new IllegalStateException("refused " + kind));
    }

    @Override
    public final void failed(Throwable cause) {
        failure = cause;
    }
}
