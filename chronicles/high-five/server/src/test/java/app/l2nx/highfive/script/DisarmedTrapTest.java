/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.TrapAction;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.trap.OnTrapAction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DisarmedTrapTest {
    private static final int TRAP = 18_378;

    private final Trap trap = mock(Trap.class);
    private final List<Npc> disarmed = new ArrayList<>();

    @Test
    void disarmed_shouldTellOfTheTrap_onlyWhenItIsDisarmed() {
        try (ScriptPlay play = new ScriptPlay(on -> on.npc(TRAP).disarmed(disarmed::add))) {
            happens(play, TrapAction.TRAP_DETECTED);
            happens(play, TrapAction.TRAP_TRIGGERED);
            assertThat(disarmed).isEmpty();

            happens(play, TrapAction.TRAP_DISARMED);
            assertThat(disarmed).containsExactly(trap);
        }
    }

    private void happens(ScriptPlay play, TrapAction action) {
        final OnTrapAction event = OnTrapAction.builder()
                .trap(trap)
                .trigger(mock(Player.class))
                .action(action)
                .build();
        WorldLoopExtension.runInPass(() -> NpcData.getInstance()
                .getTemplate(TRAP)
                .getListeners(EventType.ON_TRAP_ACTION)
                .forEach(listener -> listener.executeEvent(event, null)));
        // A handler that has failed turns the test red here.
        play.pass(Duration.ZERO);
    }
}
