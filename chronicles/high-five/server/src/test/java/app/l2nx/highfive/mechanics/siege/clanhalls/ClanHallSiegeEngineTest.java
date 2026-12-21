/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.Calendar;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallSiegeEngineTest {
    private static final int HALL_ID = 35;

    private final SiegableHall hall = mock(SiegableHall.class);
    private MockedStatic<ScriptManager> scriptManager;
    private MockedStatic<CHSiegeManager> siegeManager;

    @BeforeEach
    void setUp() {
        scriptManager = mockStatic(ScriptManager.class);
        scriptManager.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        final CHSiegeManager halls = mock(CHSiegeManager.class);
        when(halls.getSiegableHall(HALL_ID)).thenReturn(hall);
        siegeManager = mockStatic(CHSiegeManager.class);
        siegeManager.when(CHSiegeManager::getInstance).thenReturn(halls);
        when(hall.getName()).thenReturn("Bandit Stronghold");
    }

    @AfterEach
    void tearDown() {
        siegeManager.close();
        scriptManager.close();
    }

    @Nested
    class Construct {
        @ParameterizedTest
        @EnumSource(
                value = SiegeStatus.class,
                names = {"WAITING_BATTLE", "RUNNING"})
        void construct_shouldRefuseTheLoad_whenTheSiegeIsInProgress(SiegeStatus status) {
            when(hall.getSiegeStatus()).thenReturn(status);

            assertThatThrownBy(() -> WorldLoopExtension.callInPass(Engine::new))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Bandit Stronghold: clan hall siege in progress, reload after it ends");
        }

        @Test
        void construct_shouldLoad_whenTheHallIsRegistering() {
            when(hall.getSiegeStatus()).thenReturn(SiegeStatus.REGISTERING);

            assertThat(WorldLoopExtension.callInPass(Engine::new)).isNotNull();
        }
    }

    @Nested
    class NextSiege {
        private static final Duration UNTIL_THE_SIEGE = Duration.ofDays(2);
        private static final Duration OWNER_PREPARED_BEFORE = Duration.ofHours(1);

        @ParameterizedTest(name = "{0}")
        @MethodSource("reschedules")
        void reschedule_shouldPrepareTheOwnerAnHourBeforeTheNextSiege(Consumer<Engine> reschedule) {
            when(hall.getSiegeStatus()).thenReturn(SiegeStatus.REGISTERING);
            final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis);
            final long siegeAt = now + UNTIL_THE_SIEGE.toMillis();
            when(hall.getNextSiegeTime()).thenReturn(siegeAt);
            final Calendar siegeDate = Calendar.getInstance();
            siegeDate.setTimeInMillis(siegeAt);
            when(hall.getSiegeDate()).thenReturn(siegeDate);
            final Engine engine = WorldLoopExtension.callInPass(Engine::new);

            WorldLoopExtension.runInPass(() -> reschedule.accept(engine));
            WorldLoopExtension.passAfter(
                    UNTIL_THE_SIEGE.minus(OWNER_PREPARED_BEFORE).minusSeconds(1));
            final int beforeTheHour = engine.prepared;
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(List.of(beforeTheHour, engine.prepared)).containsExactly(0, 1);
        }

        static Stream<Named<Consumer<Engine>>> reschedules() {
            return Stream.of(
                    Named.of("a siege cancelled for lack of attackers", Engine::startSiege),
                    Named.of("an admin update of the siege date", Engine::updateSiege));
        }
    }

    static class Engine extends ClanHallSiegeEngine {
        int prepared;

        Engine() {
            super(HALL_ID);
        }

        @Override
        public void prepareOwner() {
            prepared++;
        }

        @Override
        public Clan getWinner() {
            return null;
        }
    }
}
