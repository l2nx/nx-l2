/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.c621;

import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.Login;
import app.l2nx.load.bot.intent.SelectServer;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.protocol.ClientSession;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.network.bootstrap.NetworkClient;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.transport.ResolvedTransport;
import app.l2nx.protocol.login.c621.crypt.Credentials;
import io.netty.channel.ChannelFuture;
import io.netty.channel.EventLoop;
import java.util.function.Function;

/** One load bot through the login and game servers; confined to its event loop. */
public final class C621Session implements ClientSession {
    /** One for all load bots: a registry of its own would cost each of them 30 meters nobody reads. */
    private static final NetworkMetrics UNREAD = NetworkMetrics.noop();

    private final C621Settings settings;
    private final ResolvedTransport transport;
    private final NetworkProperties network;
    private final EventLoop loop;
    private final SessionListener listener;
    /** {@code null} once the load bot moved on to the game server: its keys and channel are not worth keeping. */
    private LoginExchange login;

    private final Function<GameTicket, GameLink> games;
    private GameLink game;
    private boolean closed;

    /** @param games makes the game connection a login ticket opens */
    public C621Session(
            C621Settings settings,
            ResolvedTransport transport,
            NetworkProperties network,
            EventLoop loop,
            SessionListener listener,
            Function<GameTicket, GameLink> games) {
        this.settings = settings;
        this.games = games;
        this.transport = transport;
        this.network = network;
        this.loop = loop;
        this.listener = listener;
        login = new LoginExchange(settings.serverId(), listener, this::loggedIn, System::nanoTime);
    }

    /**
     * @throws IllegalArgumentException when the account or the password is blank or does not fit the one-block
     *     credentials layout the client sends; the message never holds the password
     */
    public static void checkIdentity(LoadBotIdentity identity) {
        final Credentials credentials = Credentials.builder()
                .user(identity.account())
                .password(identity.password())
                .build();
        if (!credentials.fits(Credentials.Layout.ONE_BLOCK)) {
            throw new IllegalArgumentException("The account " + identity.account()
                    + " or its password does not fit the one-block credentials layout of the client");
        }
    }

    /** The connect runs as a later task, so no listener call and no connect failure lands inside {@code open}. */
    public void start() {
        loop.execute(this::connect);
    }

    @Override
    public void send(Intent intent) {
        if (closed) {
            return;
        }
        switch (intent) {
            case Login loginIntent when login != null -> login.login(loginIntent);
            case SelectServer _ when login != null -> login.selectServer();
            default -> {
                if (game == null) {
                    fail(new IllegalStateException(
                            "The load bot cannot send " + intent.kind() + " before the game server"));
                } else {
                    game.send(intent);
                }
            }
        }
    }

    @Override
    public void close() {
        closed = true;
        if (login != null) {
            login.close();
        }
        if (game != null) {
            game.close();
        }
    }

    private void connect() {
        if (closed) {
            return;
        }
        NetworkClient.connect(
                        settings.login(),
                        loop,
                        transport,
                        settings.connectTimeout(),
                        network,
                        UNREAD,
                        channel ->
                                login.install(channel, (int) network.maxFrame().toBytes()))
                .addListener((ChannelFuture future) -> {
                    if (!future.isSuccess()) {
                        login.connectFailed(future.cause());
                    }
                });
    }

    private void loggedIn(GameTicket ticket) {
        login = null;
        listener.stateChanged(LoadBotState.GAME_CONNECT);
        // A load bot whose scenario ends here has closed the session by now.
        if (closed) {
            return;
        }
        final GameLink exchange = games.apply(ticket);
        game = exchange;
        NetworkClient.connect(
                        ticket.gameServer(),
                        loop,
                        transport,
                        settings.connectTimeout(),
                        network,
                        UNREAD,
                        exchange::install)
                .addListener((ChannelFuture future) -> {
                    if (!future.isSuccess()) {
                        exchange.connectFailed(future.cause());
                    }
                });
    }

    private void fail(Throwable cause) {
        if (closed) {
            return;
        }
        close();
        listener.failed(cause);
    }
}
