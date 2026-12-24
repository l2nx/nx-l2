/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00216_TrialOfTheGuildsman;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00216_TrialOfTheGuildsmanTest {
    private static final int GET_GEMS_AND_BEADS = 5;
    private static final int DUNINGS_INSTRUCTIONS = 3127;
    private static final int DUNINGS_KEY = 3128;
    private static final int NORMANS_LIST = 3129;
    private static final int GRANITE_WHETSTONE = 3131;
    private static final int GRANITE_GOLEM = 20083;
    private static final int BREKA_ORC = 20267;

    private final Bag bag = new Bag();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void startTheQuest() {
        play = new ScriptPlay(new Q00216_TrialOfTheGuildsman(new Quests(), bag));
        player = play.player();
        play.startQuest(player, "Q00216_TrialOfTheGuildsman", GET_GEMS_AND_BEADS);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "with the list {0}, holds {1}")
    @CsvSource({"1, 63, 70", "1, 70, 70", "0, 7, 7"})
    void granite_shouldGiveWhetstones_onlyToWhoeverNeedsThem(int lists, int held, int after) {
        if (lists > 0) {
            bag.with(NORMANS_LIST, lists);
        }
        bag.with(GRANITE_WHETSTONE, held);

        play.kill(player, GRANITE_GOLEM);

        assertThat(bag.count(player, GRANITE_WHETSTONE)).isEqualTo(after);
    }

    /** Several keys at a time, or keys from before the instructions: the quest must not stop there. */
    @ParameterizedTest(name = "holds {0} keys")
    @CsvSource({"28, 1", "29, 0", "30, 0"})
    void breka_shouldTakeTheInstructions_onceTheKeysAreComplete(int keys, int instructions) {
        bag.with(DUNINGS_INSTRUCTIONS, 1).with(DUNINGS_KEY, keys);

        play.kill(player, BREKA_ORC);

        assertThat(bag.count(player, DUNINGS_INSTRUCTIONS)).isEqualTo(instructions);
    }
}
