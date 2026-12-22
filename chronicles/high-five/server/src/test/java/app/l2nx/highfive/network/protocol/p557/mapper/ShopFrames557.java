/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.serverpackets.GameServerPacket;
import io.netty.buffer.ByteBuf;

public final class ShopFrames557 {
    private final java.util.List<app.l2nx.highfive.network.protocol.ViewMapping<?>> rows;

    public ShopFrames557(ItemData items) {
        rows = new ShopMappers(new P557Items(items)).rows();
    }

    public void write(ViewEvent event, ByteBuf out) {
        final Object packet = Rows.packet(rows, event);
        if (packet instanceof java.util.List<?> pages) pages.forEach(page -> ((GameServerPacket) page).write(out)); else ((GameServerPacket) packet).write(out);
    }
}
