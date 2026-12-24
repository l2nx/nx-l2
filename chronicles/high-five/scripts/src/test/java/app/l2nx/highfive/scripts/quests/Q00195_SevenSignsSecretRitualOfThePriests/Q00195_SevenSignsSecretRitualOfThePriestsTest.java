/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00195_SevenSignsSecretRitualOfThePriests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The record of the quests knows no transformed player. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00195_SevenSignsSecretRitualOfThePriestsTest {
    private static final String NAME = "Q00195_SevenSignsSecretRitualOfThePriests";
    private static final int RAYMOND = 30289;
    private static final int IASON_HEINE = 30969;
    private static final int PASSWORD_ENTRY_DEVICE = 32577;
    private static final int SHELF = 32580;
    private static final int IDENTITY_CARD = 13822;
    private static final int SHUNAIMANS_CONTRACT = 13823;
    private static final int SHAPE_OF_A_GUARD = 113;
    private static final SkillHolder TRANSFORMATION = new SkillHolder(6204, 1);
    private static final int BECOME_A_GUARD = 2;
    private static final int STEAL_THE_CONTRACT = 3;
    private static final int DELIVER_THE_CONTRACT = 4;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Casting casting = mock(Casting.class);
    private final Movements movements = mock(Movements.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00195_SevenSignsSecretRitualOfThePriests(quests, bag, casting, movements));
        player = play.player();
        when(player.getLevel()).thenReturn(79);
    }

    @AfterEach
    void close() {
        play.close();
    }

    private void becomeAGuard() {
        final Transform guard = mock(Transform.class);
        when(guard.getId()).thenReturn(SHAPE_OF_A_GUARD);
        WorldLoopExtension.runInPass(() -> Shapes.set(player, guard));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void raymond_shouldSendTheGuardOff_alsoWhoStillHasTheShape(boolean transformed) {
        bag.with(IDENTITY_CARD, 1);
        play.startQuest(player, NAME, BECOME_A_GUARD);
        if (transformed) {
            becomeAGuard();
        }

        play.talk(player, RAYMOND);
        play.click(player, RAYMOND, "30289-04.html");

        assertThat(play.pagesOf(player)).containsExactly("30289-01.html", "30289-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(STEAL_THE_CONTRACT);
        verify(casting).cast(any(), eq(player), eq(TRANSFORMATION));
    }

    @Test
    void raymond_shouldEndTheShape_andLeaveTheOtherEffects() {
        play.startQuest(player, NAME, STEAL_THE_CONTRACT);
        becomeAGuard();

        play.click(player, RAYMOND, "30289-11.html");

        verify(casting).endTransformation(player);
        verifyNoMoreInteractions(casting);
    }

    @Test
    void raymond_shouldTakeTheCard_leaveTheContract_andEndTheShape() {
        bag.with(IDENTITY_CARD, 1).with(SHUNAIMANS_CONTRACT, 1);
        play.startQuest(player, NAME, STEAL_THE_CONTRACT);
        becomeAGuard();

        play.click(player, RAYMOND, "30289-08.html");

        assertThat(bag.content()).isEqualTo(Map.of(SHUNAIMANS_CONTRACT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(DELIVER_THE_CONTRACT);
        verify(casting).endTransformation(player);
    }

    @ParameterizedTest
    @ValueSource(ints = {IDENTITY_CARD, SHUNAIMANS_CONTRACT})
    void raymond_shouldTakeNothing_whenTheCardOrTheContractIsMissing(int held) {
        bag.with(held, 1);
        play.startQuest(player, NAME, STEAL_THE_CONTRACT);

        play.click(player, RAYMOND, "30289-08.html");

        assertThat(bag.content()).isEqualTo(Map.of(held, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(STEAL_THE_CONTRACT);
    }

    @Test
    void shelf_shouldHoldOneContract_andShowTheWayOutAgain() {
        play.startQuest(player, NAME, STEAL_THE_CONTRACT);

        play.talk(player, SHELF);
        play.talk(player, SHELF);

        assertThat(play.pagesOf(player)).containsExactly("32580-02.html", "32580-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(SHUNAIMANS_CONTRACT, 1L));
    }

    @Test
    void wrongCode_shouldSendTheGuardBack() {
        bag.with(IDENTITY_CARD, 1);
        play.startQuest(player, NAME, STEAL_THE_CONTRACT);

        play.talk(player, PASSWORD_ENTRY_DEVICE);

        verify(movements).teleport(player, new Location(-78240, 205858, -7856));
        assertThat(play.pagesOf(player)).containsExactly("32577-02.html");
    }

    @Test
    void heine_shouldPayOnce_forTheContract_andOnlyAtTheLevelOfTheQuest() {
        play.startQuest(player, NAME, DELIVER_THE_CONTRACT);

        play.click(player, IASON_HEINE, "reward");
        bag.with(SHUNAIMANS_CONTRACT, 1);
        when(player.getLevel()).thenReturn(78);
        play.click(player, IASON_HEINE, "reward");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.stepOf(player, NAME)).isEqualTo(DELIVER_THE_CONTRACT);
        when(player.getLevel()).thenReturn(79);
        play.click(player, IASON_HEINE, "reward");
        play.click(player, IASON_HEINE, "reward");

        verify(quests).rewardExperience(player, 52_518_015, 5_817_677);
        assertThat(play.pagesOf(player)).containsExactly("level_check.html", "30969-03.html");
    }
}
