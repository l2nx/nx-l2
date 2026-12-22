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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowMemberListDelete;
import app.l2nx.highfive.util.PacketLimit;
import java.util.concurrent.TimeUnit;

/**
 * @version $Revision: 1.3.2.1.2.3 $ $Date: 2005/03/27 15:29:30 $
 */
public class RequestOustPledgeMember extends ClientPacket {
    private String target;

    @Override
    protected void readImpl() {
        target = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }

        if (player.getClan() == null) {
            player.tell(MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION);
            return;
        }

        if (!player.hasAccess(ClanAccess.REMOVE_MEMBER)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }

        if (player.getName().equalsIgnoreCase(this.target)) {
            player.tell(MessageKey.YOU_CANNOT_DISMISS_YOURSELF);
            return;
        }

        final Clan clan = player.getClan();
        final ClanMember member = clan.getClanMember(this.target);
        if (member == null) {
            warn("Target ({}) is not member of the clan", this.target);
            return;
        }

        if (member.getObjectId() == clan.getLeaderId()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }

        if (member.isOnline() && member.getPlayer().isInCombat()) {
            player.tell(MessageKey.A_CLAN_MEMBER_MAY_NOT_BE_DISMISSED_DURING_COMBAT);
            return;
        }

        // This also updates the database.
        clan.removeClanMember(
                member.getObjectId(),
                ClockBridge.wallMillis() + TimeUnit.DAYS.toMillis(PlayerConfig.ALT_CLAN_JOIN_DAYS));
        clan.setCharPenaltyExpiryTime(
                ClockBridge.wallMillis() + TimeUnit.DAYS.toMillis(PlayerConfig.ALT_CLAN_JOIN_DAYS));

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.CLAN_MEMBER_S1_HAS_BEEN_EXPELLED);
        sm.text(member.getName());
        clan.broadcastToOnlineMembers(sm.build());
        player.tell(MessageKey.YOU_HAVE_SUCCEEDED_IN_EXPELLING_THE_CLAN_MEMBER);
        player.tell(
                MessageKey
                        .AFTER_A_CLAN_MEMBER_IS_DISMISSED_FROM_A_CLAN_THE_CLAN_MUST_WAIT_AT_LEAST_A_DAY_BEFORE_ACCEPTING_A_NEW_MEMBER);

        // Remove the Player From the Member list.
        clan.broadcastToOnlineMembers(new PledgeShowMemberListDelete(this.target));
        if (member.isOnline()) {
            final Player target = member.getPlayer();
            if (target.getClanJoinExpiryTime() > ClockBridge.wallMillis()) {
                target.tell(
                        MessageKey
                                .YOU_HAVE_RECENTLY_BEEN_DISMISSED_FROM_A_CLAN_YOU_ARE_NOT_ALLOWED_TO_JOIN_ANOTHER_CLAN_FOR_24_HOURS);
            }
        }
    }
}
