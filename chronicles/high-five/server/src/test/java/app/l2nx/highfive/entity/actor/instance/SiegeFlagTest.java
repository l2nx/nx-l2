/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.Setting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarHeadquartersRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRuinRepository;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeFlagTest {
    @Nested
    class DieInATerritoryWar {
        private final Clan clan = mock(Clan.class);
        private final Player leader = mock(Player.class);
        private TerritoryWarManager war;

        @BeforeEach
        void beginAWar() {
            new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
            war = new TerritoryWarManager(
                    mock(TerritoryRegistrationRepository.class),
                    mock(TerritoryStateRepository.class),
                    mock(TerritoryWarRepository.class),
                    mock(TerritoryWarRuinRepository.class),
                    mock(TerritoryWarHeadquartersRepository.class),
                    mock(JdbcAggregateOperations.class),
                    Setting.of(TerritoryWarSettings.class).get());
            ReflectionTestUtils.setField(war, "twInProgress", true);
            when(leader.getClan()).thenReturn(clan);
        }

        @Test
        void die_shouldLeaveTheFlagOfTheClan_whenItsOutpostDies() {
            final SiegeFlag flag = stand(false);
            final SiegeFlag outpost = stand(true);

            kill(outpost);

            assertThat(flagOfTheClan()).isSameAs(flag);
        }

        @Test
        void die_shouldLeaveTheClanWithoutAFlag_whenTheFlagDies() {
            final SiegeFlag flag = stand(false);

            kill(flag);

            assertThat(flagOfTheClan()).isNull();
        }

        private SiegeFlag stand(boolean outpost) {
            return TestNpcs.builtOnTheLoop(() -> {
                final SiegeFlag built = new SiegeFlag(leader, TestNpcs.template(), false, outpost);
                if (!outpost) {
                    war.addClanFlag(clan, built);
                }
                return built;
            });
        }

        private void kill(SiegeFlag target) {
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
            try (MockedStatic<ZoneManager> manager = mockStatic(ZoneManager.class)) {
                manager.when(ZoneManager::getInstance).thenReturn(zones);
                WorldLoopExtension.runInPass(() -> target.doDie(null));
            }
        }

        private SiegeFlag flagOfTheClan() {
            return WorldLoopExtension.callInPass(() -> war.getFlagForClan(clan));
        }
    }
}
