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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.PacketLimit;

public class RequestStopPledgeWar extends ClientPacket {
    private String pledgeName;

    @Override
    protected void readImpl() {
        pledgeName = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // The end and the start of a war resend the member list to both clans.
        if (!getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.sendMessage("You are doing that too fast.");
            return;
        }

        final Clan playerClan = player.getClan();
        if (playerClan == null) {
            return;
        }

        final Clan clan = ClanTable.getInstance().getClanByName(pledgeName);
        if (clan == null) {
            player.sendMessage("No such clan.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!playerClan.isAtWarWith(clan.getId())) {
            player.sendMessage("You aren't at war with this clan.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        // Check if player who does the request has the correct rights to do it.
        if (!player.hasAccess(ClanAccess.WAR_DECLARATION)) {
            player.sendPacket(SystemMessageId.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }

        endWar(player, playerClan, clan);
    }

    /** @return {@code false}, ending nothing, while a member of the player's clan is in combat */
    static boolean endWar(Player player, Clan playerClan, Clan clan) {
        for (ClanMember member : playerClan.getMembers()) {
            if ((member == null) || (member.getPlayer() == null)) {
                continue;
            }

            if (AttackStanceTaskManager.getInstance().hasAttackStanceTask(member.getPlayer())) {
                player.sendPacket(
                        SystemMessageId
                                .A_CEASE_FIRE_DURING_A_CLAN_WAR_CAN_NOT_BE_CALLED_WHILE_MEMBERS_OF_YOUR_CLAN_ARE_ENGAGED_IN_BATTLE);
                return false;
            }
        }

        ClanTable.getInstance().deleteClanWars(playerClan.getId(), clan.getId());
        for (Player member : playerClan.getOnlineMembers(0)) {
            member.broadcastUserInfo();
        }

        for (Player member : clan.getOnlineMembers(0)) {
            member.broadcastUserInfo();
        }
        return true;
    }
}
