/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.managers.TerritoryWarManager.TerritoryNPCSpawn;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistrantType;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistration;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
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
class TerritoryWarManagerTest {
    private static final int CASTLE_ID = 3;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));

    private TerritoryWarManager manager;

    @BeforeEach
    void createManager() {
        new IdManager(registry);
        manager = new TerritoryWarManager(
                mock(TerritoryRegistrationRepository.class),
                mock(TerritoryStateRepository.class),
                mock(JdbcAggregateOperations.class));
    }

    @Nested
    class RegistrationRows {
        @Test
        void registrationRows_shouldHoldTheRegisteredClansAndMercenaries() {
            final UUID clanId = EntityIds.next();
            final Clan clan = mock(Clan.class);
            when(clan.getPersistentId()).thenReturn(clanId);
            final UUID characterId = EntityIds.next();
            final Player mercenary = mock(Player.class);
            when(mercenary.getObjectId()).thenReturn(registry.handleOf(characterId));
            when(mercenary.getLevel()).thenReturn(85);

            final List<TerritoryRegistration> actual = WorldLoopExtension.callInPass(() -> {
                manager.registerClan(CASTLE_ID, clan);
                manager.registerMerc(CASTLE_ID, mercenary);
                return manager.registrationRows();
            });

            assertThat(actual)
                    .containsExactlyInAnyOrder(
                            new TerritoryRegistration(
                                    new TerritoryRegistration.Key(CASTLE_ID, clanId), TerritoryRegistrantType.CLAN),
                            new TerritoryRegistration(
                                    new TerritoryRegistration.Key(CASTLE_ID, characterId),
                                    TerritoryRegistrantType.MERCENARY));
        }
    }

    @Nested
    class EndTerritoryWar {
        @Test
        void endTerritoryWar_shouldForgetTheHeadquarters() {
            final Int2ObjectMap<Territory> territories =
                    (Int2ObjectMap<Territory>) ReflectionTestUtils.getField(manager, "territoryList");
            // A war needs two of them.
            for (int castleId : List.of(CASTLE_ID, CASTLE_ID + 1)) {
                final Territory territory = manager.new Territory(castleId);
                Arrays.fill(
                        (Object[]) ReflectionTestUtils.getField(territory, "ownedWard"), mock(TerritoryNPCSpawn.class));
                territories.put(castleId, territory);
            }
            final Clan clan = mock(Clan.class);
            when(clan.getCastleId()).thenReturn(CASTLE_ID);
            final SiegeFlag headquarters = mock(SiegeFlag.class);
            final Castle castle = mock(Castle.class, RETURNS_DEEP_STUBS);
            when(castle.getOwnerId()).thenReturn(1);
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastleById(anyInt())).thenReturn(castle);
            final FortManager forts = mock(FortManager.class);
            when(forts.getFortById(anyInt())).thenReturn(mock(Fort.class, RETURNS_DEEP_STUBS));

            try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
                    MockedStatic<FortManager> fortManager = mockStatic(FortManager.class);
                    MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);
                    MockedStatic<GlobalVariablesManager> variables = mockStatic(GlobalVariablesManager.class)) {
                castleManager.when(CastleManager::getInstance).thenReturn(castles);
                fortManager.when(FortManager::getInstance).thenReturn(forts);
                scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
                variables.when(GlobalVariablesManager::getInstance).thenReturn(mock(GlobalVariablesManager.class));
                WorldLoopExtension.runInPass(() -> {
                    manager.setHQForClan(clan, headquarters);
                    manager.endTerritoryWar();

                    assertThat(manager.getHQForClan(clan)).isNull();
                });
            }

            verify(headquarters).deleteMe();
        }
    }

    @Nested
    class GetRegisteredClans {
        @Test
        void getRegisteredClans_shouldReturnACopy_whenAClanRegistersAfterwards() {
            final Clan first = mock(Clan.class);

            final List<Clan> actual = WorldLoopExtension.callInPass(() -> {
                manager.registerClan(CASTLE_ID, first);
                final List<Clan> clans = manager.getRegisteredClans(CASTLE_ID);
                manager.registerClan(CASTLE_ID, mock(Clan.class));
                return clans;
            });

            assertThat(actual).containsExactly(first);
        }

        @Test
        void getRegisteredClans_shouldBeReadOnly() {
            final Clan clan = mock(Clan.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        manager.registerClan(CASTLE_ID, clan);
                        manager.getRegisteredClans(CASTLE_ID).remove(clan);
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getRegisteredClans_shouldReturnNull_whenNoClanRegistered() {
            final List<Clan> actual = WorldLoopExtension.callInPass(() -> manager.getRegisteredClans(CASTLE_ID));

            assertThat(actual).isNull();
        }
    }
}
