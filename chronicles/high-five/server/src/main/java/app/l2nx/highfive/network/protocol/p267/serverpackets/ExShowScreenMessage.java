/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId.NSLocalisation;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/**
 * @author Kerberos
 */
@RequiredArgsConstructor
public class ExShowScreenMessage extends ServerPacket {
    private static final int TEXT = 1;
    private static final int NPC_STRING = 2;
    private static final int NO_STRING = -1;
    private static final int NO_SYSTEM_MESSAGE = -1;
    private static final int USUAL_SIZE = 0;
    private static final int UNKNOWN = 0;

    private final ScreenLineShown event;

    @Override
    protected boolean receiverDependent() {
        return MultilingualSupportConfig.MULTILANG_ENABLE;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SHOW_SCREEN_MESSAGE.writeId(this, buffer);
        // The client shows a text under either kind. It is not known whether a line of the second kind can fade.
        buffer.writeInt(event.fade() ? TEXT : NPC_STRING);
        buffer.writeInt(NO_SYSTEM_MESSAGE);
        buffer.writeInt(event.position().ordinal() + 1);
        buffer.writeInt(UNKNOWN);
        buffer.writeInt(USUAL_SIZE);
        buffer.writeInt(UNKNOWN);
        buffer.writeInt(UNKNOWN);
        buffer.writeInt(event.effect());
        buffer.writeInt(Math.toIntExact(event.duration().toMillis()));
        buffer.writeInt(event.fade());
        switch (event.line()) {
            case NpcLine.Text(String text) -> {
                buffer.writeInt(NO_STRING);
                buffer.writeString(text);
            }
            case NpcLine.Localized line -> writeString(line, client.getPlayer(), buffer);
        }
    }

    private static void writeString(NpcLine.Localized line, Player viewer, PacketWriter buffer) {
        final NSLocalisation translation = translationFor(line, viewer);
        if (translation != null) {
            buffer.writeInt(NO_STRING);
            buffer.writeString(translation.getLocalisation(line.parameters().toArray()));
            return;
        }
        buffer.writeInt(line.string().getId());
        line.parameters().forEach(buffer::writeString);
    }

    /** @return {@code null} when the client's own string is to be shown */
    private static NSLocalisation translationFor(NpcLine.Localized line, Player viewer) {
        if (!MultilingualSupportConfig.MULTILANG_ENABLE || viewer == null) {
            return null;
        }
        final String language = viewer.getLang();
        return language == null || language.equals("en") ? null : line.string().getLocalisation(language);
    }
}
