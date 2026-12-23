/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OlympiadGameTaskTest {
    private final OlympiadManager manager = mock(OlympiadManager.class);

    /** Both have left the game: nobody else would give back what they have taken. */
    @Test
    void run_shouldGiveBackThePlacesOfAllParticipants_whenTheMatchIsOver() {
        try (MockedStatic<OlympiadManager> bridge = mockStatic(OlympiadManager.class)) {
            bridge.when(OlympiadManager::getInstance).thenReturn(manager);
            WorldLoopExtension.runInPass(() -> {
                final OlympiadGameTask task = new OlympiadGameTask(mock(OlympiadStadiumZone.class), 1);
                task.attachGame(new OlympiadGameNonClassed(1, new Participant[] {noble(11, 1), noble(12, 2)}));
                toTheCleanup(task);

                task.run();

                assertThat(task.getGame()).isNull();
            });
        }

        verify(manager).giveBackThePlace(11);
        verify(manager).giveBackThePlace(12);
    }

    private static Participant noble(int handle, int side) {
        final Player player = mock(Player.class);
        when(player.getOlympiadGameId()).thenReturn(-1);
        final Participant noble = new Participant(handle, side);
        noble.setPlayer(player);
        return noble;
    }

    private static void toTheCleanup(OlympiadGameTask task) {
        try {
            final Field state = OlympiadGameTask.class.getDeclaredField("state");
            state.setAccessible(true);
            state.set(task, OlympiadGameState.CLEANUP);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
