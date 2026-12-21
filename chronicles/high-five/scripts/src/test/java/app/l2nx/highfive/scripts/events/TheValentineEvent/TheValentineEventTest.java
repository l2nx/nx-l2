/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.TheValentineEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TheValentineEventTest {
    private static final String TAKE = "4301-3.htm";
    private static final String TAKEN = "4301-4.htm";

    // A restart loads the event anew with the same start; a longer run moves only its end.
    @Test
    void onEvent_shouldGiveTheRecipeOncePerRun_whenTheServerRestartsOrTheEventComesBack() {
        final List<String> actual;
        try (MockedStatic<Quest> _ = mockStatic(Quest.class)) {
            actual = WorldLoopExtension.callInPass(() -> {
                final Player player = playerWith(Map.of());
                final String first = take(startingOn("2027-02-10T00:00:00Z"), player);
                final Player loaded = playerWith(stored(player));
                return List.of(
                        first,
                        take(startingOn("2027-02-10T00:00:00Z"), loaded),
                        take(startingOn("2028-02-10T00:00:00Z"), loaded));
            });
        }

        assertThat(actual).containsExactly(TAKE, TAKEN, TAKE);
    }

    private static Player playerWith(Map<String, String> stored) {
        final Player player = mock(Player.class);
        final PlayerVariables variables = new PlayerVariables(UUID.randomUUID(), stored);
        when(player.getVariables()).thenReturn(variables);
        return player;
    }

    private static Map<String, String> stored(Player player) {
        return player.getVariables().rows().stream()
                .collect(Collectors.toMap(row -> row.id().name(), CharacterVariable::content));
    }

    private static String take(TheValentineEvent event, Player player) {
        return event.onEvent(TAKE, mock(Npc.class), player);
    }

    private static TheValentineEvent startingOn(String start) {
        final TheValentineEvent event = mock(TheValentineEvent.class, CALLS_REAL_METHODS);
        try {
            final Field startDate = LongTimeEvent.class.getDeclaredField("startDate");
            startDate.setAccessible(true);
            startDate.set(event, Date.from(Instant.parse(start)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return event;
    }
}
