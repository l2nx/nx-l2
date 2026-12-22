/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.p267;

import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.protocol.ClientProtocol;
import app.l2nx.load.protocol.ClientSession;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.load.protocol.c621.C621Session;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p267.game.GameExchange;
import app.l2nx.load.protocol.p267.game.GameFrames;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.config.Transport;
import app.l2nx.network.transport.ResolvedTransport;
import app.l2nx.network.transport.TransportResolver;
import io.netty.channel.EventLoop;
import io.netty.channel.IoHandlerFactory;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** The High Five client: login protocol c621, then game protocol p267. */
public final class P267Protocol implements ClientProtocol {
    public static final String ID = "p267";

    private static final Set<IntentKind> CAPABILITIES = Collections.unmodifiableSet(EnumSet.allOf(IntentKind.class));

    static final LoadBotState LAST_STATE = LoadBotState.IN_GAME;

    private final C621Settings settings;
    private final ResolvedTransport transport;
    private final NetworkProperties network;

    public P267Protocol(C621Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
        transport = TransportResolver.nativeAvailability().resolve(Transport.AUTO);
        network = NetworkProperties.defaults();
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Set<IntentKind> capabilities() {
        return CAPABILITIES;
    }

    @Override
    public LoadBotState lastState() {
        return LAST_STATE;
    }

    @Override
    public boolean hasServer() {
        return true;
    }

    @Override
    public IoHandlerFactory ioHandlerFactory() {
        return transport.ioHandlerFactory();
    }

    @Override
    public void checkIdentity(LoadBotIdentity identity) {
        C621Session.checkIdentity(identity);
    }

    /** {@code loop} must come from a group built on {@link #ioHandlerFactory()}. */
    @Override
    public ClientSession open(LoadBotIdentity identity, EventLoop loop, SessionListener listener) {
        return open(loop, listener, GameFrames.NONE);
    }

    /** {@code loop} must come from a group built on {@link #ioHandlerFactory()}. */
    public ClientSession open(EventLoop loop, SessionListener listener, GameFrames frames) {
        final C621Session session = new C621Session(
                settings,
                transport,
                network,
                loop,
                listener,
                ticket -> new GameExchange(ticket, listener, frames, System::nanoTime));
        session.start();
        return session;
    }
}
