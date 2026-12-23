/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.GameProtocolRegistry;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.buffer.ByteBufAllocator;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Clients nobody sits at: what is shown to them is written as for a real one, and thrown away. */
@Component
@RequiredArgsConstructor
public class UnconnectedClients {
    private final GameProtocolRegistry protocols;

    /** One of each protocol the server speaks. */
    public List<GameClient> ofEachProtocol() {
        return protocols.adapters().stream()
                .<GameClient>map(UnconnectedClient::new)
                .toList();
    }

    private static final class UnconnectedClient extends GameClient {
        private final ClientPort port;

        UnconnectedClient(GameProtocolAdapter adapter) {
            super(connection(adapter));
            port = new DiscardingClientAdapter(adapter, this);
        }

        private static GameConnection connection(GameProtocolAdapter adapter) {
            final EmbeddedChannel channel = new EmbeddedChannel();
            final NetworkMetrics metrics = NetworkMetrics.noop();
            channel.attr(NetworkMetrics.KEY).set(metrics);
            final GameFrameCipher cipher = GameFrameCipher.server();
            final NetworkProperties properties = NetworkProperties.defaults();
            final GameConnection connection = new GameConnection(
                    channel, cipher, new OutboundQueue(cipher, properties, metrics), metrics, properties);
            connection.accept(adapter, 0);
            return connection;
        }

        @Override
        public ClientPort port() {
            return port;
        }

        @Override
        public SessionState getConnectionState() {
            return SessionState.AUTHED;
        }
    }

    private record DiscardingClientAdapter(GameProtocolAdapter adapter, GameClient viewer) implements ClientPort {
        @Override
        public void emit(ViewEvent event) {
            adapter.serialize(event, viewer, ByteBufAllocator.DEFAULT).forEach(ReferenceCountUtil::release);
        }

        @Override
        public void emitAndClose(ViewEvent event) {
            emit(event);
        }

        @Override
        public void legacy(LegacyPacket packet) {
            // Null, when the client of this protocol gets nothing for it, is released too.
            ReferenceCountUtil.release(adapter.serializeLegacy(packet, viewer, ByteBufAllocator.DEFAULT));
        }

        @Override
        public void legacyAndClose(LegacyPacket packet) {
            legacy(packet);
        }
    }
}
