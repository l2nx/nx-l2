/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.character.command.EnterWorld;
import app.l2nx.highfive.manor.command.ListManorCastles;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.shortcut.command.LoadKeyMapping;
import app.l2nx.highfive.shortcut.command.SaveKeyMapping;
import app.l2nx.protocol.game.p557.clientpackets.CEnterWorld;
import app.l2nx.protocol.game.p557.wire.CExSaveUiSetting;
import io.netty.buffer.ByteBuf;
import io.netty.util.NetUtil;
import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.List;

/** What the client asks for between the selected character and the world, and the entry itself. */
public final class WorldDecoders {
    private static final int OCTETS = 4;

    private WorldDecoders() {}

    public static Object enterWorld(ByteBuf frame, GameConnection connection) {
        final byte[] tracert = CEnterWorld.decode(frame).tracert();
        final List<Inet4Address> route = new ArrayList<>(tracert.length / OCTETS);
        for (int hop = 0; hop < tracert.length; hop += OCTETS) {
            route.add(Inet4Address.ofLiteral(NetUtil.bytesToIpAddress(tracert, hop, OCTETS)));
        }
        return new EnterWorld(route);
    }

    public static Object manorList(ByteBuf frame, GameConnection connection) {
        return new ListManorCastles();
    }

    public static Object loadUiSetting(ByteBuf frame, GameConnection connection) {
        return new LoadKeyMapping(P557Adapter.ID);
    }

    public static Object saveUiSetting(ByteBuf frame, GameConnection connection) {
        return SaveKeyMapping.builder()
                .format(P557Adapter.ID)
                .mapping(CExSaveUiSetting.decode(frame).mapping())
                .build();
    }
}
