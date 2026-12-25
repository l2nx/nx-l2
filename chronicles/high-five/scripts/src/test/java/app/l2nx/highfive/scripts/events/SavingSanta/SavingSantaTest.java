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
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Queue;
import java.util.function.LongConsumer;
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
    private static final CharacterValue REWARDED_AT = CharacterValue.named("SavingSanta", "rewardedAt");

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

        // Of another character, which had a present before the restart.
        final Player ofAnAccountWithARecentPresent = player("fourth", null);
        final long eleven = Duration.ofHours(11).toMillis();
        final AccountValues values = mock(AccountValues.class);
        final Queue<Runnable> answers = new ArrayDeque<>();
        doAnswer(call -> {
                    final Player asking = call.getArgument(0);
                    final CharacterValue value = call.getArgument(1);
                    final LongConsumer result = call.getArgument(2);
                    final long stored = asking == ofAnAccountWithARecentPresent
                            ? ClockBridge.wallMillis() - eleven
                            : value.of(asking);
                    return answers.add(() -> result.accept(stored));
                })
                .when(values)
                .findStored(any(), any(), any());

        try (MockedStatic<World> world = mockStatic(World.class);
                MockedStatic<AccountValues> bridge = mockStatic(AccountValues.class);
                MockedStatic<Quest> _ = mockStatic(Quest.class)) {
            bridge.when(AccountValues::current).thenReturn(values);
            world.when(World::getPlayers)
                    .thenReturn(List.of(
                            withARecentPresent, withAnOldPresent, withoutAPresent, ofAnAccountWithARecentPresent));
            // The second time comes before the answers of the first.
            WorldLoopExtension.runInPass(() -> script.onEvent("SantaSpawn", null, null));
            WorldLoopExtension.runInPass(() -> script.onEvent("SantaSpawn", null, null));
            WorldLoopExtension.runInPass(() -> answers.forEach(Runnable::run));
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
        return REWARDED_AT.of(player);
    }

    private static Player player(String account, Duration sinceTheLastPresent) {
        final Player player = mock(Player.class);
        when(player.getAccountName()).thenReturn(account);
        when(player.isOnline()).thenReturn(true);
        when(player.getLevel()).thenReturn(80);
        when(player.isInCombat()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> {
            if (sinceTheLastPresent != null) {
                REWARDED_AT.set(player, ClockBridge.wallMillis() - sinceTheLastPresent.toMillis());
            }
        });
        return player;
    }
}
