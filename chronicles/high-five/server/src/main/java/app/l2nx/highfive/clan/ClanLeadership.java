/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.clan;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import lombok.extern.slf4j.Slf4j;

/** Who leads a clan. Only the clan stores it, so the old leader and the new one change in one row, wherever they are. */
@Slf4j
public final class ClanLeadership {
    private static final String PAGES = "data/scripts/village_master/ClanMaster/";

    private ClanLeadership() {}

    /**
     * The leader names who follows them, at once or in the night, as the server is set.
     *
     * @param npcHandle whose page the answer is
     */
    public static void name(Player player, String memberName, int npcHandle) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        final ClanMember member = clan.getClanMember(memberName);
        if (member == null) {
            player.tell(MessageShown.builder(MessageKey.S1_DOES_NOT_EXIST)
                    .text(memberName)
                    .build());
            return;
        }
        if (member.getObjectId() == player.getObjectId()) {
            return;
        }
        if (!member.isOnline()) {
            player.tell(MessageKey.THAT_PLAYER_IS_NOT_CURRENTLY_ONLINE);
            return;
        }
        if (member.getPledgeType() == Clan.SUBUNIT_ACADEMY) {
            player.tell(MessageKey.THAT_PRIVILEGE_CANNOT_BE_GRANTED_TO_A_CLAN_ACADEMY_MEMBER);
            return;
        }
        if (PlayerConfig.ALT_CLAN_LEADER_INSTANT_ACTIVATION) {
            change(clan, member);
        } else if (clan.getNewLeaderId() == 0) {
            clan.setNewLeaderId(member.getObjectId());
            show(player, npcHandle, "9000-07-success.htm");
        } else {
            show(player, npcHandle, "9000-07-in-progress.htm");
        }
    }

    public static void withdraw(Player player, int npcHandle) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        if (clan.getNewLeaderId() == 0) {
            final HtmlDialog page = new HtmlDialog(npcHandle);
            page.setHtml("<html><body>You don't have clan leader delegation applications submitted yet!</body></html>");
            player.showHtml(page);
            return;
        }
        clan.setNewLeaderId(0);
        show(player, npcHandle, "9000-07-canceled.htm");
    }

    private static void show(Player player, int npcHandle, String page) {
        final HtmlDialog dialog = new HtmlDialog(npcHandle);
        dialog.setFile(player, PAGES + page);
        player.showHtml(dialog);
    }

    /** In the night: everybody who was named and is still in the clan leads it then. One clan in its turn. */
    public static void changeNamed() {
        WorldPartition.assertOwner();
        for (Clan clan : ClanTable.getInstance().getClans()) {
            MassWork.run(Kind.CROWD, () -> changeNamed(clan));
        }
    }

    /** @return {@code false} when nobody is named who is still in the clan */
    public static boolean changeNamed(Clan clan) {
        WorldPartition.assertOwner();
        final ClanMember named = clan.getClanMember(clan.getNewLeaderId());
        if (named == null) {
            return false;
        }
        change(clan, named);
        return true;
    }

    /** Also for a member who is away, and for a clan that was restored without its leader. */
    public static void change(Clan clan, ClanMember next) {
        WorldPartition.assertOwner();
        final ClanMember former = clan.getClanMember(clan.getLeaderId());
        final Player inTheGame = clan.getLeaderPlayer();
        if (inTheGame != null) {
            if (inTheGame.isFlying()) {
                Mounts.dismount(inTheGame);
            }
            if (hasSiegeSkills(clan)) {
                SiegeManager.getInstance().removeSiegeSkills(inTheGame);
            }
        }

        clan.setLeader(next);
        clan.setNewLeaderId(0);
        if (former != null) {
            OfflineRows.whenInWorld(former.getObjectId(), ClanLeadership::lost);
        }
        OfflineRows.whenInWorld(next.getObjectId(), ClanLeadership::taken);

        clan.broadcastClanStatus();
        clan.broadcastToOnlineMembers(MessageShown.builder(MessageKey.CLAN_LORD_PRIVILEGES_HAVE_BEEN_TRANSFERRED_TO_C1)
                .text(next.getName())
                .build());
        log.info(
                "Leader of clan {} changed to {} from {}",
                clan.getName(),
                next.getName(),
                former == null ? null : former.getName());
    }

    private static boolean hasSiegeSkills(Clan clan) {
        return clan.getLevel() >= SiegeManager.getInstance().getSiegeClanMinLevel();
    }

    private static void lost(Player former) {
        ClanSkillGrants.refresh(former);
        former.broadcastUserInfo();
        RelationUpdates.changedToViewers(former);
        former.checkItemRestriction();
    }

    private static void taken(Player leader) {
        if (leader.isClanLeader()) {
            ClanSkillGrants.refresh(leader);
            if (hasSiegeSkills(leader.getClan())) {
                SiegeManager.getInstance().addSiegeSkills(leader);
            }
            leader.broadcastUserInfo();
            RelationUpdates.changedToViewers(leader);
        }
    }
}
