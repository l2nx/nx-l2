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

import app.l2nx.highfive.minigame.view.BlockCheckerShown;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Closed;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Ended;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Joined;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Left;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Member;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Points;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.PointsOfPlayer;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.ReadyAsked;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.StartsIn;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.TeamChanged;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Teams;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

/** Handy's Block Checker: two opcodes, and under each of them an int that names what follows. */
public class ExBlockUpSet extends ServerPacket {
    private static final int ANY_ROOM = -1;

    private final BlockCheckerShown event;

    public ExBlockUpSet(BlockCheckerShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        switch (event) {
            case Teams teams -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, 0, buffer);
                buffer.writeInt(teams.arena() - 1);
                buffer.writeInt(ANY_ROOM);
                write(teams.blue(), buffer);
                write(teams.red(), buffer);
            }
            case Joined joined -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, 1, buffer);
                buffer.writeInt(ANY_ROOM);
                buffer.writeInt(joined.red());
                write(joined.member(), buffer);
            }
            case Left left -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, 2, buffer);
                buffer.writeInt(ANY_ROOM);
                buffer.writeInt(left.red());
                buffer.writeInt(left.handle());
            }
            case StartsIn starts -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, 3, buffer);
                buffer.writeInt(starts.seconds());
            }
            case ReadyAsked _ -> writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, 4, buffer);
            case TeamChanged changed -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, 5, buffer);
                buffer.writeInt(changed.handle());
                buffer.writeInt(changed.fromRed());
                buffer.writeInt(!changed.fromRed());
            }
            case Closed _ -> writeHead(ServerPackets.EX_BLOCK_UP_SET_LIST, -1, buffer);
            case PointsOfPlayer own -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_STATE, 0, buffer);
                write(own.points(), buffer);
                buffer.writeInt(own.ofRed());
                buffer.writeInt(own.handle());
                buffer.writeInt(own.own());
            }
            case Ended ended -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_STATE, 1, buffer);
                buffer.writeInt(ended.redWon());
            }
            case Points points -> {
                writeHead(ServerPackets.EX_BLOCK_UP_SET_STATE, 2, buffer);
                write(points, buffer);
            }
        }
    }

    private void writeHead(ServerPackets opcode, int kind, PacketWriter buffer) {
        opcode.writeId(this, buffer);
        buffer.writeInt(kind);
    }

    private static void write(Points points, PacketWriter buffer) {
        buffer.writeInt(points.secondsLeft());
        buffer.writeInt(points.blue());
        buffer.writeInt(points.red());
    }

    private static void write(List<Member> team, PacketWriter buffer) {
        buffer.writeInt(team.size());
        for (Member member : team) {
            write(member, buffer);
        }
    }

    private static void write(Member member, PacketWriter buffer) {
        buffer.writeInt(member.handle());
        buffer.writeString(member.name());
    }
}
