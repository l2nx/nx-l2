/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.SiegableHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegableHallData;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeRegistrations;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import app.l2nx.highfive.repository.residence.SiegableClanHallStateRepository;
import app.l2nx.highfive.repository.siege.ClanHallSiegeAttackerRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerMemberRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerRepository;
import app.l2nx.highfive.repository.siege.RainbowSpringsAttackerRepository;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CHSiegeManagerTest {
    private static final int HALL = 35;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final ClanHallSiegeAttackerRepository attackers = mock(ClanHallSiegeAttackerRepository.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void bindSingletons() {
        new IdManager(registry);
        new ClanHallTable(
                mock(ClanHallStateRepository.class),
                mock(ClanHallFunctionRepository.class),
                mock(JdbcAggregateOperations.class));
        final SiegableHallData halls = mock(SiegableHallData.class);
        when(halls.getHalls())
                .thenReturn(List.of(SiegableHallTemplate.builder()
                        .id(HALL)
                        .name("Bandit Stronghold")
                        .description("Siegable hall")
                        .location("Dion")
                        .siegeLength(Duration.ofHours(1))
                        .scheduleDays(14)
                        .siegeHour(20)
                        .siegeGuards(List.of())
                        .build()));
        bind(SiegableHallData.class, SiegableHallData::getInstance, halls);
        bind(ClanTable.class, ClanTable::getInstance, mock(ClanTable.class));
        bind(ZoneManager.class, ZoneManager::getInstance, zones);
    }

    @AfterEach
    void releaseSingletons() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private CHSiegeManager manager() {
        return new CHSiegeManager(
                mock(SiegableClanHallStateRepository.class),
                mock(ClanHallFunctionRepository.class),
                attackers,
                mock(FlagWarAttackerRepository.class),
                mock(FlagWarAttackerMemberRepository.class),
                mock(RainbowSpringsAttackerRepository.class),
                mock(JdbcAggregateOperations.class));
    }

    private static ClanHallSiegeAttacker attacker(UUID clanId) {
        return new ClanHallSiegeAttacker(new ClanHallSiegeAttacker.Key(HALL, clanId));
    }

    @Nested
    class GetConquerableHalls {
        @Test
        void getConquerableHalls_shouldBeReadOnly() {
            final SiegableHall hall = mock(SiegableHall.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager().getConquerableHalls().put(HALL, hall)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class RegistrationRowsOfAHall {
        @Test
        void registrationRows_shouldBeTheStoredOnes_whenTheHallHasNoSiegeYet() {
            final UUID clanId = EntityIds.next();
            when(attackers.findAll()).thenReturn(List.of(attacker(clanId)));

            final RegistrationRows actual = WorldLoopExtension.callInPass(() -> {
                final CHSiegeManager manager = manager();
                manager.loadClanHalls();
                return manager.registrationRows(HALL);
            });

            assertThat(actual.attackers()).containsExactly(attacker(clanId));
        }

        @Test
        void registrationRows_shouldBeThoseOfTheSiege_onceTheHallHasOne() {
            final UUID clanId = EntityIds.next();
            when(attackers.findAll()).thenReturn(List.of());
            when(zones.getZoneByResidenceId(HALL, SiegeZone.class)).thenReturn(mock(SiegeZone.class));
            final ClanHallSiege<?> engine = mock(ClanHallSiege.class);
            final SiegeRegistrations registrations = mock(SiegeRegistrations.class);
            when(engine.registrations()).thenReturn(registrations);
            when(registrations.rows())
                    .thenReturn(RegistrationRows.builder()
                            .attackers(List.of(attacker(clanId)))
                            .build());

            final RegistrationRows actual = WorldLoopExtension.callInPass(() -> {
                final CHSiegeManager manager = manager();
                manager.loadClanHalls();
                manager.getSiegableHall(HALL).setSiege(engine);
                return manager.registrationRows(HALL);
            });

            assertThat(actual.attackers()).containsExactly(attacker(clanId));
        }
    }
}
