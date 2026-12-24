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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.partition.HeldRows;
import app.l2nx.highfive.partition.LoadedCharacters;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Members who leave their clan or are expelled from it, in the game or not. The rows of the clan and of the character
 * change in one commit, so a crash leaves the member in both or in neither.
 */
@Component
@SingleWriter
@RequiredArgsConstructor
public class ClanDepartures {
    private final CharacterRepository characterRepository;
    private final BackgroundQueries queries;

    /** @param joinPenaltyEndsAt epoch milliseconds, 0 for no penalty */
    public static void takeOut(Clan clan, Player player, long joinPenaltyEndsAt) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().move(() -> {
            clan.removeClanMember(player.getObjectId(), joinPenaltyEndsAt);
            WorldPartition.writeBehind().join(clan.getPersistentId());
            WorldPartition.writeBehind().join(player.getCharacterId());
        });
    }

    public void leave(Player player) {
        WorldPartition.assertOwner();
        final MessageKey refusal = ClanRules.refusalToLeave(player);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        final Clan clan = player.getClan();
        takeOut(clan, player, ClanRules.penaltyFromNow());
        clan.broadcastToOnlineMembers(MessageShown.builder(MessageKey.S1_HAS_WITHDRAWN_FROM_THE_CLAN)
                .text(player.getName())
                .build());
        clan.broadcastToOnlineMembers(new ClanMemberLeft(player.getName()));
        player.tell(MessageKey.YOU_HAVE_WITHDRAWN_FROM_THE_CLAN);
        if (player.getClanJoinExpiryTime() > ClockBridge.wallMillis()) {
            player.tell(
                    MessageKey
                            .AFTER_LEAVING_OR_HAVING_BEEN_DISMISSED_FROM_A_CLAN_YOU_MUST_WAIT_AT_LEAST_A_DAY_BEFORE_JOINING_ANOTHER_CLAN);
        }
    }

    /** The expeller is told what stands against it; for a name nobody in the clan has nothing happens. */
    public void expel(Player player, String memberName) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        // Before the hold: whoever has no right to expel must not keep others from being saved.
        final ClanMember member = expellableMember(player, clan == null ? null : clan.getClanMember(memberName));
        if (member == null) {
            return;
        }
        IdManager.getInstance()
                .findId(member.getObjectId())
                .ifPresent(memberId -> attempt(Expulsion.builder()
                        .expellerHandle(player.getObjectId())
                        .clanId(clan.getPersistentId())
                        .memberHandle(member.getObjectId())
                        .memberId(memberId)
                        .build()));
    }

    private void attempt(Expulsion expulsion) {
        final LoadedCharacters loaded = WorldPartition.loadedCharacters();
        loaded.whenLoaded(expulsion.memberId(), () -> {
            if (recheck(expulsion) == null) {
                return;
            }
            if (loaded.isBusy(expulsion.memberId())) {
                loaded.find(expulsion.memberId()).ifPresent(ClanDepartures::closeLoadingScreen);
            }
            loaded.whenSettled(expulsion.memberId(), () -> {
                final Player member = World.getPlayer(expulsion.memberHandle());
                if (member == null) {
                    expelAbsent(expulsion);
                } else {
                    expelInTheWorld(expulsion, member);
                }
            });
        });
    }

    // A client may stay there for ever, and until it enters or leaves nobody else writes the character.
    private static void closeLoadingScreen(Player member) {
        if (member.getClient() != null) {
            Disconnection.of(member)
                    .storeAndCloseWith(MessageShown.builder(MessageKey.CLAN_MEMBER_S1_HAS_BEEN_EXPELLED)
                            .text(member.getName())
                            .build());
        }
    }

    private static void expelInTheWorld(Expulsion expulsion, Player player) {
        final ClanMember member = recheck(expulsion);
        if (member == null) {
            return;
        }
        final Clan clan = member.getClan();
        final long penaltyEndsAt = ClanRules.penaltyFromNow();
        takeOut(clan, player, penaltyEndsAt);
        clan.setCharPenaltyExpiryTime(penaltyEndsAt);
        tellExpelled(expulsion, clan, player.getName());
        if (player.getClanJoinExpiryTime() > ClockBridge.wallMillis()) {
            player.tell(
                    MessageKey
                            .YOU_HAVE_RECENTLY_BEEN_DISMISSED_FROM_A_CLAN_YOU_ARE_NOT_ALLOWED_TO_JOIN_ANOTHER_CLAN_FOR_24_HOURS);
        }
    }

    private void expelAbsent(Expulsion expulsion) {
        HeldRows.change(
                queries,
                "Expulsion of character " + expulsion.memberId(),
                Set.of(expulsion.clanId(), expulsion.memberId()),
                () -> forgetAbsent(expulsion),
                // Only an error in the statements refuses them. A member who enters then is in no clan all the same.
                _ -> {});
    }

    private Runnable forgetAbsent(Expulsion expulsion) {
        if (WorldPartition.loadedCharacters().find(expulsion.memberId()).isPresent()) {
            // Has come meanwhile.
            WorldPartition.loop().execute(() -> attempt(expulsion));
            return null;
        }
        final ClanMember member = recheck(expulsion);
        if (member == null) {
            return null;
        }
        final Clan clan = member.getClan();
        final long penaltyEndsAt = ClanRules.penaltyFromNow();
        final Instant clanPenalty = Instant.ofEpochMilli(penaltyEndsAt);
        final Instant joinPenalty = member.getPledgeType() == Clan.SUBUNIT_ACADEMY ? null : clanPenalty;
        // Memory first: nobody may make them the leader while the commit runs.
        clan.forgetMember(member);
        clan.setCharPenaltyExpiryTime(penaltyEndsAt);
        tellExpelled(expulsion, clan, member.getName());
        return () ->
                characterRepository.expelFromClan(expulsion.memberId(), expulsion.clanId(), joinPenalty, clanPenalty);
    }

    /**
     * Asked again after every wait: the clan may be gone, the right taken away, the member no longer one.
     *
     * @return {@code null} when nobody is expelled any more
     */
    private static ClanMember recheck(Expulsion expulsion) {
        final Player expeller = World.getPlayer(expulsion.expellerHandle());
        final Clan clan = expeller == null ? null : expeller.getClan();
        return (clan != null) && clan.getPersistentId().equals(expulsion.clanId())
                ? expellableMember(expeller, clan.getClanMember(expulsion.memberHandle()))
                : null;
    }

    /** @return {@code null} without a member, and when something stands against it, which the expeller is told */
    private static ClanMember expellableMember(Player expeller, ClanMember member) {
        final MessageKey refusal = ClanRules.refusalToExpel(expeller, member);
        if (refusal != null) {
            expeller.tell(refusal);
            return null;
        }
        return member;
    }

    private static void tellExpelled(Expulsion expulsion, Clan clan, String memberName) {
        clan.broadcastToOnlineMembers(MessageShown.builder(MessageKey.CLAN_MEMBER_S1_HAS_BEEN_EXPELLED)
                .text(memberName)
                .build());
        final Player expeller = World.getPlayer(expulsion.expellerHandle());
        expeller.tell(MessageKey.YOU_HAVE_SUCCEEDED_IN_EXPELLING_THE_CLAN_MEMBER);
        expeller.tell(
                MessageKey
                        .AFTER_A_CLAN_MEMBER_IS_DISMISSED_FROM_A_CLAN_THE_CLAN_MUST_WAIT_AT_LEAST_A_DAY_BEFORE_ACCEPTING_A_NEW_MEMBER);
        clan.broadcastToOnlineMembers(new ClanMemberLeft(memberName));
    }

    @Builder(toBuilder = true)
    private record Expulsion(int expellerHandle, UUID clanId, int memberHandle, UUID memberId) {}
}
