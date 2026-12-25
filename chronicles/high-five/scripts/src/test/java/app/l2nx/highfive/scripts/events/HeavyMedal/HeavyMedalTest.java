/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.HeavyMedal;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HeavyMedalTest {
    private static final int WINNIE = 31229;
    private static final int MEDAL = 6393;
    private static final int THIRD_TOKEN = 6401;
    private static final int FOURTH_TOKEN = 6402;

    /** Half of the tosses are lost: what the loser keeps is the token, and what the winner gives is the token before. */
    @Test
    void toss_shouldTakeTheStake_andTurnTheTokenIntoTheNextOneWhenItIsWon() {
        final Set<Map<Integer, Long>> ends = new HashSet<>();
        for (int toss = 0; toss < 50; toss++) {
            final Bag bag = new Bag().with(MEDAL, 41).with(THIRD_TOKEN, 1);
            try (ScriptPlay play = new ScriptPlay(new HeavyMedal(RunningEvent.since(Instant.EPOCH), bag))) {
                play.click(play.player(), WINNIE, "heads");
            }
            ends.add(bag.content());
        }

        assertThat(ends)
                .containsExactlyInAnyOrder(Map.of(MEDAL, 1L, THIRD_TOKEN, 1L), Map.of(MEDAL, 1L, FOURTH_TOKEN, 1L));
    }

    @Test
    void toss_shouldTakeNothing_whenAMedalIsMissing() {
        final Bag bag = new Bag().with(MEDAL, 39).with(THIRD_TOKEN, 1);
        try (ScriptPlay play = new ScriptPlay(new HeavyMedal(RunningEvent.since(Instant.EPOCH), bag))) {
            play.click(play.player(), WINNIE, "tails");
        }

        assertThat(bag.content()).isEqualTo(Map.of(MEDAL, 39L, THIRD_TOKEN, 1L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"game", "heads", "tails"})
    void game_shouldBeOver_forWhoHasTheLastToken(String link) {
        final Bag bag = new Bag().with(MEDAL, 100).with(FOURTH_TOKEN, 1);
        try (ScriptPlay play = new ScriptPlay(new HeavyMedal(RunningEvent.since(Instant.EPOCH), bag))) {
            final Player player = play.player();

            play.click(player, WINNIE, link);

            assertThat(play.pagesOf(player)).containsExactly("31229-lvl-4.htm");
        }

        assertThat(bag.content()).isEqualTo(Map.of(MEDAL, 100L, FOURTH_TOKEN, 1L));
    }
}
