/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557;

import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p557.GameXorKeys;
import app.l2nx.protocol.game.p557.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p557.serverpackets.SNetPing;
import app.l2nx.protocol.game.p557.serverpackets.SServerClose;
import app.l2nx.protocol.game.p557.serverpackets.SVersionCheck;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public final class P557Adapter implements GameProtocolAdapter {
    public static final String ID = "p557";

    private static final int VERSION = 557;
    private static final int KEY_FRAME_SIZE = 26;
    private static final int PING_FRAME_SIZE = 5;
    private static final int REFUSAL_FRAME_SIZE = 2;

    private final OpcodeTable inbound = P557Inbound.build();
    private final P557Mappers mappers;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean accepts(int protocolVersion) {
        return protocolVersion == VERSION;
    }

    @Override
    public ByteBuf keyFrame(ByteBufAllocator alloc, byte[] key) {
        return frame(
                alloc,
                KEY_FRAME_SIZE,
                SVersionCheck.builder()
                        .key(Arrays.copyOf(key, GameXorKeys.SENT_BYTES))
                        .encrypted(true)
                        .serverId(ServerConfig.SERVER_ID)
                        .build());
    }

    @Override
    public ByteBuf pingFrame(ByteBufAllocator alloc, int pingId) {
        return frame(alloc, PING_FRAME_SIZE, new SNetPing(pingId));
    }

    @Override
    public ByteBuf serverCloseFrame(ByteBufAllocator alloc) {
        return frame(alloc, 1, SServerClose.INSTANCE);
    }

    /** Answers a version no adapter accepts, in the form of the target client. */
    public static ByteBuf refusalFrame(ByteBufAllocator alloc) {
        return frame(alloc, REFUSAL_FRAME_SIZE, SVersionCheck.REFUSED);
    }

    private static ByteBuf frame(ByteBufAllocator alloc, int size, GameServerPacket packet) {
        final ByteBuf frame = Frames.allocate(alloc, size);
        packet.write(frame);
        return frame;
    }

    @Override
    public OpcodeTable.Entry lookup(ByteBuf frame) {
        return inbound.lookup(frame);
    }

    @Override
    public List<ByteBuf> serialize(ViewEvent event, GameClient viewer, ByteBufAllocator alloc) {
        return mappers.serialize(event, viewer, alloc);
    }

    @Override
    public Object frameVariant(ViewEvent event, GameClient viewer) {
        return mappers.frameVariant(event, viewer);
    }

    public Set<Class<? extends ViewEvent>> mappedEvents() {
        return mappers.mapped();
    }

    /** Legacy packets write High Five bytes, which this client would misread: none is ever sent. */
    @Override
    public boolean sharesLegacy(LegacyPacket packet) {
        return true;
    }

    @Override
    public ByteBuf serializeLegacy(LegacyPacket packet, GameClient viewer, ByteBufAllocator alloc) {
        viewer.connection().metrics().unsupportedOutbound(ID, packet.getClass());
        return null;
    }

    @Override
    public List<OpcodeTable.Route> inboundRoutes() {
        return inbound.routes();
    }
}
