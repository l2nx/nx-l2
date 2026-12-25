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

import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.util.Names;
import java.time.Duration;
import java.util.List;

/** Alliances of clans: each has the id of the clan that leads it, and every clan in it keeps its name and its crest. */
public final class Alliances {
    private static final int LEAST_LEVEL = 5;

    private Alliances() {}

    public static void create(Player leader, String name) {
        create(leader, name, leader);
    }

    /** @param told hears of the alliance, or why there is none: a game master may ask for the leader */
    public static void create(Player leader, String name, Player told) {
        WorldPartition.assertOwner();
        final Clan clan = leader.getClan();
        final MessageKey refusal = refusalToCreate(leader, clan, name);
        if (refusal != null) {
            told.tell(refusal);
            return;
        }
        enter(clan, clan.getId(), name, 0);
        // TODO: replace with the system message when its id is known
        told.tell(
                ServerTextShown.builder(ServerText.ALLIANCE_CREATED).text(name).build());
    }

    private static MessageKey refusalToCreate(Player player, Clan clan, String name) {
        if (!player.isClanLeader()) {
            return MessageKey.ONLY_CLAN_LEADERS_MAY_CREATE_ALLIANCES;
        }
        if (clan.getAllyId() != 0) {
            return MessageKey.YOU_ALREADY_BELONG_TO_ANOTHER_ALLIANCE;
        }
        if (clan.getLevel() < LEAST_LEVEL) {
            return MessageKey.TO_CREATE_AN_ALLIANCE_YOUR_CLAN_MUST_BE_LEVEL_5_OR_HIGHER;
        }
        if (hasPenalty(clan, Clan.PENALTY_TYPE_DISSOLVE_ALLY)) {
            return MessageKey.YOU_CANNOT_CREATE_A_NEW_ALLIANCE_WITHIN_1_DAY_OF_DISSOLUTION;
        }
        if (hasPenalty(clan, Clan.PENALTY_TYPE_CLAN_LEAVED) || hasPenalty(clan, Clan.PENALTY_TYPE_CLAN_DISMISSED)) {
            return MessageKey
                    .A_CLAN_THAT_HAS_WITHDRAWN_OR_BEEN_EXPELLED_CANNOT_ENTER_INTO_AN_ALLIANCE_WITHIN_ONE_DAY_OF_WITHDRAWAL_OR_EXPULSION;
        }
        if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
            return MessageKey.AS_YOU_ARE_CURRENTLY_SCHEDULE_FOR_CLAN_DISSOLUTION_NO_ALLIANCE_CAN_BE_CREATED;
        }
        if (!Names.isPlain(name)) {
            return MessageKey.INCORRECT_ALLIANCE_NAME_PLEASE_TRY_AGAIN;
        }
        if ((name.length() > 16) || (name.length() < 2)) {
            return MessageKey.INCORRECT_LENGTH_FOR_AN_ALLIANCE_NAME;
        }
        return ClanTable.getInstance().isAllyExists(name) ? MessageKey.THAT_ALLIANCE_NAME_ALREADY_EXISTS : null;
    }

    /** Asked before the question and again after the answer; the inviter is told why not. */
    public static boolean mayInvite(Player inviter, Player target) {
        WorldPartition.assertOwner();
        final MessageShown refusal = refusalToInvite(inviter, target);
        if (refusal != null) {
            inviter.tell(refusal);
        }
        return refusal == null;
    }

    private static MessageShown refusalToInvite(Player inviter, Player target) {
        if (inviter.getClan() == null) {
            return MessageShown.of(MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION);
        }
        if (!leads(inviter)) {
            return MessageShown.of(MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS);
        }
        final Clan leading = inviter.getClan();
        if (hasPenalty(leading, Clan.PENALTY_TYPE_DISMISS_CLAN)) {
            return MessageShown.of(MessageKey.YOU_MAY_NOT_ACCEPT_ANY_CLAN_WITHIN_A_DAY_AFTER_EXPELLING_ANOTHER_CLAN);
        }
        if (inviter == target) {
            return MessageShown.of(MessageKey.YOU_CANNOT_ASK_YOURSELF_TO_APPLY_TO_A_CLAN);
        }
        final Clan clan = target.getClan();
        if (clan == null) {
            return MessageShown.of(MessageKey.THE_TARGET_MUST_BE_A_CLAN_MEMBER);
        }
        if (!target.isClanLeader()) {
            return MessageShown.builder(MessageKey.S1_IS_NOT_A_CLAN_LEADER)
                    .text(target.getName())
                    .build();
        }
        if (clan.getAllyId() != 0) {
            return MessageShown.builder(MessageKey.S1_CLAN_IS_ALREADY_A_MEMBER_OF_S2_ALLIANCE)
                    .text(clan.getName())
                    .text(clan.getAllyName())
                    .build();
        }
        if (hasPenalty(clan, Clan.PENALTY_TYPE_CLAN_LEAVED)) {
            return MessageShown.builder(
                            MessageKey
                                    .S1_CLAN_CANNOT_JOIN_THE_ALLIANCE_BECAUSE_ONE_DAY_HAS_NOT_YET_PASSED_SINCE_THEY_LEFT_ANOTHER_ALLIANCE)
                    .text(clan.getName())
                    .build();
        }
        if (hasPenalty(clan, Clan.PENALTY_TYPE_CLAN_DISMISSED)) {
            return MessageShown.of(
                    MessageKey
                            .A_CLAN_THAT_HAS_WITHDRAWN_OR_BEEN_EXPELLED_CANNOT_ENTER_INTO_AN_ALLIANCE_WITHIN_ONE_DAY_OF_WITHDRAWAL_OR_EXPULSION);
        }
        if (inviter.isInsideZone(ZoneId.SIEGE) && target.isInsideZone(ZoneId.SIEGE)) {
            return MessageShown.of(MessageKey.THE_OPPOSING_CLAN_IS_PARTICIPATING_IN_A_SIEGE_BATTLE);
        }
        if (leading.isAtWarWith(clan) || clan.isAtWarWith(leading)) {
            return MessageShown.of(
                    MessageKey
                            .YOU_MAY_NOT_ALLY_WITH_A_CLAN_YOU_ARE_CURRENTLY_AT_WAR_WITH_THAT_WOULD_BE_DIABOLICAL_AND_TREACHEROUS);
        }
        return ClanTable.getInstance().getClanAllies(leading.getId()).size()
                        >= GameSettings.CLAN.get().alliance().clans()
                ? MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_THE_LIMIT)
                : null;
    }

    /** @return {@code false} when the inviter may not take the clan of the player any more, and has been told why */
    public static boolean join(Player player, Player inviter) {
        WorldPartition.assertOwner();
        if (!mayInvite(inviter, player)) {
            return false;
        }
        final Clan clan = player.getClan();
        final Clan leading = inviter.getClan();
        enter(clan, leading.getId(), leading.getAllyName(), leading.getAllyCrestId());
        // The alliance may be too new to be stored itself.
        storeTogether(List.of(leading, clan));
        return true;
    }

    public static void leave(Player player) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        final MessageKey refusal = refusalToLeave(player, clan);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        exit(clan);
        clan.setAllyPenaltyExpiryTime(
                after(GameSettings.CLAN.get().alliance().joinAfterLeaving()), Clan.PENALTY_TYPE_CLAN_LEAVED);
        player.tell(MessageKey.YOU_HAVE_WITHDRAWN_FROM_THE_ALLIANCE);
    }

    private static MessageKey refusalToLeave(Player player, Clan clan) {
        if (clan == null) {
            return MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION;
        }
        if (!player.isClanLeader()) {
            return MessageKey.ONLY_THE_CLAN_LEADER_MAY_APPLY_FOR_WITHDRAWAL_FROM_THE_ALLIANCE;
        }
        if (clan.getAllyId() == 0) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_ALLIED_WITH_ANY_CLANS;
        }
        return leads(player) ? MessageKey.ALLIANCE_LEADERS_CANNOT_WITHDRAW : null;
    }

    public static void expel(Player player, String clanName) {
        WorldPartition.assertOwner();
        final Clan leading = player.getClan();
        final Clan clan = ClanTable.getInstance().getClanByName(clanName);
        final MessageKey refusal = refusalToExpel(player, leading, clan);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        exit(clan);
        final ClanSettings.Alliance alliance = GameSettings.CLAN.get().alliance();
        clan.setAllyPenaltyExpiryTime(after(alliance.joinAfterExpulsion()), Clan.PENALTY_TYPE_CLAN_DISMISSED);
        leading.setAllyPenaltyExpiryTime(after(alliance.acceptAfterExpelling()), Clan.PENALTY_TYPE_DISMISS_CLAN);
        storeTogether(List.of(leading, clan));
        player.tell(MessageKey.YOU_HAVE_SUCCEEDED_IN_EXPELLING_THE_CLAN);
    }

    private static MessageKey refusalToExpel(Player player, Clan leading, Clan clan) {
        if (leading == null) {
            return MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION;
        }
        if (leading.getAllyId() == 0) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_ALLIED_WITH_ANY_CLANS;
        }
        if (!leads(player)) {
            return MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS;
        }
        if (clan == null) {
            return MessageKey.THAT_CLAN_DOES_NOT_EXIST;
        }
        if (clan == leading) {
            return MessageKey.ALLIANCE_LEADERS_CANNOT_WITHDRAW;
        }
        return clan.getAllyId() == leading.getId() ? null : MessageKey.DIFFERENT_ALLIANCE;
    }

    public static void dissolve(Player player) {
        WorldPartition.assertOwner();
        final Clan leading = player.getClan();
        if ((leading == null) || (leading.getAllyId() == 0)) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_ALLIED_WITH_ANY_CLANS);
            return;
        }
        if (!leads(player)) {
            player.tell(MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS);
            return;
        }
        if (player.isInsideZone(ZoneId.SIEGE)) {
            player.tell(
                    MessageKey
                            .YOU_CANNOT_DISSOLVE_AN_ALLIANCE_WHILE_AN_AFFILIATED_CLAN_IS_PARTICIPATING_IN_A_SIEGE_BATTLE);
            return;
        }
        end(leading);
        leading.setAllyPenaltyExpiryTime(
                after(GameSettings.CLAN.get().alliance().createAfterDissolving()), Clan.PENALTY_TYPE_DISSOLVE_ALLY);
    }

    /**
     * Also when the leading clan itself is dissolved. All clans are without the alliance in one commit: a crash leaves none in
     * one that is gone.
     */
    public static void end(Clan leading) {
        WorldPartition.assertOwner();
        final List<Clan> clans = ClanTable.getInstance().getClanAllies(leading.getId());
        leading.broadcastToOnlineAllyMembers(MessageShown.of(MessageKey.THE_ALLIANCE_HAS_BEEN_DISSOLVED));
        // Before the alliance goes: the crest is cleared on every clan of it, so none keeps the id of a deleted crest.
        leading.changeAllyCrest(0, false);
        for (Clan clan : clans) {
            clan.setAllyId(0);
            clan.setAllyName(null);
        }
        tellChanged(clans);
        storeTogether(clans);
    }

    private static boolean leads(Player player) {
        final Clan clan = player.getClan();
        return player.isClanLeader() && (clan.getAllyId() == clan.getId());
    }

    private static void enter(Clan clan, int allianceId, String name, int crestId) {
        clan.setAllyId(allianceId);
        clan.setAllyName(name);
        clan.changeAllyCrest(crestId, true);
        tellChanged(List.of(clan));
    }

    private static void exit(Clan clan) {
        clan.setAllyId(0);
        clan.setAllyName(null);
        clan.changeAllyCrest(0, true);
        tellChanged(List.of(clan));
    }

    /** To everybody its members are of an alliance now, or of none any more, and to them the others are allies, or are not. */
    private static void tellChanged(List<Clan> clans) {
        clans.forEach(ClanWindows::tellChanged);
        clans.stream().flatMap(clan -> clan.getOnlineMembers(0).stream()).forEach(RelationUpdates::changedBothWays);
    }

    private static void storeTogether(List<Clan> clans) {
        final WriteBehind writeBehind = WorldPartition.writeBehind();
        writeBehind.move(() -> clans.forEach(clan -> writeBehind.join(clan.getPersistentId())));
    }

    private static boolean hasPenalty(Clan clan, int type) {
        return (clan.getAllyPenaltyType() == type) && (clan.getAllyPenaltyExpiryTime() > ClockBridge.wallMillis());
    }

    private static long after(Duration wait) {
        return ClockBridge.wallMillis() + wait.toMillis();
    }
}
