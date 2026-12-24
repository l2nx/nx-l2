/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00032_AnObviousLie.Q00032_AnObviousLie;
import app.l2nx.highfive.scripts.quests.Q00034_InSearchOfCloth.Q00034_InSearchOfCloth;
import app.l2nx.highfive.scripts.quests.Q00035_FindGlitteringJewelry.Q00035_FindGlitteringJewelry;
import app.l2nx.highfive.scripts.quests.Q00038_DragonFangs.Q00038_DragonFangs;
import app.l2nx.highfive.scripts.quests.Q00042_HelpTheUncle.Q00042_HelpTheUncle;
import app.l2nx.highfive.scripts.quests.Q00102_SeaOfSporesFever.Q00102_SeaOfSporesFever;
import app.l2nx.highfive.scripts.quests.Q00152_ShardsOfGolem.Q00152_ShardsOfGolem;
import app.l2nx.highfive.scripts.quests.Q00298_LizardmensConspiracy.Q00298_LizardmensConspiracy;
import app.l2nx.highfive.scripts.quests.Q00299_GatherIngredientsForPie.Q00299_GatherIngredientsForPie;
import app.l2nx.highfive.scripts.quests.Q00461_RumbleInTheBase.Q00461_RumbleInTheBase;
import app.l2nx.highfive.scripts.quests.Q00618_IntoTheFlame.Q00618_IntoTheFlame;
import app.l2nx.highfive.scripts.quests.Q00627_HeartInSearchOfPower.Q00627_HeartInSearchOfPower;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketCourse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Who has destroyed some of the trophies before they hand them over is sent back to the hunt, so it goes on. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LostTrophiesTest {
    private static final int PRAGA = 30333;
    private static final int REPORT = 7182;
    /** Fewer than any of the hunts asks for. */
    private static final int KILLS = 9;

    private static final Bag bag = spy(new Bag());

    private static List<Arguments> kill_shouldGiveTheTrophy_alsoAfterTheHunt() {
        return List.of(
                Arguments.of(new Q00042_HelpTheUncle(new PetTicketCourse(new Quests(), bag)), 3, 20068, 7548),
                Arguments.of(new Q00152_ShardsOfGolem(new Quests(), bag), 3, 20016, 1010),
                Arguments.of(new Q00035_FindGlitteringJewelry(new Quests(), bag), 3, 20135, 7162),
                Arguments.of(new Q00102_SeaOfSporesFever(new Quests(), bag), 3, 20013, 966),
                Arguments.of(new Q00618_IntoTheFlame(new Quests(), bag), 3, 21274, 7265),
                Arguments.of(new Q00032_AnObviousLie(new Quests(), bag), 4, 20135, 7166),
                Arguments.of(new Q00034_InSearchOfCloth(new Quests(), bag), 5, 20560, 7528),
                Arguments.of(new Q00038_DragonFangs(new Quests(), bag), 2, 21100, 7173),
                Arguments.of(new Q00038_DragonFangs(new Quests(), bag), 7, 21101, 7175),
                Arguments.of(new Q00299_GatherIngredientsForPie(new Quests(), bag), 2, 20934, 7138),
                Arguments.of(new Q00627_HeartInSearchOfPower(new Quests(), bag), 2, 21520, 7171));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void kill_shouldGiveTheTrophy_alsoAfterTheHunt(Script script, int stepAfterTheHunt, int monster, int trophy) {
        bag.takeAll(null, trophy);
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.startQuest(player, script.getClass().getSimpleName(), stepAfterTheHunt);

            play.kill(player, monster);

            assertThat(bag.content()).containsEntry(trophy, 1L);
        }
    }

    private static List<Arguments> kill_shouldGoToWhoNeedsTheTrophy_notToWhoHasThemAll() {
        return List.of(
                Arguments.of(new Q00035_FindGlitteringJewelry(new Quests(), bag), 2, 3, 20135, 7162),
                Arguments.of(new Q00298_LizardmensConspiracy(new Quests(), bag), 2, 2, 20922, 7183),
                Arguments.of(new Q00461_RumbleInTheBase(new Quests(), bag), 1, 1, 22780, 16382),
                Arguments.of(new Q00618_IntoTheFlame(new Quests(), bag), 2, 3, 21274, 7265));
    }

    /** The killer has them all, and waits or still hunts for another kind: nothing is drawn for them. */
    @ParameterizedTest(name = "{0}")
    @MethodSource
    void kill_shouldGoToWhoNeedsTheTrophy_notToWhoHasThemAll(
            Script script, int hunt, int stepOfTheKiller, int monster, int trophy) {
        bag.takeAll(null, trophy);
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player killer = play.player();
            final Player member = play.player();
            play.startQuest(killer, script.getClass().getSimpleName(), stepOfTheKiller);
            play.startQuest(member, script.getClass().getSimpleName(), hunt);
            doReturn(100L).when(bag).count(eq(killer), anyInt());
            final Party party = mock(Party.class);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                    .when(party)
                    .collectMembers(any());
            when(killer.getParty()).thenReturn(party);
            when(killer.isInParty()).thenReturn(true);

            for (int kill = 0; kill < KILLS; kill++) {
                play.kill(killer, monster);
            }

            assertThat(bag.content()).containsEntry(trophy, (long) KILLS);
        }
    }

    @Test
    void praga_shouldGiveAnotherReport_toWhoHasLostTheirs() {
        try (ScriptPlay play = new ScriptPlay(new Q00298_LizardmensConspiracy(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, "Q00298_LizardmensConspiracy", 1);

            play.talk(player, PRAGA);
            play.talk(player, PRAGA);

            assertThat(bag.content()).containsEntry(REPORT, 1L);
        }
    }
}
