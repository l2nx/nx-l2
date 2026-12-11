/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import java.time.Duration;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PremiumManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final PremiumManager manager = new PremiumManager(
            mock(AccountPremiumRepository.class),
            mock(CharacterPremiumRepository.class),
            mock(CharacterRepository.class));

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(BiConsumer<PremiumManager, Player> call) {
            final Player player = mock(Player.class);

            assertThatThrownBy(() -> call.accept(manager, player))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<BiConsumer<PremiumManager, Player>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("startExpireTask", (manager, player) -> manager.startExpireTask(player, 1_000)),
                    Named.of("hasExpireTask", PremiumManager::hasExpireTask));
        }
    }

    @Nested
    class StartExpireTask {
        @Test
        void startExpireTask_shouldEndThePremiumAndLeaveTheManager_whenItRuns() {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(1_000_000);

            WorldLoopExtension.runInPass(() -> manager.startExpireTask(player, 1_000));
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            final boolean actual = WorldLoopExtension.callInPass(() -> manager.hasExpireTask(player));

            assertThat(actual).isFalse();
            verify(player).setPremiumStatus(false);
        }

        @Test
        void startExpireTask_shouldKeepTheNewTask_whenItReplacesAPendingOne() {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(1_000_000);

            WorldLoopExtension.runInPass(() -> {
                manager.startExpireTask(player, 1_000);
                manager.startExpireTask(player, 5_000);
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            final boolean actual = WorldLoopExtension.callInPass(() -> manager.hasExpireTask(player));

            assertThat(actual).isTrue();
            verify(player, never()).setPremiumStatus(false);
        }
    }
}
