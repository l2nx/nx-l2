/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Three members of one party: the killer and a friend have the quest, a stranger does not. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestKillTest {
    private static final int GIVER = 1;
    private static final int BY_KILLER = 2;
    private static final int BY_RANDOM_MEMBER = 3;
    private static final int BY_EVERY_MEMBER = 4;
    private static final int BY_EVERY_RAID_MEMBER = 5;
    private static final int BY_RANDOM_MEMBER_WITH_ONE_LOT = 6;
    private static final int BY_RAID_ONLY = 7;
    private static final int BY_A_FRIEND_WITH_ONE_LOT = 8;
    private static final int BY_ALL_TOGETHER = 9;
    private static final int REACH = 8_000;

    private final List<Player> credited = new ArrayList<>();
    private final List<List<Player>> together = new ArrayList<>();
    private ScriptPlay play;
    private Player killer;
    private Player friend;
    private Player stranger;

    @BeforeEach
    void aPartyOnTheHunt() {
        play = new ScriptPlay(new Hunt());
        killer = play.player();
        friend = play.player();
        stranger = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, friend, stranger)))
                .when(party)
                .collectMembers(any());
        for (Player member : List.of(killer, friend, stranger)) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
        play.click(killer, GIVER, "start.htm");
        play.click(friend, GIVER, "start.htm");
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void byKiller_shouldCreditTheKillerOnly() {
        play.kill(killer, BY_KILLER);
        play.kill(stranger, BY_KILLER);

        assertThat(credited).containsExactly(killer);
    }

    @Test
    void byKiller_shouldCreditNobody_whenTheKillerHasLeftTheGame() {
        when(killer.isOnline()).thenReturn(false);

        play.kill(killer, BY_KILLER);

        assertThat(credited).isEmpty();
    }

    @Test
    void byKiller_shouldCreditNobody_whenTheKillerIsInAnotherInstance() {
        when(killer.getInstanceId()).thenReturn(7);

        play.kill(killer, BY_KILLER);

        assertThat(credited).isEmpty();
    }

    @Test
    void byRandomMember_shouldCreditOneOfThoseAtTheStep() {
        for (int i = 0; i < 20; i++) {
            play.kill(stranger, BY_RANDOM_MEMBER);
        }

        assertThat(credited).hasSize(20).containsOnly(killer, friend);
    }

    @Test
    void byRandomMemberWithKillerLots_shouldDrawTheKillerLessOften_withOneLot() {
        for (int i = 0; i < 1_000; i++) {
            play.kill(killer, BY_RANDOM_MEMBER);
        }
        final long withThreeLots = credited.stream().filter(killer::equals).count();
        credited.clear();
        for (int i = 0; i < 1_000; i++) {
            play.kill(killer, BY_RANDOM_MEMBER_WITH_ONE_LOT);
        }

        assertThat(withThreeLots).isBetween(700L, 800L);
        assertThat(credited.stream().filter(killer::equals).count()).isBetween(450L, 550L);
    }

    @Test
    void byRandomMemberWithKillerLots_shouldDrawOnlyAmongThoseWhoMeetTheCondition() {
        for (int i = 0; i < 20; i++) {
            play.kill(killer, BY_A_FRIEND_WITH_ONE_LOT);
        }

        assertThat(credited).hasSize(20).containsOnly(friend);
    }

    @Test
    void byRandomMember_shouldCreditNobody_whenTheDrawFallsOnAMemberTooFarAway() {
        when(friend.getX()).thenReturn(50_000);

        for (int i = 0; i < 100; i++) {
            play.kill(stranger, BY_RANDOM_MEMBER);
        }

        assertThat(credited).containsOnly(killer).hasSizeBetween(20, 80);
    }

    @Test
    void byEveryMember_shouldCreditAllAtTheStep() {
        play.kill(stranger, BY_EVERY_MEMBER);

        assertThat(credited).containsExactly(killer, friend);
    }

    @Test
    void runTogether_shouldAnswerOnceForAllOfThem_andNotForNobody() {
        play.kill(stranger, BY_ALL_TOGETHER);
        assertThat(together).containsExactly(List.of(killer, friend));

        play.click(killer, GIVER, "give up");
        play.click(friend, GIVER, "give up");
        play.kill(stranger, BY_ALL_TOGETHER);
        assertThat(together).hasSize(1);
    }

    @Test
    void byEveryMember_shouldLeaveOutAMemberTooFarAway_butNotTheKiller() {
        when(killer.getX()).thenReturn(50_000);
        when(friend.getX()).thenReturn(50_000);

        play.kill(killer, BY_EVERY_MEMBER);

        assertThat(credited).containsExactly(killer);
    }

    @Test
    void byRaidOnly_shouldCreditTheWholeChannel_inTheReachOfTheRaid() {
        final Player ofAnotherParty = play.player();
        final Player tooFar = play.player();
        play.click(ofAnotherParty, GIVER, "start.htm");
        play.click(tooFar, GIVER, "start.htm");
        when(ofAnotherParty.getX()).thenReturn(REACH);
        when(tooFar.getX()).thenReturn(REACH + 1);
        joinAChannel(List.of(killer, friend, stranger, ofAnotherParty, tooFar));

        play.kill(killer, BY_RAID_ONLY);

        assertThat(credited).containsExactly(killer, friend, ofAnotherParty);
    }

    @Test
    void byRaidOnly_shouldCreditNobody_withoutAParty() {
        when(killer.getParty()).thenReturn(null);
        when(killer.isInParty()).thenReturn(false);

        play.kill(killer, BY_RAID_ONLY);
        assertThat(credited).isEmpty();
        play.kill(killer, BY_EVERY_RAID_MEMBER);
        assertThat(credited).containsExactly(killer);
    }

    @Test
    void byEveryRaidMember_shouldCreditEachOfAHundredOnce_inTurn_alsoWhoHasWalkedAway() {
        final List<Player> raid = raidOf(100);

        try (BusyMassWork crowd = new BusyMassWork()) {
            play.kill(killer, BY_EVERY_RAID_MEMBER);
            assertThat(credited).isEmpty();
            when(friend.getX()).thenReturn(REACH + 1);
            crowd.end();
        }

        assertThat(credited).containsExactlyElementsOf(raid);
    }

    @Test
    void byEveryRaidMember_shouldPassOverWhoGaveTheQuestUp_beforeTheirTurn() {
        final List<Player> raid = raidOf(10);

        try (BusyMassWork crowd = new BusyMassWork()) {
            play.kill(killer, BY_EVERY_RAID_MEMBER);
            play.click(friend, GIVER, "give up");
            crowd.end();
        }

        assertThat(credited).hasSize(9).doesNotContain(friend).isSubsetOf(raid);
    }

    @Test
    void byEveryRaidMember_shouldCreditTheParty_withoutAChannel() {
        play.kill(killer, BY_EVERY_RAID_MEMBER);

        assertThat(credited).containsExactly(killer, friend);
    }

    /** All of them on the quest. */
    private List<Player> raidOf(int count) {
        final List<Player> raid = new ArrayList<>(List.of(killer, friend));
        while (raid.size() < count) {
            final Player member = play.player();
            play.click(member, GIVER, "start.htm");
            raid.add(member);
        }
        joinAChannel(raid);
        return raid;
    }

    private void joinAChannel(List<Player> members) {
        final CommandChannel channel = mock(CommandChannel.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(channel)
                .collectMembers(any());
        final Party party = killer.getParty();
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
    }

    private final class Hunt implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = new Quests().define(on, 1);
            quest.start(GIVER).offer("offer.htm").accept("start.htm");
            quest.link(GIVER, "give up")
                    .atAnyStep()
                    .run(click -> click.progress().drop());
            quest.kill(BY_KILLER).atStep(1).byKiller().run(kill -> credited.add(kill.player()));
            quest.kill(BY_RANDOM_MEMBER).atStep(1).byRandomMember().run(kill -> credited.add(kill.player()));
            quest.kill(BY_RANDOM_MEMBER_WITH_ONE_LOT)
                    .atStep(1)
                    .byRandomMemberWithKillerLots(1)
                    .run(kill -> credited.add(kill.player()));
            quest.kill(BY_A_FRIEND_WITH_ONE_LOT)
                    .atStep(1)
                    .byRandomMemberWithKillerLots(1, member -> member != killer)
                    .run(kill -> credited.add(kill.player()));
            quest.kill(BY_ALL_TOGETHER)
                    .atStep(1)
                    .byEveryMember()
                    .runTogether(kills ->
                            together.add(kills.stream().map(QuestKill::player).toList()));
            quest.kill(BY_RAID_ONLY).atAnyStep().byRaidOnly(REACH).run(kill -> credited.add(kill.player()));
            quest.kill(BY_EVERY_RAID_MEMBER).atAnyStep().byEveryRaidMember().run(kill -> credited.add(kill.player()));
            quest.kill(BY_EVERY_MEMBER).atAnyStep().byEveryMember().run(kill -> credited.add(kill.player()));
        }
    }
}
