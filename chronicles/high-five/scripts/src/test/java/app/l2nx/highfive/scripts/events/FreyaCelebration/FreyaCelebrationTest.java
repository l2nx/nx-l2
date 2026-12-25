/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.FreyaCelebration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import java.time.Duration;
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
class FreyaCelebrationTest {
    private static final int FREYA = 13296;
    private static final int ADENA = 57;
    private static final int POTION = 15440;

    @Test
    void potion_shouldCostOneAdena_onceInTwentyHours() {
        final Bag bag = new Bag().with(ADENA, 100);
        try (ScriptPlay play = new ScriptPlay(new FreyaCelebration(
                RunningEvent.since(Instant.EPOCH), bag, mock(Messages.class), mock(Speech.class)))) {
            final Player player = play.player();

            play.click(player, FREYA, "give_potion");
            play.click(player, FREYA, "give_potion");
            assertThat(bag.content()).isEqualTo(Map.of(ADENA, 99L, POTION, 1L));

            WorldLoopExtension.passAfter(Duration.ofHours(20).plusSeconds(1));
            play.click(player, FREYA, "give_potion");
            assertThat(bag.content()).isEqualTo(Map.of(ADENA, 98L, POTION, 2L));
        }
    }
}
