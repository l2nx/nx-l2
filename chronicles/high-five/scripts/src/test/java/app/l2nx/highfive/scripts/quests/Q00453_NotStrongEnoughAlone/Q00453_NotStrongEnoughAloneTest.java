/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00453_NotStrongEnoughAlone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10282_ToTheSeedOfAnnihilation.Q10282_ToTheSeedOfAnnihilation;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00453_NotStrongEnoughAloneTest {
    private static final String NAME = "Q00453_NotStrongEnoughAlone";
    private static final int KLEMIS = 32734;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final QuestProgress seed = mock(QuestProgress.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00453_NotStrongEnoughAlone(quests, bag));
        doReturn(seed).when(quests).of(any(), eq(Q10282_ToTheSeedOfAnnihilation.class));
        when(seed.isCompleted()).thenReturn(true);
        player = play.player();
        when(player.getLevel()).thenReturn(84);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the seed known: {1}")
    @CsvSource({"84, true, 32734-01.htm", "83, true, 32734-03.html", "84, false, 32734-03.html"})
    void klemis_shouldAskForAVeteran(int level, boolean knowsTheSeed, String page) {
        when(player.getLevel()).thenReturn(level);
        when(seed.isCompleted()).thenReturn(knowsTheSeed);

        play.talk(player, KLEMIS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    /** One kill of the ordinary monster of a kind, the others of its elite. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "32734-07.html, 2, 32734-11.html, 22746, 4, 15",
        "32734-08.html, 3, 32734-12.html, 22754, 3, 20",
        "32734-09.html, 4, 32734-13.html, 22760, 3, 20"
    })
    void region_shouldWantSoManyOfEachKind(
            String choice, int step, String reminder, int firstMonster, int kinds, int needed) {
        play.startQuest(player, NAME, 1);
        play.click(player, KLEMIS, choice);
        play.talk(player, KLEMIS);
        assertThat(step()).isEqualTo(step);

        for (int kind = 0; kind < kinds; kind++) {
            play.kill(player, firstMonster + kind);
            for (int kill = 2; kill <= needed; kill++) {
                assertThat(step()).isEqualTo(step);
                play.kill(player, firstMonster + kinds + kind);
            }
            if (kind < (kinds - 1)) {
                play.kill(player, firstMonster + kind);
            }
        }

        assertThat(step()).isEqualTo(5);
        verify(player)
                .tell(QuestKillsShown.builder()
                        .questId(453)
                        .kills(IntStream.range(0, kinds)
                                .mapToObj(kind -> QuestKillsShown.Kills.builder()
                                        .npcId(firstMonster + kind)
                                        .count(needed)
                                        .build())
                                .toList())
                        .build());
        assertThat(play.pagesOf(player)).containsExactly(choice, reminder);
    }

    @Test
    void region_shouldBeChosenOnce() {
        play.startQuest(player, NAME, 2);

        play.click(player, KLEMIS, "32734-08.html");

        assertThat(step()).isEqualTo(2);
    }

    @Test
    void kill_shouldCountForTheParty_eachInTheirOwnRegion() {
        final Player member = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(player, member)))
                .when(party)
                .collectMembers(any());
        when(player.getParty()).thenReturn(party);
        play.startQuest(player, NAME, 3);
        play.startQuest(member, NAME, 2);

        play.kill(player, 22746);

        verify(member).tell(any(QuestKillsShown.class));
        verify(player, never()).tell(any(QuestKillsShown.class));
    }

    @ParameterizedTest(name = "the roll {0}")
    @CsvSource({"0, 15815", "10, 15825", "11, 15634", "21, 15644"})
    void klemis_shouldPayOneOfTheRewards_andOnceADay(int roll, int reward) {
        play.startQuest(player, NAME, 5);

        whenRolling(roll, () -> play.talk(player, KLEMIS));
        play.talk(player, KLEMIS);

        assertThat(play.pagesOf(player)).containsExactly("32734-14.html", "32734-02.htm");
        assertThat(bag.content()).isEqualTo(Map.of(reward, 1L));
    }

    /** Every draw answers with this number. */
    private void whenRolling(int roll, Runnable action) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(anyInt())).thenReturn(roll);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            action.run();
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
