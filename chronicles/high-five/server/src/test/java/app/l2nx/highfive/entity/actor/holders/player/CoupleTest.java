/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.world.model.CoupleRow;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Calendar;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CoupleTest {
    private static final Instant ENGAGED_AT = Instant.parse("2026-01-01T10:00:00Z");

    private static Couple engaged() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        final CoupleRow row = CoupleRow.builder()
                .id(7L)
                .firstCharacterId(EntityIds.next())
                .secondCharacterId(EntityIds.next())
                .engagedAt(ENGAGED_AT)
                .build();
        return WorldLoopExtension.callInPass(() -> new Couple(row));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Couple> call) {
            final Couple couple = engaged();

            assertThatThrownBy(() -> call.accept(couple))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Couple>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getId (accessor)", Couple::getId),
                    Named.of("getPlayer1Id (accessor)", Couple::getPlayer1Id),
                    Named.of("getPlayer2Id (accessor)", Couple::getPlayer2Id),
                    Named.of("getAffiancedDate (accessor)", Couple::getAffiancedDate),
                    Named.of("getWeddingDate (accessor)", Couple::getWeddingDate),
                    Named.of("getMaried", Couple::getMaried),
                    Named.of("marry", Couple::marry),
                    Named.of("row", Couple::row));
        }
    }

    @Nested
    class Marry {
        @Test
        void marry_shouldMarkTheCoupleAndItsRowMarried() {
            final Couple couple = engaged();

            final CoupleRow actual = WorldLoopExtension.callInPass(() -> {
                couple.marry();
                return couple.row();
            });

            assertThat(actual.marriedAt()).isNotNull();
            assertThat(actual.engagedAt()).isEqualTo(ENGAGED_AT);
        }
    }

    @Nested
    class Dates {
        @Test
        void getWeddingDate_shouldHandOutACopy() {
            final Couple couple = engaged();

            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                couple.getWeddingDate().add(Calendar.YEAR, 1);
                return List.of(
                        couple.getWeddingDate().getTimeInMillis(),
                        couple.getAffiancedDate().getTimeInMillis());
            });

            assertThat(actual).containsExactly(ENGAGED_AT.toEpochMilli(), ENGAGED_AT.toEpochMilli());
        }
    }
}
