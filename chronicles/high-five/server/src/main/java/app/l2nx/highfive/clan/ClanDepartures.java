/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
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
import app.l2nx.highfive.partition.LoadedCharacters;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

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
                        .pauses(ScheduledRetry.pauses())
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
                    holdAndExpel(expulsion);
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

    private void holdAndExpel(Expulsion expulsion) {
        final Runnable again = () -> attempt(expulsion);
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        for (UUID id : expulsion.held()) {
            if (inFlight.isInFlight(id)) {
                inFlight.whenIdle(id, again);
                return;
            }
        }
        WorldPartition.writeBehind()
                .hold(
                        expulsion.held(),
                        () -> expelAbsent(expulsion),
                        // The clan waits in a group of saves, or a save has failed.
                        () -> WorldPartition.loop()
                                .schedule(again, expulsion.pauses().nextBackOff(), TimeUnit.MILLISECONDS));
    }

    // Whoever enters as the member now has their rows read after the hold.
    private void expelAbsent(Expulsion expulsion) {
        final Instant clanPenalty;
        final Instant joinPenalty;
        try {
            final ClanMember member = recheck(expulsion);
            if (member == null) {
                WorldPartition.writeBehind().end(expulsion.held());
                return;
            }
            final Clan clan = member.getClan();
            final long penaltyEndsAt = ClanRules.penaltyFromNow();
            clanPenalty = Instant.ofEpochMilli(penaltyEndsAt);
            joinPenalty = member.getPledgeType() == Clan.SUBUNIT_ACADEMY ? null : clanPenalty;
            // Memory first: nobody may make them the leader while the commit runs.
            clan.forgetMember(member);
            clan.setCharPenaltyExpiryTime(penaltyEndsAt);
            tellExpelled(expulsion, clan, member.getName());
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            WorldPartition.writeBehind().end(expulsion.held());
            throw e;
        }
        queries.runUntilCommitted(
                "Expulsion of character " + expulsion.memberId(),
                () -> {
                    characterRepository.expelFromClan(
                            expulsion.memberId(), expulsion.clanId(), joinPenalty, clanPenalty);
                    return expulsion;
                },
                WorldPartition::offer,
                ClanDepartures::committed,
                // Only an error in the statements comes here. A member who enters then is in no clan all the same.
                refusal -> WorldPartition.writeBehind().end(expulsion.held()));
    }

    // The clan still takes its rows for those from before the commit. Saved at once, it learns of them before anybody
    // can set one back to what it was, which would not be written: a leader of a subunit who has returned.
    private static void committed(Expulsion expulsion) {
        final WriteBehind writeBehind = WorldPartition.writeBehind();
        writeBehind.end(expulsion.held());
        if (writeBehind.find(expulsion.clanId()).isPresent()) {
            writeBehind.save(expulsion.clanId(), CommitMode.PERIODIC, _ -> {});
        }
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
    private record Expulsion(
            int expellerHandle, UUID clanId, int memberHandle, UUID memberId, BackOffExecution pauses) {
        Set<UUID> held() {
            return Set.of(clanId, memberId);
        }
    }
}
