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

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.Names;

/** What the leader of a clan has a village master do with its subunits. */
public final class ClanSubunitManagement {
    private static final int LONGEST_NAME = 16;
    private static final int LEVEL_TO_REINFORCE = 9;

    private ClanSubunitManagement() {}

    /**
     * @param kind the first type of the kind: the clan gets the next one it has not founded
     * @param captainName {@code null} for the academy, which nobody leads
     */
    public static void found(Player player, int kind, String name, String captainName) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        final boolean academy = kind == Clan.SUBUNIT_ACADEMY;
        if (clan.getLevel() < leastLevel(kind)) {
            player.tell(
                    academy
                            ? MessageKey.TO_ESTABLISH_A_CLAN_ACADEMY_YOUR_CLAN_MUST_BE_LEVEL_5_OR_HIGHER
                            : MessageKey.THE_CONDITIONS_NECESSARY_TO_CREATE_A_MILITARY_UNIT_HAVE_NOT_BEEN_MET);
            return;
        }
        if (!mayBeCalled(player, null, kind, name)) {
            return;
        }
        final ClanMember captain = academy ? null : clan.getClanMember(captainName);
        if (!academy && !mayLead(clan, captain)) {
            player.tell(refusalOfCaptain(kind));
            return;
        }
        final int type = clan.getSubunits().getFree(kind);
        if (type == 0) {
            if (academy) {
                player.tell(MessageKey.YOUR_CLAN_HAS_ALREADY_ESTABLISHED_A_CLAN_ACADEMY);
            } else {
                player.tell(ServerText.SUBPLEDGES_FULL);
            }
            return;
        }
        if ((captain != null) && (captain.getObjectId() == clan.getLeaderId())) {
            player.tell(ServerText.CLAN_LEADER_NOT_CORRECT);
            return;
        }
        if (!academy) {
            final ClanSettings.Reputation reputation = GameSettings.CLAN.get().reputation();
            final int cost = isOfKnights(type) ? reputation.orderOfKnights() : reputation.royalGuard();
            if (clan.getReputationScore() < cost) {
                player.tell(MessageKey.THE_CLAN_REPUTATION_SCORE_IS_TOO_LOW);
                return;
            }
            clan.takeReputationScore(cost);
        }
        clan.getSubunits().add(new ClanSubunit(type, name, captain == null ? 0 : captain.getObjectId()));
        ClanSkillGrants.refresh(captain);
        clan.broadcastClanStatus();
        player.tell(MessageShown.builder(founded(kind)).text(clan.getName()).build());
    }

    /**
     * An order of knights gets room for more members, once and for good.
     *
     * @param type as the client sends it
     */
    public static void reinforce(Player player, int type) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        final ClanSubunit order = isOfKnights(type) ? clan.getSubunits().get(type) : null;
        if (order == null) {
            player.tell(ServerText.SUBPLEDGE_DOES_NOT_EXIST);
            return;
        }
        if (order.isReinforced()) {
            player.tell(ServerText.KNIGHTS_REINFORCED_ALREADY);
            return;
        }
        if (clan.getLevel() < LEVEL_TO_REINFORCE) {
            player.tell(ServerText.KNIGHTS_REINFORCED_FROM_LEVEL_9);
            return;
        }
        if (clan.getReputationScore() < GameSettings.CLAN.get().reputation().orderReinforced()) {
            player.tell(MessageKey.THE_CLAN_REPUTATION_SCORE_IS_TOO_LOW);
            return;
        }
        clan.takeReputationScore(GameSettings.CLAN.get().reputation().orderReinforced());
        order.reinforce();
        player.tell(ServerText.KNIGHTS_REINFORCED);
    }

    public static void rename(Player player, int type, String name) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        final ClanSubunit subunit = clan.getSubunits().get(type);
        if (subunit == null) {
            player.tell(ServerText.SUBPLEDGE_DOES_NOT_EXIST);
            return;
        }
        if (!mayBeCalled(player, subunit, type, name)) {
            return;
        }
        subunit.setName(name);
        clan.broadcastClanStatus();
        player.tell(ServerText.SUBPLEDGE_RENAMED);
    }

    public static void appointCaptain(Player player, String subunitName, String captainName) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        final ClanSubunit subunit = clan.getSubunits().findByName(subunitName);
        if ((subunit == null) || (subunit.getType() == Clan.SUBUNIT_ACADEMY)) {
            player.tell(MessageKey.CLAN_NAME_IS_INVALID);
            return;
        }
        final ClanMember captain = clan.getClanMember(captainName);
        if (!mayLead(clan, captain) || (captain.getObjectId() == clan.getLeaderId())) {
            player.tell(refusalOfCaptain(subunit.getType()));
            return;
        }
        final ClanMember replaced = clan.getClanMember(subunit.getLeaderId());
        subunit.setLeaderId(captain.getObjectId());
        ClanSkillGrants.refresh(replaced);
        ClanSkillGrants.refresh(captain);
        clan.broadcastClanStatus();
        clan.broadcastToOnlineMembers(MessageShown.builder(MessageKey.C1_HAS_BEEN_SELECTED_AS_THE_CAPTAIN_OF_S2)
                .text(captain.getName())
                .text(subunit.getName())
                .build());
    }

    private static int leastLevel(int kind) {
        return switch (kind) {
            case Clan.SUBUNIT_ACADEMY -> 5;
            case Clan.SUBUNIT_ROYAL1 -> 6;
            default -> 7;
        };
    }

    /** @param renamed keeps its name to itself; {@code null} for a new subunit */
    private static boolean mayBeCalled(Player player, ClanSubunit renamed, int type, String name) {
        if (!Names.isPlain(name)
                || !GameSettings.NAMES.get().clan().matcher(name).matches()
                || (name.length() < 2)) {
            player.tell(MessageKey.CLAN_NAME_IS_INVALID);
            return false;
        }
        if (name.length() > LONGEST_NAME) {
            player.tell(MessageKey.CLAN_NAME_S_LENGTH_IS_INCORRECT);
            return false;
        }
        if (ClanTable.getInstance().getClans().stream()
                .map(clan -> clan.getSubunits().findByName(name))
                .anyMatch(other -> (other != null) && (other != renamed))) {
            player.tell(
                    type == Clan.SUBUNIT_ACADEMY
                            ? MessageShown.builder(MessageKey.S1_ALREADY_EXISTS)
                                    .text(name)
                                    .build()
                            : MessageShown.of(
                                    MessageKey
                                            .ANOTHER_MILITARY_UNIT_IS_ALREADY_USING_THAT_NAME_PLEASE_ENTER_A_DIFFERENT_NAME));
            return false;
        }
        return true;
    }

    /** Somebody of the main unit who leads no other subunit. */
    private static boolean mayLead(Clan clan, ClanMember member) {
        return (member != null)
                && (member.getPledgeType() == 0)
                && (clan.getSubunits().getLedBy(member.getObjectId()) == 0);
    }

    private static MessageKey refusalOfCaptain(int type) {
        return isOfKnights(type)
                ? MessageKey.THE_CAPTAIN_OF_THE_ORDER_OF_KNIGHTS_CANNOT_BE_APPOINTED
                : MessageKey.THE_CAPTAIN_OF_THE_ROYAL_GUARD_CANNOT_BE_APPOINTED;
    }

    private static MessageKey founded(int kind) {
        return switch (kind) {
            case Clan.SUBUNIT_ACADEMY -> MessageKey.CONGRATULATIONS_THE_S1_S_CLAN_ACADEMY_HAS_BEEN_CREATED;
            case Clan.SUBUNIT_ROYAL1 -> MessageKey.THE_ROYAL_GUARD_OF_S1_HAVE_BEEN_CREATED;
            default -> MessageKey.THE_KNIGHTS_OF_S1_HAVE_BEEN_CREATED;
        };
    }

    private static boolean isOfKnights(int type) {
        return type >= Clan.SUBUNIT_KNIGHT1;
    }
}
