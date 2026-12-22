/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.sql.CrestTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.util.PacketLimit;

/**
 * Client packet for setting ally crest.
 */
public class RequestSetAllyCrest extends ClientPacket {
    private int length;
    private byte[] data = null;

    @Override
    protected void readImpl() {
        length = readInt();
        if (length > 192) {
            return;
        }

        data = readBytes(length);
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.CREST)) {
            player.tell(ServerText.CHANGING_CREST_TOO_FAST);
            return;
        }

        if (length < 0) {
            player.tell(ServerText.FILE_TRANSFER_ERROR);
            return;
        }

        if (length > 192) {
            player.tell(MessageKey.PLEASE_ADJUST_THE_IMAGE_SIZE_TO_8X12);
            return;
        }

        if (player.getAllyId() == 0) {
            player.tell(MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS);
            return;
        }

        final Clan leaderClan = ClanTable.getInstance().getClan(player.getAllyId());
        if ((player.getClanId() != leaderClan.getId()) || !player.isClanLeader()) {
            player.tell(MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS);
            return;
        }

        if (length == 0) {
            if (leaderClan.getAllyCrestId() != 0) {
                leaderClan.changeAllyCrest(0, false);
            }
        } else {
            final boolean picture = CrestTable.getInstance().createCrest(leaderClan, data, CrestType.ALLY, crest -> {
                leaderClan.changeAllyCrest(crest.getId(), false);
                player.tell(MessageKey.THE_CREST_WAS_SUCCESSFULLY_REGISTERED);
            });
            if (!picture) {
                player.tell(
                        MessageKey.THE_SIZE_OF_THE_UPLOADED_CREST_OR_INSIGNIA_DOES_NOT_MEET_THE_STANDARD_REQUIREMENTS);
            }
        }
    }
}
