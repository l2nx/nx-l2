/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00230_TestOfTheSummoner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00230_TestOfTheSummonerTest {
    private static final String NAME = "Q00230_TestOfTheSummoner";
    private static final int LARA = 30063;
    private static final int GALATEA = 30634;
    private static final int MARK = 3336;
    private static final int ALMORS = 30635;
    private static final int PAKO = 27102;
    private static final int GIANT_FUNGUS = 20555;
    private static final int KARUL_BUGBEAR = 20600;
    private static final int REDSPORES = 3338;
    private static final int AMULET = 3337;
    private static final int FIRST_LIST = 3347;
    private static final int GALATEAS_LETTER = 3352;
    private static final int BEGINNERS_ARCANA = 3353;
    private static final int[] ALL_ARCANA_BUT_ALMORS = {3355, 3356, 3357, 3358, 3359};
    private static final int ALMORS_ARCANA = 3354;
    private static final int STARTING = 3360;
    private static final int IN_PROGRESS = 3361;
    private static final int FOUL = 3362;
    private static final int VICTORY = 3364;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private final Summon summon = mock(Summon.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00230_TestOfTheSummoner(quests, bag, ScriptPlay.timers(), spawns, ai, speech));
        player = play.player();
        when(summon.getObjectId()).thenReturn(77);
        world.when(() -> World.findObject(77)).thenReturn(summon);
        when(player.getSummon()).thenReturn(summon);
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
    }

    @Test
    void letter_shouldBecomeAList_atLara() {
        startedAt(1);
        bag.with(GALATEAS_LETTER, 1);

        play.click(player, LARA, "30063-02.html");

        assertThat(bag.content()).hasSize(1).doesNotContainKey(GALATEAS_LETTER);
        assertThat(progress().getCond()).isEqualTo(2);
    }

    @Test
    void secondList_shouldBeRefused_whileTheFirstIsOpen() {
        startedAt(3);
        bag.with(FIRST_LIST, 1);

        play.click(player, LARA, "30063-04.html");

        assertThat(bag.content()).containsOnlyKeys(FIRST_LIST);
        assertThat(play.pagesOf(player)).isEmpty();
    }

    @Test
    void kill_shouldGiveOnlyTheTrophiesOfTheList() {
        startedAt(2);
        bag.with(FIRST_LIST, 1);

        play.kill(player, GIANT_FUNGUS);
        play.kill(player, KARUL_BUGBEAR);

        assertThat(bag.content()).containsOnlyKeys(FIRST_LIST, REDSPORES).containsEntry(REDSPORES, 2L);
    }

    @Test
    void trophies_shouldBecomeArcana_whenTheListIsComplete() {
        startedAt(2);
        bag.with(FIRST_LIST, 1).with(REDSPORES, 30).with(AMULET, 30);

        play.talk(player, LARA);

        assertThat(bag.content()).containsOnlyKeys(BEGINNERS_ARCANA).containsEntry(BEGINNERS_ARCANA, 2L);
        assertThat(progress().getCond()).isEqualTo(3);
        assertThat(play.pagesOf(player)).containsExactly("30063-06.html");
    }

    @Test
    void trophies_shouldStay_whenOneIsMissing() {
        startedAt(2);
        bag.with(FIRST_LIST, 1).with(REDSPORES, 30).with(AMULET, 29);

        play.talk(player, LARA);

        assertThat(bag.content()).containsOnlyKeys(FIRST_LIST, REDSPORES, AMULET);
        assertThat(play.pagesOf(player)).containsExactly("30063-05.html");
    }

    @Test
    void challenge_shouldCostAnArcana() {
        startedAt(3);
        bag.with(BEGINNERS_ARCANA, 1).with(FOUL, 1);

        play.click(player, ALMORS, "30635-04.html");
        play.click(player, ALMORS, "30635-04.html");

        assertThat(bag.content()).containsOnlyKeys(STARTING);
        assertThat(play.pagesOf(player)).containsExactly("30635-04.html");
    }

    @Test
    void duel_shouldBeWon_whenTheSummonStruckAndTheOpponentDied() {
        startedAt(3);
        bag.with(STARTING, 1);
        final Attackable pako = play.npc(PAKO);

        play.attack(player, pako, true);
        assertThat(bag.content()).containsOnlyKeys(IN_PROGRESS);
        play.attack(player, pako, true);
        play.kill(player, pako);

        assertThat(bag.content()).containsOnlyKeys(VICTORY);
        verify(speech).say(pako, NpcStringId.WHHIISSHH);
        verify(speech).say(pako, NpcStringId.I_M_SORRY_LORD);
        verify(ai).attack(any(), any(), anyInt());
        verify(spawns, never()).despawn(any());
    }

    @Test
    void duel_shouldBeFoul_whenThePlayerStrikesToo() {
        startedAt(3);
        bag.with(STARTING, 1);
        final Attackable pako = play.npc(PAKO);

        play.attack(player, pako, true);
        play.attack(player, pako, false);

        assertThat(bag.content()).containsOnlyKeys(FOUL);
        verify(spawns).despawn(pako);
    }

    @Test
    void duel_shouldNotBegin_whenThePlayerStrikesFirst() {
        startedAt(3);
        bag.with(STARTING, 1);

        play.attack(player, play.npc(PAKO), false);

        assertThat(bag.content()).containsOnlyKeys(STARTING);
    }

    @Test
    void opponent_shouldStay_whileItsChallengerLives_andLeaveAfterTwoMinutes() {
        startedAt(3);
        final Attackable pako = play.npc(PAKO);
        play.attack(player, pako, true);

        play.pass(Duration.ofSeconds(119));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(pako);
    }

    @Test
    void opponent_shouldLeave_whenItsChallengerIsDead() {
        startedAt(3);
        final Attackable pako = play.npc(PAKO);
        play.attack(player, pako, true);
        doReturn(true).when(summon).isDead();

        play.pass(Duration.ofSeconds(5));

        verify(spawns).despawn(pako);
    }

    @Test
    void lastArcana_shouldSendThePlayerBack() {
        startedAt(3);
        bag.with(VICTORY, 1);
        for (int arcana : ALL_ARCANA_BUT_ALMORS) {
            bag.with(arcana, 1);
        }

        play.talk(player, ALMORS);

        assertThat(bag.content()).containsKey(ALMORS_ARCANA).doesNotContainKey(VICTORY);
        assertThat(progress().getCond()).isEqualTo(4);
        assertThat(play.pagesOf(player)).containsExactly("30635-07.html");
    }

    @Test
    void listFinishedAfterTheLastDuel_shouldNotSendThePlayerBackToTheDuels() {
        startedAt(4);
        holdAllArcana();
        bag.with(FIRST_LIST, 1).with(REDSPORES, 30).with(AMULET, 30);

        play.talk(player, LARA);

        assertThat(progress().getCond()).isEqualTo(4);
    }

    @Test
    void reward_shouldBeGivenForTheArcana_whateverTheStepSays() {
        startedAt(3);
        holdAllArcana();

        play.talk(player, GALATEA);

        assertThat(progress().isCompleted()).isTrue();
        assertThat(bag.content()).containsEntry(MARK, 1L).containsEntry(Inventory.ADENA_ID, 300_960L);
        assertThat(play.pagesOf(player)).containsExactly("30634-12.html");
    }

    private void holdAllArcana() {
        bag.with(ALMORS_ARCANA, 1);
        for (int arcana : ALL_ARCANA_BUT_ALMORS) {
            bag.with(arcana, 1);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private QuestState progress() {
        return WorldLoopExtension.callInPass(() -> player.getQuestState(NAME));
    }
}
