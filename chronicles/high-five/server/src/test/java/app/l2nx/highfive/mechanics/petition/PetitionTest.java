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
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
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
    private final Player petitioner = mock(Player.class);
    private final Player responder = mock(Player.class);

    @BeforeEach
    void stubIds() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class Archive {
        @Test
        void archive_shouldKeepTheLinesInOrder() {
            final List<ChatMessage> expected =
                    IntStream.range(0, 32).mapToObj(i -> line("line " + i)).toList();

            final List<ChatMessage> actual = WorldLoopExtension.callInPass(() -> {
                final Petition petition = petition();
                expected.forEach(petition::archive);
                return petition.getLogMessages();
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class GetLogMessages {
        @Test
        void getLogMessages_shouldBeReadOnly() {
            final List<ChatMessage> actual =
                    WorldLoopExtension.callInPass(() -> petition().getLogMessages());

            assertThatThrownBy(() -> actual.add(line("x"))).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private Petition petition() {
        final Petition petition = new Petition(petitioner, "Stuck in a wall", 1);
        petition.setResponder(responder);
        return petition;
    }

    private static ChatMessage line(String text) {
        return ChatMessage.builder()
                .senderHandle(1)
                .type(ChatType.PETITION_GM)
                .senderName("Helper")
                .text(text)
                .build();
    }
}
