/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.conquerablehalls.BanditStronghold.BanditStronghold;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowSpringsChateau.RainbowSpringsChateau;
import app.l2nx.highfive.scripts.conquerablehalls.WildBeastReserve.WildBeastReserve;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

// The constructors register the scripts with the script engine; the mocks run the real siege code on a stubbed hall.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("app.l2nx.highfive.clock.ClockBridge")
class CancelledSiegeTest {
    private static final Duration UNTIL_THE_SIEGE = Duration.ofDays(2);
    private static final Duration OWNER_PREPARED_BEFORE = Duration.ofHours(1);

    private final SiegableHall hall = mock(SiegableHall.class);
    private MockedStatic<ClanHallTable> clanHalls;
    private MockedStatic<SkillData> skills;
    private FixedClockBinding clock;

    @BeforeEach
    void bindHalls() {
        clock = FixedClockBinding.bind(
                new GameClock() {
                    @Override
                    public long gameMillis() {
                        return 0;
                    }

                    @Override
                    public Clock wallClock() {
                        return Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
                    }
                },
                () -> new Random(WorldLoopExtension.SEED));
        // Rainbow Springs looks its skills up when the class is loaded.
        skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        clanHalls = mockStatic(ClanHallTable.class);
        clanHalls.when(ClanHallTable::getInstance).thenReturn(mock(ClanHallTable.class, RETURNS_DEEP_STUBS));
    }

    @AfterEach
    void releaseHalls() {
        clanHalls.close();
        skills.close();
        clock.close();
    }

    @Nested
    class StartSiege {
        @ParameterizedTest(name = "{0}")
        @ValueSource(classes = {BanditStronghold.class, WildBeastReserve.class, RainbowSpringsChateau.class})
        void startSiege_shouldOpenTheRegistrationUntilAnHourBeforeTheNextSiege_whenTooFewClansRegistered(
                Class<? extends ClanHallSiegeEngine> type) throws ReflectiveOperationException {
            final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis);
            when(hall.getNextSiegeTime()).thenReturn(now + UNTIL_THE_SIEGE.toMillis());
            final ClanHallSiegeEngine siege = mock(type, CALLS_REAL_METHODS);
            final Field hallField = ClanHallSiegeEngine.class.getDeclaredField("hall");
            hallField.setAccessible(true);
            hallField.set(siege, hall);
            doReturn(1).when(siege).getAttackerCount();
            doNothing().when(siege).clearAttackers();
            final List<Long> prepared = new ArrayList<>();
            doAnswer(_ -> prepared.add(ClockBridge.wallMillis())).when(siege).prepareOwner();

            WorldLoopExtension.runInPass(siege::startSiege);
            WorldLoopExtension.passAfter(
                    UNTIL_THE_SIEGE.minus(OWNER_PREPARED_BEFORE).minusSeconds(1));
            final int beforeTheHour = prepared.size();
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(List.of(beforeTheHour, prepared.size())).containsExactly(0, 1);
            verify(hall).updateSiegeStatus(SiegeStatus.REGISTERING);
        }
    }
}
