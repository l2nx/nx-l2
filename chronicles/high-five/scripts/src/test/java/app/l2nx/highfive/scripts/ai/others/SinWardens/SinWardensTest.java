/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.SinWardens;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SinWardensTest {
    private static final int WARDEN = 22_423;
    private static final int SLAVE = 22_424;

    private final Death death = mock(Death.class);
    private final Spawns spawns = mock(Spawns.class);

    @ParameterizedTest(name = "another life between them: {0}")
    @ValueSource(booleans = {true, false})
    void warden_shouldDie_whenItLosesFiveSlavesInOneLife(boolean anotherLife) {
        try (ScriptPlay play = new ScriptPlay(new SinWardens(death, spawns, mock(Speech.class)))) {
            final Player killer = play.player();
            final Attackable warden = play.npc(WARDEN);
            final Attackable slave = play.npc(SLAVE);
            when(spawns.leaderOf(slave)).thenReturn(warden);

            for (int killed = 0; killed < 4; killed++) {
                play.kill(killer, slave);
            }
            if (anotherLife) {
                WorldLoopExtension.runInPass(() -> Lives.end(warden));
            }
            play.kill(killer, slave);

            verify(death, times(anotherLife ? 0 : 1)).kill(eq(warden), any());
        }
    }
}
