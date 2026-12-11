/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.petition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PetitionTest {
    @BeforeEach
    void stubIds() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class GetLogMessages {
        @Test
        void getLogMessages_shouldKeepTheOrderTheMessagesWereAdded() {
            final List<CreatureSay> expected = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                expected.add(mock(CreatureSay.class));
            }

            final List<CreatureSay> actual = WorldLoopExtension.callInPass(() -> {
                final Petition petition = new Petition(mock(Player.class), "Stuck in a wall", 1);
                expected.forEach(petition::addLogMessage);
                return List.copyOf(petition.getLogMessages());
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void getLogMessages_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        final Collection<CreatureSay> messages =
                                new Petition(mock(Player.class), "Stuck in a wall", 1).getLogMessages();
                        messages.add(mock(CreatureSay.class));
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
