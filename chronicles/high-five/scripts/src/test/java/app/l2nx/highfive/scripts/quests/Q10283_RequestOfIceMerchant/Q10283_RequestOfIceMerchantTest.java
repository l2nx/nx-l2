/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10283_RequestOfIceMerchantTest {
    private static final String NAME = "Q10283_RequestOfIceMerchant";
    private static final String TRUTH = "Q00115_TheOtherSideOfTruth";
    private static final int RAFFORTY = 32020;
    private static final int KIER = 32022;
    private static final int JINIA = 32760;
    private static final int ADENA = 57;
    private static final String LOOK_AROUND = "32022-02.html";
    private static final String TOO_NOISY = "32022-03.html";
    private static final String FAREWELL = "32760-04.html";

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Npc> spawned = new ArrayList<>();
    private final ScriptPlay play =
            new ScriptPlay(new Q10283_RequestOfIceMerchant(quests, bag, spawns, ScriptPlay.timers()));
    private final Player first = playerLookingForTheSword(268_400_001);
    private final Player second = playerLookingForTheSword(268_400_002);

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(eq(JINIA), any())).thenAnswer(_ -> {
            final Npc jinia = play.npc(JINIA);
            spawned.add(jinia);
            return jinia;
        });
        doAnswer(gone -> {
                    when(gone.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the truth is known: {1}")
    @CsvSource({"81, true, 32020-08.htm", "82, false, 32020-08.htm", "82, true, 32020-01.htm"})
    void rafforty_shouldTrustOnlyWhoKnowsTheTruth(int level, boolean knowsTheTruth, String page) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(115, TRUTH)));
        final Player player = play.player();
        when(player.getLevel()).thenReturn(level);
        if (knowsTheTruth) {
            play.finishQuest(player, TRUTH);
        }

        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void lookAround_shouldBringJiniaToTheNextPlayer_whenTheFirstNeverTalkedToHer() {
        play.click(first, KIER, LOOK_AROUND);
        play.click(second, KIER, LOOK_AROUND);
        assertThat(spawned).hasSize(1);
        assertThat(play.stepOf(second, NAME)).isEqualTo(2);

        play.pass(Duration.ofMinutes(3));
        verify(spawns).despawn(spawned.getFirst());
        play.click(second, KIER, LOOK_AROUND);

        assertThat(play.pagesOf(second)).containsExactly(TOO_NOISY, LOOK_AROUND);
        assertThat(spawned).hasSize(2);
        assertThat(play.stepOf(second, NAME)).isEqualTo(3);
    }

    @Test
    void lookAround_shouldSendToJinia_whoHasCalledHer() {
        play.click(first, KIER, LOOK_AROUND);
        play.click(first, KIER, LOOK_AROUND);

        assertThat(play.pagesOf(first)).containsExactly(LOOK_AROUND, LOOK_AROUND);
        assertThat(spawned).hasSize(1);
    }

    @Test
    void farewell_shouldPayOnce_andSendJiniaAwayAfterTwoSeconds() {
        play.click(first, KIER, LOOK_AROUND);
        final Npc jinia = spawned.getFirst();

        play.click(first, jinia, FAREWELL);
        play.click(first, jinia, FAREWELL);
        play.talk(first, jinia);

        assertThat(play.pagesOf(first)).containsExactly(LOOK_AROUND, FAREWELL, "32760-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 190_000L));
        verify(quests).rewardExperience(first, 627_000, 50_300);
        play.pass(Duration.ofSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(jinia);
    }

    @Test
    void jinia_shouldStayForTheNextPlayer_whenTheTimeOfTheFirstIsOver() {
        play.click(first, KIER, LOOK_AROUND);
        play.click(first, spawned.getFirst(), FAREWELL);
        play.pass(Duration.ofSeconds(2));

        play.click(second, KIER, LOOK_AROUND);
        play.pass(Duration.ofSeconds(179));

        verify(spawns, never()).despawn(spawned.getLast());
    }

    @Test
    void jinia_shouldTalkOnlyWithWhoHasCalledHer() {
        play.click(first, KIER, LOOK_AROUND);
        final Npc jinia = spawned.getFirst();

        play.talk(first, jinia);
        play.talk(second, jinia);
        play.click(second, jinia, FAREWELL);

        assertThat(play.pagesOf(first)).last().isEqualTo("32760-01.html");
        assertThat(play.pagesOf(second)).containsExactly("32760-05.html", "noquest.htm");
        assertThat(bag.content()).isEmpty();
    }

    private Player playerLookingForTheSword(int objectId) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(objectId);
        play.startQuest(player, NAME, 2);
        return player;
    }
}
