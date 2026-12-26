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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00233_TestOfTheWarSpiritTest {
    private static final String NAME = "Q00233_TestOfTheWarSpirit";
    private static final int SOMAK = 30510;
    private static final int MARTANKUS = 30649;
    private static final int NOBLE_ANT = 20089;
    private static final int VENDETTA_TOTEM = 2880;
    private static final int TAMLIN_ORC_HEAD = 2881;
    private static final int WARSPIRIT_TOTEM = 2882;
    private static final int RACOYS_TOTEM = 2902;
    private static final int INSECT_DIAGRAM_BOOK = 2904;
    private static final int BRAKIS_REMAINS = 2911;
    private static final int TONARS_REMAINS = 2912;
    private static final int HERMODTS_REMAINS = 2913;
    private static final int KIRUNAS_REMAINS = 2914;
    private static final Map<Integer, Long> FOR_MARTANKUS = Map.of(
            WARSPIRIT_TOTEM, 1L, BRAKIS_REMAINS, 1L, TONARS_REMAINS, 1L, HERMODTS_REMAINS, 1L, KIRUNAS_REMAINS, 1L);

    private final Bag bag = new Bag();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00233_TestOfTheWarSpirit(new Quests(), bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"99, 2909", "65, 2909", "64, 2907", "30, 2907", "29, 2905", "0, 2905"})
    void ant_shouldGiveABoneOfKiruna_byTheDraw(int draw, int bone) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(100)).thenReturn(draw);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.startQuest(player, NAME, 1);
            bag.with(RACOYS_TOTEM, 1).with(INSECT_DIAGRAM_BOOK, 1);

            play.kill(player, NOBLE_ANT);

            assertThat(bag.content()).isEqualTo(Map.of(RACOYS_TOTEM, 1L, INSECT_DIAGRAM_BOOK, 1L, bone, 1L));
        }
    }

    @Test
    void lostVendettaTotem_shouldBeGivenAgainOnce_duringTheHunt() {
        play.startQuest(player, NAME, 3);
        bag.with(TAMLIN_ORC_HEAD, 5);

        play.talk(player, SOMAK);
        play.talk(player, SOMAK);

        assertThat(play.pagesOf(player)).containsExactly("30510-08.html", "30510-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(VENDETTA_TOTEM, 1L, TAMLIN_ORC_HEAD, 5L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
    }

    @Test
    void lostVendettaTotem_shouldNotStopWhoBringsAllHeads() {
        play.startQuest(player, NAME, 4);
        bag.with(TAMLIN_ORC_HEAD, 13);

        play.talk(player, SOMAK);

        assertThat(play.pagesOf(player)).containsExactly("30510-09.html");
        assertThat(bag.content()).containsAllEntriesOf(FOR_MARTANKUS).doesNotContainKey(VENDETTA_TOTEM);
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
    }

    @ParameterizedTest(name = "without the item {0}")
    @ValueSource(ints = {WARSPIRIT_TOTEM, BRAKIS_REMAINS, TONARS_REMAINS, HERMODTS_REMAINS, KIRUNAS_REMAINS})
    void lostItemForMartankus_shouldBeGivenAgainOnce(int lost) {
        play.startQuest(player, NAME, 5);
        FOR_MARTANKUS.forEach(bag::with);
        bag.takeAll(player, lost);

        play.talk(player, SOMAK);
        play.talk(player, SOMAK);
        play.talk(player, MARTANKUS);

        assertThat(play.pagesOf(player)).containsExactly("30510-10.html", "30510-10.html", "30649-01.html");
        assertThat(bag.content()).isEqualTo(FOR_MARTANKUS);
    }
}
