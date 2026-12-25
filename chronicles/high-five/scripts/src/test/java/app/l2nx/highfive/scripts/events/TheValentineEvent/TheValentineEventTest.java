/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.TheValentineEvent;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TheValentineEventTest {
    private static final int MISS_QUEEN = 4301;
    private static final int RECIPE = 20191;

    // A restart loads the event anew with the same start; a longer run moves only its end.
    @Test
    void recipe_shouldComeOncePerRun_whenTheServerRestartsOrTheEventComesBack() {
        final Bag bag = new Bag();
        final Player player;
        try (ScriptPlay play =
                new ScriptPlay(new TheValentineEvent(RunningEvent.since(Instant.parse("2027-02-10T00:00:00Z")), bag))) {
            player = play.player();
            play.click(player, MISS_QUEEN, "4301-3.htm");
            play.click(player, MISS_QUEEN, "4301-3.htm");
        }
        assertThat(bag.content()).isEqualTo(Map.of(RECIPE, 1L));

        try (ScriptPlay play =
                new ScriptPlay(new TheValentineEvent(RunningEvent.since(Instant.parse("2028-02-10T00:00:00Z")), bag))) {
            play.click(player, MISS_QUEEN, "4301-3.htm");
        }
        assertThat(bag.content()).isEqualTo(Map.of(RECIPE, 2L));
    }
}
