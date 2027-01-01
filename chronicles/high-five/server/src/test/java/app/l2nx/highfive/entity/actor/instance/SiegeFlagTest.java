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
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarHeadquartersRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRuinRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryWarHeadquarters;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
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
        private static final int CASTLE_ID = 1;

        private final UUID clanId = UUID.randomUUID();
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
            when(clan.getPersistentId()).thenReturn(clanId);
            when(clan.getCastleId()).thenReturn(CASTLE_ID);
            WorldLoopExtension.runInPass(() -> {
                final Territory territory = war.new Territory(CASTLE_ID);
                territory.setOwnerClan(clan);
                ((Int2ObjectMap<Territory>) ReflectionTestUtils.getField(war, "territoryList"))
                        .put(CASTLE_ID, territory);
            });
        }

        @Test
        void die_shouldLeaveTheClanItsFlagOnly_whenItsOutpostDies() {
            final SiegeFlag flag = stand(false);
            final SiegeFlag outpost = stand(true);

            kill(outpost);

            assertThat(flagOfTheClan()).isSameAs(flag);
            assertThat(outpostOfTheTerritory()).isNull();
            assertThat(WorldLoopExtension.callInPass(war::headquartersRows))
                    .extracting(TerritoryWarHeadquarters::id)
                    .containsExactly(new TerritoryWarHeadquarters.Key(clanId, false));
            assertThat(WorldLoopExtension.callInPass(outpost::isDecayed))
                    .as("no body is left to revive")
                    .isTrue();
        }

        @Test
        void die_shouldLeaveTheTerritoryWithoutAnOutpost_whenTheClanHasLostItsCastle() {
            final SiegeFlag outpost = stand(true);
            when(clan.getCastleId()).thenReturn(0);

            kill(outpost);

            assertThat(outpostOfTheTerritory()).isNull();
        }

        @Test
        void die_shouldLeaveTheClanItsOutpostOnly_whenTheFlagDies() {
            final SiegeFlag flag = stand(false);
            final SiegeFlag outpost = stand(true);

            kill(flag);

            assertThat(flagOfTheClan()).isNull();
            assertThat(WorldLoopExtension.callInPass(flag::isDecayed))
                    .as("no body is left to revive")
                    .isTrue();
            assertThat(outpostOfTheTerritory()).isSameAs(outpost);
            assertThat(WorldLoopExtension.callInPass(outpost::isDecayed)).isFalse();
        }

        private SiegeFlag stand(boolean outpost) {
            return TestNpcs.builtOnTheLoop(() -> {
                final SiegeFlag built = new SiegeFlag(leader, TestNpcs.template(), false, outpost);
                if (outpost) {
                    war.setHQForClan(clan, built);
                } else {
                    war.addClanFlag(clan, built);
                }
                return built;
            });
        }

        private void kill(SiegeFlag target) {
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
            try (MockedStatic<ZoneManager> manager = mockStatic(ZoneManager.class);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
                manager.when(ZoneManager::getInstance).thenReturn(zones);
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                WorldLoopExtension.runInPass(() -> target.doDie(null));
            }
        }

        private SiegeFlag flagOfTheClan() {
            return WorldLoopExtension.callInPass(() -> war.getFlagForClan(clan));
        }

        private SiegeFlag outpostOfTheTerritory() {
            return WorldLoopExtension.callInPass(
                    () -> war.getTerritory(CASTLE_ID).getHQ());
        }
    }
}
