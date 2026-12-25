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
package app.l2nx.highfive.clan.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.clan.view.AllianceInvited;
import app.l2nx.highfive.clan.view.AllianceShown;
import app.l2nx.highfive.clan.view.AllianceShown.AlliedClan;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AllianceCommandsTest {
    private static final int BEARS = 268_439_110;
    private static final int WOLVES = 268_439_111;
    private static final int CREST = 5;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    /** Leads the alliance. */
    private final Clan bears = clan(BEARS, "Bears", ann);
    /** Not in it yet. */
    private final Clan wolves = clan(WOLVES, "Wolves", bob);

    private final ClanTable clans = mock(ClanTable.class);
    private final int mostClansBefore = PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY;
    private final int daysBefore = PlayerConfig.ALT_ALLY_JOIN_DAYS_WHEN_LEAVED;
    private MockedStatic<ClanTable> table;
    private MockedStatic<RelationUpdates> relations;

    private static Clan clan(int handle, String name, Player leader) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(handle);
        when(clan.getPersistentId()).thenReturn(EntityIds.next());
        when(clan.getName()).thenReturn(name);
        when(clan.getLevel()).thenReturn(5);
        when(clan.getOnlineMembers(0)).thenReturn(List.of(leader));
        when(leader.getClan()).thenReturn(clan);
        when(leader.isClanLeader()).thenReturn(true);
        return clan;
    }

    @BeforeEach
    void bearsLeadAnAlliance() {
        PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY = 3;
        when(bears.getAllyId()).thenReturn(BEARS);
        when(bears.getAllyName()).thenReturn("Union");
        when(bears.getAllyCrestId()).thenReturn(CREST);
        when(clans.getClanByName("Bears")).thenReturn(bears);
        when(clans.getClanByName("Wolves")).thenReturn(wolves);
        when(clans.getClan(BEARS)).thenReturn(bears);
        when(clans.getClanAllies(BEARS)).thenReturn(List.of(bears));
        table = mockStatic(ClanTable.class);
        table.when(ClanTable::getInstance).thenReturn(clans);
        relations = mockStatic(RelationUpdates.class);
    }

    @AfterEach
    void leaveTheWorld() {
        PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY = mostClansBefore;
        PlayerConfig.ALT_ALLY_JOIN_DAYS_WHEN_LEAVED = daysBefore;
        relations.close();
        table.close();
        players.close();
    }

    private static <C extends Command> void send(ContextCommandHandler<Player, C> handler, Player player, C command) {
        WorldLoopExtension.runInPass(() -> handler.handle(player, command));
    }

    private void annInvitesBob() {
        send(new InviteToAllianceHandler(), ann, new InviteToAlliance(bob.getObjectId()));
    }

    private void bobAnswers(boolean accepted) {
        send(new AnswerAllianceInvitationHandler(), bob, new AnswerAllianceInvitation(accepted));
    }

    private void wolvesAreInIt() {
        when(wolves.getAllyId()).thenReturn(BEARS);
        when(clans.getClanAllies(BEARS)).thenReturn(List.of(bears, wolves));
    }

    private static void verifyOutOfIt(Clan clan, int times) {
        verify(clan, times(times)).setAllyId(0);
        verify(clan, times(times)).setAllyName(null);
    }

    private static boolean areStoredTogether(Clan clan) {
        return WorldPartition.writeBehind().isLinked(clan.getPersistentId());
    }

    @Test
    void acceptedInvitation_shouldBringTheClanIntoTheAllianceWithItsNameAndCrest() {
        annInvitesBob();
        verify(bob).tell(new AllianceInvited(ann.getObjectId(), "Ann", "Union"));

        final boolean together = WorldLoopExtension.callInPass(() -> {
            new AnswerAllianceInvitationHandler().handle(bob, new AnswerAllianceInvitation(true));
            return areStoredTogether(bears) && areStoredTogether(wolves);
        });

        assertThat(together).isTrue();
        verify(wolves).setAllyId(BEARS);
        verify(wolves).setAllyName("Union");
        verify(wolves).changeAllyCrest(CREST, true);
        relations.verify(() -> RelationUpdates.changedBothWays(bob));
        verify(bob).tell(MessageKey.YOU_HAVE_ACCEPTED_THE_ALLIANCE);
        verify(ann)
                .tell(ServerTextShown.builder(ServerText.CLAN_JOINED_ALLIANCE)
                        .text("Wolves")
                        .build());
    }

    @Test
    void refusedInvitation_shouldBeToldToBoth() {
        annInvitesBob();

        bobAnswers(false);

        verify(wolves, never()).setAllyId(anyInt());
        verify(bob).tell(MessageKey.NO_RESPONSE_YOUR_ENTRANCE_TO_THE_ALLIANCE_HAS_BEEN_CANCELLED);
        verify(ann).tell(MessageKey.NO_RESPONSE_INVITATION_TO_JOIN_AN_ALLIANCE_HAS_BEEN_CANCELLED);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "is in no clan, YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION",
        "leads no clan, THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS",
        "leads no alliance, THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS",
        "has expelled, YOU_MAY_NOT_ACCEPT_ANY_CLAN_WITHIN_A_DAY_AFTER_EXPELLING_ANOTHER_CLAN",
        "without a clan, THE_TARGET_MUST_BE_A_CLAN_MEMBER",
        "was expelled, A_CLAN_THAT_HAS_WITHDRAWN_OR_BEEN_EXPELLED_CANNOT_ENTER_INTO_AN_ALLIANCE_WITHIN_ONE_DAY_OF_WITHDRAWAL_OR_EXPULSION",
        "siege, THE_OPPOSING_CLAN_IS_PARTICIPATING_IN_A_SIEGE_BATTLE",
        "war, YOU_MAY_NOT_ALLY_WITH_A_CLAN_YOU_ARE_CURRENTLY_AT_WAR_WITH_THAT_WOULD_BE_DIABOLICAL_AND_TREACHEROUS",
        "its war, YOU_MAY_NOT_ALLY_WITH_A_CLAN_YOU_ARE_CURRENTLY_AT_WAR_WITH_THAT_WOULD_BE_DIABOLICAL_AND_TREACHEROUS",
        "full, YOU_HAVE_EXCEEDED_THE_LIMIT"
    })
    void invitation_shouldBeRefused_beforeTheQuestionAndAfterTheAnswer(String why, MessageKey refusal) {
        annInvitesBob();
        switch (why) {
            case "is in no clan" -> when(ann.getClan()).thenReturn(null);
            case "leads no clan" -> when(ann.isClanLeader()).thenReturn(false);
            case "leads no alliance" -> when(bears.getAllyId()).thenReturn(WOLVES);
            case "has expelled" -> penalty(bears, Clan.PENALTY_TYPE_DISMISS_CLAN);
            case "without a clan" -> when(bob.getClan()).thenReturn(null);
            case "was expelled" -> penalty(wolves, Clan.PENALTY_TYPE_CLAN_DISMISSED);
            case "siege" -> {
                when(ann.isInsideZone(ZoneId.SIEGE)).thenReturn(true);
                when(bob.isInsideZone(ZoneId.SIEGE)).thenReturn(true);
            }
            case "war" -> when(bears.isAtWarWith(wolves)).thenReturn(true);
            case "its war" -> when(wolves.isAtWarWith(bears)).thenReturn(true);
            default -> PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY = 1;
        }

        bobAnswers(true);
        annInvitesBob();

        verify(ann, times(2)).tell(MessageShown.of(refusal));
        verify(bob).tell(ServerText.INVITATION_NO_LONGER_VALID);
        verify(bob).tell(any(AllianceInvited.class));
        verify(wolves, never()).setAllyId(anyInt());
    }

    private static void penalty(Clan clan, int type) {
        when(clan.getAllyPenaltyType()).thenReturn(type);
        when(clan.getAllyPenaltyExpiryTime()).thenReturn(Long.MAX_VALUE);
    }

    @ParameterizedTest(name = "the clan leads the alliance: {0}, the player the clan: {1}")
    @CsvSource({"false, true, 1", "false, false, 0", "true, true, 0"})
    void leaving_shouldBeForTheLeaderOfAClanThatDoesNotLeadTheAlliance(
            boolean leadsTheAlliance, boolean leadsTheClan, int leaves) {
        wolvesAreInIt();
        // More days than milliseconds in an int.
        PlayerConfig.ALT_ALLY_JOIN_DAYS_WHEN_LEAVED = 30;
        final Player player = leadsTheAlliance ? ann : bob;
        when(player.isClanLeader()).thenReturn(leadsTheClan);

        send(new LeaveAllianceHandler(), player, new LeaveAlliance());

        verifyOutOfIt(leadsTheAlliance ? bears : wolves, leaves);
        final long endsAt = WorldLoopExtension.callInPass(ClockBridge::wallMillis) + TimeUnit.DAYS.toMillis(30);
        verify(wolves, times(leaves)).setAllyPenaltyExpiryTime(endsAt, Clan.PENALTY_TYPE_CLAN_LEAVED);
    }

    @Test
    void expulsion_shouldBeStoredForBothClansTogether() {
        wolvesAreInIt();

        final boolean together = WorldLoopExtension.callInPass(() -> {
            new ExpelFromAllianceHandler().handle(ann, new ExpelFromAlliance("Wolves"));
            return areStoredTogether(bears) && areStoredTogether(wolves);
        });

        assertThat(together).isTrue();
        verifyOutOfIt(wolves, 1);
        verifyOutOfIt(bears, 0);
        verify(bears).setAllyPenaltyExpiryTime(anyLong(), eq(Clan.PENALTY_TYPE_DISMISS_CLAN));
        verify(wolves).setAllyPenaltyExpiryTime(anyLong(), eq(Clan.PENALTY_TYPE_CLAN_DISMISSED));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "no leader, Wolves, THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS",
        "unknown, Foxes, THAT_CLAN_DOES_NOT_EXIST",
        "itself, Bears, ALLIANCE_LEADERS_CANNOT_WITHDRAW",
        "stranger, Wolves, DIFFERENT_ALLIANCE"
    })
    void expulsion_shouldBeRefused(String why, String clanName, MessageKey refusal) {
        when(ann.isClanLeader()).thenReturn(!why.equals("no leader"));

        send(new ExpelFromAllianceHandler(), ann, new ExpelFromAlliance(clanName));

        verify(ann).tell(refusal);
        verifyOutOfIt(wolves, 0);
        verifyOutOfIt(bears, 0);
    }

    @Test
    void dissolution_shouldBeStoredForAllClansTogether() {
        wolvesAreInIt();

        final boolean together = WorldLoopExtension.callInPass(() -> {
            new DissolveAllianceHandler().handle(ann, new DissolveAlliance());
            return areStoredTogether(bears) && areStoredTogether(wolves);
        });

        assertThat(together).isTrue();
        verifyOutOfIt(bears, 1);
        verifyOutOfIt(wolves, 1);
        verify(bears).changeAllyCrest(0, false);
        relations.verify(() -> RelationUpdates.changedBothWays(ann));
        relations.verify(() -> RelationUpdates.changedBothWays(bob));
        verify(bears).setAllyPenaltyExpiryTime(anyLong(), eq(Clan.PENALTY_TYPE_DISSOLVE_ALLY));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"another clan of it", "no leader", "siege"})
    void dissolution_shouldBeRefused(String why) {
        wolvesAreInIt();
        when(ann.isClanLeader()).thenReturn(!why.equals("no leader"));
        when(ann.isInsideZone(ZoneId.SIEGE)).thenReturn(why.equals("siege"));

        send(new DissolveAllianceHandler(), why.equals("another clan of it") ? bob : ann, new DissolveAlliance());

        verifyOutOfIt(bears, 0);
        verifyOutOfIt(wolves, 0);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "Pack, , true",
        "P, INCORRECT_LENGTH_FOR_AN_ALLIANCE_NAME, false",
        "Union, THAT_ALLIANCE_NAME_ALREADY_EXISTS, false"
    })
    void creation_shouldNeedAFreeName(String name, MessageKey refusal, boolean created) {
        when(clans.isAllyExists("Union")).thenReturn(true);

        WorldLoopExtension.runInPass(() -> Alliances.create(bob, name));

        verify(wolves, times(created ? 1 : 0)).setAllyId(WOLVES);
        verify(wolves, times(created ? 1 : 0)).setAllyName(name);
        if (refusal != null) {
            verify(bob).tell(refusal);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "no leader, ONLY_CLAN_LEADERS_MAY_CREATE_ALLIANCES",
        "in one, YOU_ALREADY_BELONG_TO_ANOTHER_ALLIANCE",
        "small, TO_CREATE_AN_ALLIANCE_YOUR_CLAN_MUST_BE_LEVEL_5_OR_HIGHER",
        "has dissolved one, YOU_CANNOT_CREATE_A_NEW_ALLIANCE_WITHIN_1_DAY_OF_DISSOLUTION",
        "has left one, A_CLAN_THAT_HAS_WITHDRAWN_OR_BEEN_EXPELLED_CANNOT_ENTER_INTO_AN_ALLIANCE_WITHIN_ONE_DAY_OF_WITHDRAWAL_OR_EXPULSION",
        "was expelled, A_CLAN_THAT_HAS_WITHDRAWN_OR_BEEN_EXPELLED_CANNOT_ENTER_INTO_AN_ALLIANCE_WITHIN_ONE_DAY_OF_WITHDRAWAL_OR_EXPULSION",
        "is being dissolved, AS_YOU_ARE_CURRENTLY_SCHEDULE_FOR_CLAN_DISSOLUTION_NO_ALLIANCE_CAN_BE_CREATED"
    })
    void creation_shouldBeRefused(String why, MessageKey refusal) {
        switch (why) {
            case "no leader" -> when(bob.isClanLeader()).thenReturn(false);
            case "in one" -> when(wolves.getAllyId()).thenReturn(BEARS);
            case "small" -> when(wolves.getLevel()).thenReturn(4);
            case "has dissolved one" -> penalty(wolves, Clan.PENALTY_TYPE_DISSOLVE_ALLY);
            case "has left one" -> penalty(wolves, Clan.PENALTY_TYPE_CLAN_LEAVED);
            case "was expelled" -> penalty(wolves, Clan.PENALTY_TYPE_CLAN_DISMISSED);
            default -> when(wolves.getDissolvingExpiryTime()).thenReturn(Long.MAX_VALUE);
        }

        WorldLoopExtension.runInPass(() -> Alliances.create(bob, "Pack"));

        verify(bob).tell(refusal);
        verify(wolves, never()).setAllyId(anyInt());
    }

    /** The clan has dissolved an alliance of its own: another one that ends the same day does not shorten its wait. */
    @Test
    void wait_shouldOutliveAnAllianceTheClanIsInMeanwhile() {
        penalty(wolves, Clan.PENALTY_TYPE_DISSOLVE_ALLY);
        annInvitesBob();
        bobAnswers(true);
        verify(wolves).setAllyId(BEARS);
        wolvesAreInIt();

        send(new DissolveAllianceHandler(), ann, new DissolveAlliance());

        verifyOutOfIt(wolves, 1);
        verify(wolves, never()).setAllyPenaltyExpiryTime(anyLong(), anyInt());
    }

    @Test
    void alliance_shouldBeShownWithItsClans() {
        wolvesAreInIt();
        when(bears.getLeaderName()).thenReturn("Ann");
        when(bears.getMembersCount()).thenReturn(10);
        when(bears.getOnlineMembersCount()).thenReturn(3);
        when(wolves.getLeaderName()).thenReturn("Bob");
        when(wolves.getMembersCount()).thenReturn(20);
        when(wolves.getOnlineMembersCount()).thenReturn(4);

        send(new ShowAllianceHandler(), bob, new ShowAlliance());

        verify(bob)
                .tell(new AllianceShown(
                        "Union",
                        "Bears",
                        "Ann",
                        List.of(new AlliedClan("Bears", 5, "Ann", 10, 3), new AlliedClan("Wolves", 5, "Bob", 20, 4))));
        verify(bob)
                .tell(MessageShown.builder(MessageKey.CONNECTION_S1_TOTAL_S2)
                        .number(7)
                        .number(30)
                        .build());
    }

    @Test
    void alliance_shouldNotBeShown_whenThereIsNone() {
        send(new ShowAllianceHandler(), bob, new ShowAlliance());

        verify(bob).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_ALLIED_WITH_ANY_CLANS);
        verify(bob, never()).tell(any(AllianceShown.class));
    }
}
