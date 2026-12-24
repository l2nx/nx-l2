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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import java.util.concurrent.TimeUnit;

/** Who may come into a clan, leave it and be expelled from it. The rights are those of the rank at this moment. */
public final class ClanRules {
    private ClanRules() {}

    /** @param inviter in a clan; told what stands against it */
    public static boolean mayInvite(Player inviter, Player target, int subunit) {
        final Clan clan = inviter.getClan();

        if (!inviter.hasAccess(ClanAccess.INVITE_MEMBER)) {
            inviter.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return false;
        }

        if (inviter.getObjectId() == target.getObjectId()) {
            inviter.tell(MessageKey.YOU_CANNOT_ASK_YOURSELF_TO_APPLY_TO_A_CLAN);
            return false;
        }

        if (clan.getCharPenaltyExpiryTime() > ClockBridge.wallMillis()) {
            inviter.tell(
                    MessageKey
                            .AFTER_A_CLAN_MEMBER_IS_DISMISSED_FROM_A_CLAN_THE_CLAN_MUST_WAIT_AT_LEAST_A_DAY_BEFORE_ACCEPTING_A_NEW_MEMBER);
            return false;
        }

        if ((target.getClanId() != 0) || ClanFounding.getInstance().isFounding(target)) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_IS_ALREADY_A_MEMBER_OF_ANOTHER_CLAN);
            sm.text(target.getName());
            inviter.tell(sm.build());
            return false;
        }

        if (target.getClanJoinExpiryTime() > ClockBridge.wallMillis()) {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey.C1_CANNOT_JOIN_THE_CLAN_BECAUSE_ONE_DAY_HAS_NOT_YET_PASSED_SINCE_THEY_LEFT_ANOTHER_CLAN);
            sm.text(target.getName());
            inviter.tell(sm.build());
            return false;
        }

        if ((subunit != 0) && (clan.getSubunits().get(subunit) == null)) {
            inviter.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return false;
        }

        if (((target.getLevel() > 40) || (target.getPlayerClass().level() >= 2)) && (subunit == Clan.SUBUNIT_ACADEMY)) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.S1_DOES_NOT_MEET_THE_REQUIREMENTS_TO_JOIN_A_CLAN_ACADEMY);
            sm.text(target.getName());
            inviter.tell(sm.build());
            inviter.tell(
                    MessageKey
                            .TO_JOIN_A_CLAN_ACADEMY_CHARACTERS_MUST_BE_LEVEL_40_OR_BELOW_NOT_BELONG_ANOTHER_CLAN_AND_NOT_YET_COMPLETED_THEIR_2ND_CLASS_TRANSFER);
            return false;
        }

        final long members = clan.getMembers().stream()
                .filter(member -> member.getPledgeType() == subunit)
                .count();
        if (members >= mostMembers(clan, subunit)) {
            if (subunit == 0) {
                final MessageShownBuilder sm = MessageShown.builder(
                        MessageKey.S1_IS_FULL_AND_CANNOT_ACCEPT_ADDITIONAL_CLAN_MEMBERS_AT_THIS_TIME);
                sm.text(clan.getName());
                inviter.tell(sm.build());
            } else {
                inviter.tell(
                        MessageKey
                                .THE_ACADEMY_ROYAL_GUARD_ORDER_OF_KNIGHTS_IS_FULL_AND_CANNOT_ACCEPT_NEW_MEMBERS_AT_THIS_TIME);
            }

            return false;
        }

        return true;
    }

    private static int mostMembers(Clan clan, int subunit) {
        final int clanLevel = clan.getLevel();
        return switch (subunit) {
            case 0 ->
                switch (clanLevel) {
                    case 0 -> 10;
                    case 1 -> 15;
                    case 2 -> 20;
                    case 3 -> 30;
                    default -> 40;
                };
            case Clan.SUBUNIT_ACADEMY -> 20;
            case Clan.SUBUNIT_ROYAL1, Clan.SUBUNIT_ROYAL2 -> clanLevel >= 11 ? 30 : 20;
            default -> clan.getSubunits().get(subunit).isReinforced() ? 25 : 10;
        };
    }

    /** @return {@code null} when the player may leave their clan */
    static MessageKey refusalToLeave(Player player) {
        if (player.getClan() == null) {
            return MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION;
        }
        if (player.isClanLeader()) {
            return MessageKey.A_CLAN_LEADER_CANNOT_WITHDRAW_FROM_THEIR_OWN_CLAN;
        }
        return player.isInCombat() ? MessageKey.YOU_CANNOT_LEAVE_A_CLAN_WHILE_ENGAGED_IN_COMBAT : null;
    }

    /**
     * @param member {@code null} for a name nobody in the clan has
     * @return {@code null} when nothing stands against it
     */
    static MessageKey refusalToExpel(Player player, ClanMember member) {
        if (player.getClan() == null) {
            return MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION;
        }
        if (!player.hasAccess(ClanAccess.REMOVE_MEMBER)) {
            return MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT;
        }
        if (member == null) {
            return null;
        }
        if (member.getObjectId() == player.getObjectId()) {
            return MessageKey.YOU_CANNOT_DISMISS_YOURSELF;
        }
        if (member.getObjectId() == player.getClan().getLeaderId()) {
            return MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT;
        }
        return member.isOnline() && member.getPlayer().isInCombat()
                ? MessageKey.A_CLAN_MEMBER_MAY_NOT_BE_DISMISSED_DURING_COMBAT
                : null;
    }

    /**
     * @return when a penalty that begins now ends, in epoch milliseconds: until then whoever has left joins no clan, and a
     *     clan that has expelled takes nobody in
     */
    static long penaltyFromNow() {
        return ClockBridge.wallMillis() + TimeUnit.DAYS.toMillis(PlayerConfig.ALT_CLAN_JOIN_DAYS);
    }
}
