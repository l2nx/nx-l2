/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.SavingSanta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SavingSantaTest {
    private final SavingSanta script = mock(SavingSanta.class, CALLS_REAL_METHODS);
    private final List<Player> rewarded = new ArrayList<>();

    /** The script has just been loaded, so of the last present it knows only what is stored with a player. */
    @Test
    void freedSanta_shouldComeToEverybody_whoHadNoPresentInTheLastHours() throws ReflectiveOperationException {
        final Player withARecentPresent = player("first", Duration.ofHours(11));
        final Player withAnOldPresent = player("second", Duration.ofHours(13));
        final Player withoutAPresent = player("third", null);
        final Field free = SavingSanta.class.getDeclaredField("santaFree");
        free.setAccessible(true);
        free.set(script, true);
        doReturn(true).when(script).isEventPeriod();
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any());
        doAnswer(call -> rewarded.add(call.getArgument(3)))
                .when(script)
                .startQuestTimer(eq("SantaRewarding0"), anyLong(), any(), any());

        try (MockedStatic<World> world = mockStatic(World.class);
                MockedStatic<Quest> _ = mockStatic(Quest.class)) {
            world.when(World::getPlayers).thenReturn(List.of(withARecentPresent, withAnOldPresent, withoutAPresent));
            WorldLoopExtension.runInPass(() -> script.onEvent("SantaSpawn", null, null));
            WorldLoopExtension.runInPass(() -> script.onEvent("SantaSpawn", null, null));
        }

        assertThat(rewarded).containsExactly(withAnOldPresent, withoutAPresent);
        assertThat(WorldLoopExtension.<Long>callInPass(() -> lastPresentOf(withoutAPresent)))
                .isEqualTo(WorldLoopExtension.<Long>callInPass(ClockBridge::wallMillis));
    }

    @Test
    void event_shouldBeginItsTimersOnce_whenItsPeriodBeginsAfterTheStart() {
        beginsIn(Duration.ofHours(1));

        WorldLoopExtension.runInPass(script::onActivate);
        verify(script, never()).startQuestTimer(anyString(), anyLong(), any(), any());
        WorldLoopExtension.passAfter(Duration.ofHours(1));

        verify(script).startQuestTimer(eq("SpecialTreeHeal"), anyLong(), any(), any());
        verify(script).startQuestTimer(eq("ThomasQuest"), anyLong(), any(), any());
    }

    @Test
    void event_shouldBeginItsTimersOnce_whenTheServerStartsInsideThePeriod() {
        beginsIn(Duration.ofHours(-1));

        WorldLoopExtension.runInPass(script::onActivate);
        WorldLoopExtension.passAfter(Duration.ofHours(1));

        verify(script).startQuestTimer(eq("SpecialTreeHeal"), anyLong(), any(), any());
        verify(script).startQuestTimer(eq("ThomasQuest"), anyLong(), any(), any());
    }

    private void beginsIn(Duration time) {
        final Instant start = Instant.ofEpochMilli(WorldLoopExtension.<Long>callInPass(ClockBridge::wallMillis))
                .plus(time);
        // A mock that calls the real methods has empty fields.
        ReflectionTestUtils.setField(script, "startDate", Date.from(start));
        ReflectionTestUtils.setField(script, "endDate", Date.from(start.plus(Duration.ofDays(1))));
        ReflectionTestUtils.setField(script, "spawnList", List.of());
        ReflectionTestUtils.setField(script, "onEnterMsg", "");
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any());
    }

    private static long lastPresentOf(Player player) {
        return player.getVariables().getLong("LAST_SANTA_REWARD", 0);
    }

    private static Player player(String account, Duration sinceTheLastPresent) {
        final Player player = mock(Player.class);
        when(player.getAccountName()).thenReturn(account);
        when(player.isOnline()).thenReturn(true);
        when(player.getLevel()).thenReturn(80);
        when(player.isInCombat()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> {
            final PlayerVariables variables = new PlayerVariables(UUID.randomUUID(), Map.of());
            if (sinceTheLastPresent != null) {
                variables.set("LAST_SANTA_REWARD", ClockBridge.wallMillis() - sinceTheLastPresent.toMillis());
            }
            when(player.getVariables()).thenReturn(variables);
        });
        return player;
    }
}
