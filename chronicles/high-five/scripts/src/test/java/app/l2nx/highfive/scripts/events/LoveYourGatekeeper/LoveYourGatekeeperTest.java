/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.LoveYourGatekeeper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.function.LongConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LoveYourGatekeeperTest {
    private static final int STICK = 12_814;
    private static final CharacterValue AGAIN_AT = CharacterValue.named("LoveYourGatekeeper", "againAt");

    private final LoveYourGatekeeper script = mock(LoveYourGatekeeper.class, CALLS_REAL_METHODS);
    private final UUID account = UUID.randomUUID();
    private final Player player = character(account);
    private final Queue<LongConsumer> asked = new ArrayDeque<>();

    @BeforeEach
    void serveAccounts() {
        new AccountStates(
                mock(JdbcAggregateOperations.class),
                mock(AccountPrimePointsRepository.class),
                mock(AccountHardwareRepository.class));
    }

    /** The database answers a pass later, and the player may click again before that. */
    @Test
    void stick_shouldBeSoldOnce_whenThePlayerClicksTwiceBeforeTheAnswer() {
        assertThat(sticksAfterTwoClicks(0, List.of(player))).isOne();
    }

    @Test
    void stick_shouldNotBeSold_toAnotherCharacterOfTheAccountOnTheSameDay() {
        assertThat(sticksAfterTwoClicks(inAnHour(), List.of(player))).isZero();
    }

    /** It keeps an offline store: what it has is not stored yet. */
    @Test
    void stick_shouldNotBeSold_whenTheOtherCharacterIsStillInTheWorld() {
        final Player other = character(account);
        WorldLoopExtension.runInPass(() -> AGAIN_AT.set(other, inAnHour()));

        assertThat(sticksAfterTwoClicks(0, List.of(player, other))).isZero();
    }

    @Test
    void stick_shouldBeSold_whateverAStrangerHas() {
        final Player stranger = character(UUID.randomUUID());
        WorldLoopExtension.runInPass(() -> AGAIN_AT.set(stranger, inAnHour()));

        assertThat(sticksAfterTwoClicks(0, List.of(player, stranger))).isOne();
    }

    private long sticksAfterTwoClicks(long stored, List<Player> loaded) {
        final long[] sticks = new long[1];
        WorldLoopExtension.runInPass(() -> loaded.forEach(character ->
                WorldPartition.loadedGameAccounts().attach(character, character.getAccountId(), StoredAccount.NONE)));
        final AccountValues values = mock(AccountValues.class);
        doAnswer(call -> asked.add(call.getArgument(2))).when(values).findStored(any(), any(), any());
        when(values.latest(any(), any(), anyLong())).thenCallRealMethod();
        try (MockedStatic<AccountValues> bridge = mockStatic(AccountValues.class);
                MockedStatic<Quest> items = mockStatic(Quest.class)) {
            bridge.when(AccountValues::current).thenReturn(values);
            items.when(() -> Quest.giveItems(player, STICK, 1)).thenAnswer(_ -> sticks[0]++);
            click();
            click();
            while (!asked.isEmpty()) {
                WorldLoopExtension.runInPass(() -> asked.remove().accept(stored));
            }
        }
        return sticks[0];
    }

    private void click() {
        WorldLoopExtension.runInPass(() -> script.onEvent("transform_stick", mock(Npc.class), player));
    }

    private static long inAnHour() {
        return WorldLoopExtension.<Long>callInPass(ClockBridge::wallMillis)
                + Duration.ofHours(1).toMillis();
    }

    private static Player character(UUID account) {
        final Player player = mock(Player.class);
        when(player.getAccountId()).thenReturn(account);
        when(player.getAdena()).thenReturn(50_000L);
        return player;
    }
}
