/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00111_ElrokianHuntersProof.Q00111_ElrokianHuntersProof;
import app.l2nx.highfive.scripts.quests.Q00117_TheOceanOfDistantStars.Q00117_TheOceanOfDistantStars;
import app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir.Q00235_MimirsElixir;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** What a player has destroyed on the way comes back, once, and only while the quest still needs it. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LostOnLongErrandsTest {
    /** Enough that the killer would be drawn, who has three lots of four. */
    private static final int KILLS = 9;

    private static final Bag bag = spy(new Bag());
    private static final Quests quests = new Quests();

    @BeforeEach
    void emptyTheBag() {
        bag.takeAll(
                null,
                bag.content().keySet().stream().mapToInt(Integer::intValue).toArray());
    }

    private static Script elrokianHuntersProof() {
        return new Q00111_ElrokianHuntersProof(quests, bag);
    }

    private static Script oceanOfDistantStars() {
        return new Q00117_TheOceanOfDistantStars(quests, bag);
    }

    private static Script mimirsElixir() {
        return new Q00235_MimirsElixir(quests, bag, mock(Casting.class));
    }

    private static List<Arguments> giver_shouldGiveTheItemAgain_butOnlyOne() {
        return List.of(
                Arguments.of(elrokianHuntersProof(), 6, 32113, 8769),
                Arguments.of(elrokianHuntersProof(), 12, 32115, 8773),
                Arguments.of(oceanOfDistantStars(), 5, 32076, 8488),
                Arguments.of(oceanOfDistantStars(), 6, 32076, 8488),
                Arguments.of(oceanOfDistantStars(), 7, 32076, 8488),
                Arguments.of(oceanOfDistantStars(), 8, 32076, 8488),
                Arguments.of(oceanOfDistantStars(), 9, 32076, 8488),
                Arguments.of(mimirsElixir(), 5, 30718, 6321),
                Arguments.of(mimirsElixir(), 6, 30718, 6321),
                Arguments.of(mimirsElixir(), 7, 30718, 6321),
                Arguments.of(mimirsElixir(), 6, 30721, 5905),
                Arguments.of(mimirsElixir(), 7, 30721, 5905),
                Arguments.of(mimirsElixir(), 8, 30721, 5905),
                Arguments.of(mimirsElixir(), 8, 31149, 6319));
    }

    @ParameterizedTest(name = "{0}, step {1}: the item {3}")
    @MethodSource
    void giver_shouldGiveTheItemAgain_butOnlyOne(Script script, int step, int giver, int item) {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.startQuest(player, script.getClass().getSimpleName(), step);

            play.talk(player, giver);
            play.talk(player, giver);

            assertThat(bag.content()).containsEntry(item, 1L).hasSize(1);
            assertThat(play.stepOf(player, script.getClass().getSimpleName())).isEqualTo(step);
        }
    }

    private static List<Arguments> giver_shouldGiveNothing_onceTheItemIsHandedOver() {
        return List.of(
                Arguments.of(elrokianHuntersProof(), 7, 32113),
                Arguments.of(oceanOfDistantStars(), 10, 32076),
                Arguments.of(mimirsElixir(), 8, 30718));
    }

    @ParameterizedTest(name = "{0}, step {1}")
    @MethodSource
    void giver_shouldGiveNothing_onceTheItemIsHandedOver(Script script, int step, int giver) {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.startQuest(player, script.getClass().getSimpleName(), step);

            play.talk(player, giver);

            assertThat(bag.content()).isEmpty();
        }
    }

    private static List<Arguments> kill_shouldGiveTheTrophy_alsoAfterTheHunt() {
        return List.of(
                Arguments.of(elrokianHuntersProof(), 5, 22196, 8768),
                Arguments.of(elrokianHuntersProof(), 11, 22200, 8770),
                Arguments.of(oceanOfDistantStars(), 8, 22023, 8495),
                Arguments.of(mimirsElixir(), 4, 20965, 6322),
                Arguments.of(mimirsElixir(), 7, 21090, 6318));
    }

    @ParameterizedTest(name = "{0}, step {1}")
    @MethodSource
    void kill_shouldGiveTheTrophy_alsoAfterTheHunt(Script script, int stepAfterTheHunt, int monster, int trophy) {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.startQuest(player, script.getClass().getSimpleName(), stepAfterTheHunt);

            play.kill(player, monster);

            assertThat(bag.content()).containsEntry(trophy, 1L).hasSize(1);
            assertThat(play.stepOf(player, script.getClass().getSimpleName())).isEqualTo(stepAfterTheHunt);
        }
    }

    private static List<Arguments> kill_shouldGoToWhoNeedsTheTrophy_notToWhoHasThemAll() {
        return List.of(
                Arguments.of(elrokianHuntersProof(), 4, 5, 22196, 8768),
                Arguments.of(elrokianHuntersProof(), 10, 10, 22200, 8770),
                Arguments.of(oceanOfDistantStars(), 7, 8, 22023, 8495),
                Arguments.of(mimirsElixir(), 3, 4, 20965, 6322),
                Arguments.of(mimirsElixir(), 6, 7, 21090, 6318));
    }

    /** The killer has them all, and waits or still hunts for another kind: nothing is drawn for them. */
    @ParameterizedTest(name = "{0}, step {1}")
    @MethodSource
    void kill_shouldGoToWhoNeedsTheTrophy_notToWhoHasThemAll(
            Script script, int hunt, int stepOfTheKiller, int monster, int trophy) {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player killer = play.player();
            final Player member = play.player();
            play.startQuest(killer, script.getClass().getSimpleName(), stepOfTheKiller);
            play.startQuest(member, script.getClass().getSimpleName(), hunt);
            doReturn(100L).when(bag).count(killer, trophy);
            doReturn(true).when(bag).has(killer, trophy);
            final Party party = mock(Party.class);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                    .when(party)
                    .collectMembers(any());
            when(killer.getParty()).thenReturn(party);

            for (int kill = 0; kill < KILLS; kill++) {
                play.kill(killer, monster);
            }

            verify(bag, never())
                    .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
            verify(bag, atLeastOnce())
                    .collect(eq(member), any(), eq(trophy), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        }
    }
}
