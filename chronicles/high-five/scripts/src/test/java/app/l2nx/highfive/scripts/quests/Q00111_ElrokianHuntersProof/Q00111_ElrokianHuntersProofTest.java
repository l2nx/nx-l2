/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00111_ElrokianHuntersProof;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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

/** Two of the steps have two halves, which the step alone does not tell. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00111_ElrokianHuntersProofTest {
    private static final String NAME = "Q00111_ElrokianHuntersProof";
    private static final int MARQUEZ = 32113;
    private static final int KIRIKACHIN = 32116;
    private static final int VELOCIRAPTOR = 22197;
    private static final int ORNITHOMIMUS = 22201;
    private static final int DEINONYCHUS = 22204;
    private static final int PACHYCEPHALOSAURUS = 22209;
    private static final int DIARY_FRAGMENT = 8768;
    private static final int LETTER = 8769;
    private static final int HUNT_FOR_THE_DIARY = 4;
    private static final int BRING_THE_DIARY = 5;
    private static final int FIND_KIRIKACHIN = 6;
    private static final int COMFORT_KIRIKACHIN = 7;
    private static final int SING_FOR_ASAMAH = 8;
    private static final int HUNT_FOR_TRAP_PARTS = 10;
    private static final int BRING_THE_TRAP_PARTS = 11;

    private final Bag bag = new Bag();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        play = new ScriptPlay(new Q00111_ElrokianHuntersProof(new Quests(), bag));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {HUNT_FOR_THE_DIARY, BRING_THE_DIARY})
    void marquez_shouldTakeTheDiaryOnce_andTheHuntIsOver(int step) {
        bag.with(DIARY_FRAGMENT, 50);
        play.startQuest(player, NAME, step);

        play.talk(player, MARQUEZ);
        play.kill(player, VELOCIRAPTOR);
        play.talk(player, MARQUEZ);
        play.click(player, MARQUEZ, "32113-25.html");

        assertThat(play.pagesOf(player)).containsExactly("32113-17.html", "32113-26.html", "32113-25.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(FIND_KIRIKACHIN);
    }

    @Test
    void marquez_shouldKeepTheLetter_withoutTheDiary() {
        play.startQuest(player, NAME, BRING_THE_DIARY);

        play.click(player, MARQUEZ, "32113-25.html");

        assertThat(play.pagesOf(player)).isEmpty();
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_DIARY);
    }

    @Test
    void kirikachin_shouldTeachTheSong_onlyAfterHeSang() {
        play.startQuest(player, NAME, COMFORT_KIRIKACHIN);

        play.click(player, KIRIKACHIN, "32116-07.html");
        play.talk(player, KIRIKACHIN);
        play.click(player, KIRIKACHIN, "32116-04.html");
        play.talk(player, KIRIKACHIN);
        play.click(player, KIRIKACHIN, "32116-07.html");

        assertThat(play.pagesOf(player))
                .containsExactly("32116-05.html", "32116-04.html", "32116-06.html", "32116-07.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(SING_FOR_ASAMAH);
    }

    @Test
    void hunt_shouldEnd_onlyWithTheLastOfAllParts() {
        play.startQuest(player, NAME, HUNT_FOR_TRAP_PARTS);

        killTen(PACHYCEPHALOSAURUS);
        killTen(ORNITHOMIMUS);
        final int stepWithTwoKinds = play.stepOf(player, NAME);
        killTen(DEINONYCHUS);

        assertThat(stepWithTwoKinds).isEqualTo(HUNT_FOR_TRAP_PARTS);
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_TRAP_PARTS);
    }

    private void killTen(int monster) {
        for (int kill = 0; kill < 10; kill++) {
            play.kill(player, monster);
        }
    }
}
