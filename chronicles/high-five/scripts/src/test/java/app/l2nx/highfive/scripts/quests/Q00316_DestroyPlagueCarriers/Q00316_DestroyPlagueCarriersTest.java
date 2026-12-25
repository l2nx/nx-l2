/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00316_DestroyPlagueCarriers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00316_DestroyPlagueCarriersTest {
    private static final String NAME = "Q00316_DestroyPlagueCarriers";
    private static final int ELLENIA = 30155;
    private static final int VAROOL_FOULCLAW = 27020;
    private static final int WERERAT_FANG = 1042;
    private static final int FOULCLAW_FANG = 1043;

    private final Bag bag = spy(new Bag());
    private final Speech speech = mock(Speech.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00316_DestroyPlagueCarriers(new Quests(), bag, speech));
        player = play.player();
        be(Race.ELF, 18);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"HUMAN, 18, 30155-00.htm", "ELF, 17, 30155-02.htm", "ELF, 18, 30155-03.htm"})
    void ellenia_shouldAskElves_fromLevel18(Race race, int level, String page) {
        be(race, level);

        play.talk(player, ELLENIA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20040, 1042, 12", "20047, 1042, 12", "27020, 1043, 1"})
    void fang_shouldComeWithEachDeath_andOnlyOneOfVarool(int monster, int fang, long afterTwelve) {
        play.startQuest(player, NAME, 1);

        for (int kill = 0; kill < 12; kill++) {
            play.kill(player, monster);
        }

        assertThat(bag.content()).isEqualTo(Map.of(fang, afterTwelve));
        assertThat(bag.chanceOf(fang)).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "{0} fangs of wererats, {1} of Varool")
    @CsvSource({"1, 0, 30", "9, 0, 270", "10, 0, 5300", "0, 1, 10000", "8, 1, 10240", "9, 1, 15270"})
    void ellenia_shouldPayByTheFang_andMoreForTen(long wererats, long foulclaws, long adena) {
        play.startQuest(player, NAME, 1);
        if (wererats > 0) {
            bag.with(WERERAT_FANG, wererats);
        }
        if (foulclaws > 0) {
            bag.with(FOULCLAW_FANG, foulclaws);
        }

        play.talk(player, ELLENIA);
        play.talk(player, ELLENIA);

        assertThat(play.pagesOf(player)).containsExactly("30155-07.html", "30155-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
    }

    @Test
    void contract_shouldEnd_andBeOfferedAgain() {
        play.click(player, ELLENIA, "30155-04.htm");
        play.click(player, ELLENIA, "30155-09.html");
        play.click(player, ELLENIA, "30155-08.html");
        play.click(player, ELLENIA, "30155-08.html");
        play.talk(player, ELLENIA);

        assertThat(play.pagesOf(player))
                .containsExactly("30155-04.htm", "30155-09.html", "30155-08.html", "30155-03.htm");
    }

    @Test
    void fangOfVarool_shouldGoToThePartyMemberWhoLacksIt() {
        final Player killer = play.player();
        final Player stranger = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, stranger, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(killer, NAME, 1);
        play.startQuest(player, NAME, 1);
        doReturn(true).when(bag).has(killer, FOULCLAW_FANG);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, VAROOL_FOULCLAW);
            bag.takeAll(player, FOULCLAW_FANG);
        }

        verify(bag, times(10))
                .collect(
                        eq(player),
                        any(),
                        eq(FOULCLAW_FANG),
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        anyDouble(),
                        anyBoolean());
        verify(bag, never())
                .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(stranger), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @Test
    void varool_shouldCryOut_atTheFirstBlowOfHisLife_whoeverStrikes() {
        final Attackable varool = play.npc(VAROOL_FOULCLAW);
        final Attackable nextVarool = play.npc(VAROOL_FOULCLAW);

        play.attack(player, varool, false);
        play.attack(player, varool, false);
        play.attack(player, nextVarool, true);

        verify(speech).say(varool, NpcStringId.WHY_DO_YOU_OPPRESS_US_SO);
        verify(speech).say(nextVarool, NpcStringId.WHY_DO_YOU_OPPRESS_US_SO);
    }

    private void be(Race race, int level) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);
    }
}
