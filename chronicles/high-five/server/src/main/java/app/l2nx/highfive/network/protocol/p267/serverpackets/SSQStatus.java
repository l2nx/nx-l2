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

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.SevenSignsNumbers;
import app.l2nx.highfive.sevensigns.SealRule;
import app.l2nx.highfive.sevensigns.view.FestivalsShown;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Best;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Festival;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import app.l2nx.highfive.sevensigns.view.SealVotesShown;
import app.l2nx.highfive.sevensigns.view.SevenSignsPage;
import app.l2nx.highfive.sevensigns.view.StandingsShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown.Standing;
import app.l2nx.network.codec.PacketWriter;

/**
 * Seven Signs Record Update
 * @author Tempy
 * @editor shansoft
 */
public class SSQStatus extends ServerPacket {
    private final SevenSignsPage page;

    public SSQStatus(SevenSignsPage page) {
        this.page = page;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SSQ_STATUS.writeId(this, buffer);
        switch (page) {
            case StandingsShown standings -> write(buffer, standings);
            case FestivalsShown festivals -> write(buffer, festivals);
            case SealVotesShown votes -> write(buffer, votes);
            case SealForecastShown forecast -> write(buffer, forecast);
        }
    }

    private void writeHead(PacketWriter buffer, int number) {
        buffer.writeByte(number);
        buffer.writeByte(page.period().ordinal());
    }

    private void write(PacketWriter buffer, StandingsShown standings) {
        writeHead(buffer, 1);
        buffer.writeInt(standings.cycle());
        buffer.writeInt(SevenSignsNumbers.of(standings.period()));
        buffer.writeInt(SevenSignsNumbers.endOf(standings.period()));
        buffer.writeByte(standings.side().ordinal());
        buffer.writeByte(standings.seal());
        buffer.writeLong(standings.stones());
        buffer.writeLong(standings.ancientAdena());
        write(buffer, standings.dusk());
        write(buffer, standings.dawn());
    }

    private static void write(PacketWriter buffer, Standing standing) {
        buffer.writeLong(standing.stones());
        buffer.writeLong(standing.festivals());
        buffer.writeLong(standing.total());
        buffer.writeByte(standing.percent());
    }

    private void write(PacketWriter buffer, FestivalsShown shown) {
        writeHead(buffer, 2);
        buffer.writeShort(1);
        buffer.writeByte(shown.festivals().size());
        int number = 0;
        for (Festival festival : shown.festivals()) {
            buffer.writeByte(++number);
            buffer.writeInt(festival.worth());
            write(buffer, festival.dusk());
            write(buffer, festival.dawn());
        }
    }

    private static void write(PacketWriter buffer, Best best) {
        buffer.writeLong(best.score());
        buffer.writeByte(best.party().size());
        best.party().forEach(buffer::writeString);
    }

    private void write(PacketWriter buffer, SealVotesShown votes) {
        writeHead(buffer, 3);
        buffer.writeByte(SealRule.PERCENT_TO_KEEP);
        buffer.writeByte(SealRule.PERCENT_TO_TAKE);
        buffer.writeByte(votes.seals().size());
        for (SealVotesShown.Seal seal : votes.seals()) {
            buffer.writeByte(seal.number());
            buffer.writeByte(seal.owner().ordinal());
            buffer.writeByte(seal.duskPercent());
            buffer.writeByte(seal.dawnPercent());
        }
    }

    private void write(PacketWriter buffer, SealForecastShown forecast) {
        writeHead(buffer, 4);
        buffer.writeByte(forecast.winner().ordinal());
        buffer.writeByte(forecast.seals().size());
        for (SealForecastShown.Seal seal : forecast.seals()) {
            buffer.writeByte(seal.number());
            buffer.writeByte(seal.owner().ordinal());
            buffer.writeInt(SevenSignsNumbers.of(seal.reason()));
        }
    }
}
