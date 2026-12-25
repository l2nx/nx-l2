/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00233_TestOfTheWarSpirit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00233_TestOfTheWarSpiritTest {
    private static final int NOBLE_ANT = 20089;
    private static final int RACOYS_TOTEM = 2902;
    private static final int INSECT_DIAGRAM_BOOK = 2904;

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"99, 2909", "65, 2909", "64, 2907", "30, 2907", "29, 2905", "0, 2905"})
    void ant_shouldGiveABoneOfKiruna_byTheDraw(int draw, int bone) {
        final Bag bag = new Bag();
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(100)).thenReturn(draw);
        try (ScriptPlay play = new ScriptPlay(new Q00233_TestOfTheWarSpirit(new Quests(), bag));
                MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            final Player player = play.player();
            play.startQuest(player, "Q00233_TestOfTheWarSpirit", 1);
            bag.with(RACOYS_TOTEM, 1).with(INSECT_DIAGRAM_BOOK, 1);

            play.kill(player, NOBLE_ANT);

            assertThat(bag.content()).isEqualTo(Map.of(RACOYS_TOTEM, 1L, INSECT_DIAGRAM_BOOK, 1L, bone, 1L));
        }
    }
}
