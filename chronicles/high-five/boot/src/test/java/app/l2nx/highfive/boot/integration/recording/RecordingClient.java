/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;

/** A client without a session or a network: it keeps the pages it is shown and drops everything else. */
final class RecordingClient extends GameClient {
    private final List<HtmlDialogShown> pages = new ArrayList<>();
    private final ClientPort port = new ClientPort() {
        @Override
        public void emit(ViewEvent event) {
            if (event instanceof HtmlDialogShown shown) {
                pages.add(shown);
            }
        }

        @Override
        public void emitAndClose(ViewEvent event) {
            emit(event);
        }

        @Override
        public void legacy(LegacyPacket packet) {}

        @Override
        public void legacyAndClose(LegacyPacket packet) {}
    };

    RecordingClient() {
        super(withoutNetwork());
    }

    private static GameConnection withoutNetwork() {
        final EmbeddedChannel channel = new EmbeddedChannel();
        final GameFrameCipher cipher = GameFrameCipher.server();
        final NetworkProperties properties = NetworkProperties.defaults();
        final NetworkMetrics metrics = NetworkMetrics.noop();
        final OutboundQueue outbound = new OutboundQueue(cipher, properties, metrics);
        return new GameConnection(channel, cipher, outbound, metrics, properties);
    }

    @Override
    public ClientPort port() {
        return port;
    }

    @Override
    public SessionState getConnectionState() {
        return SessionState.AUTHED;
    }

    List<HtmlDialogShown> takePages() {
        final List<HtmlDialogShown> shown = List.copyOf(pages);
        pages.clear();
        return shown;
    }
}
