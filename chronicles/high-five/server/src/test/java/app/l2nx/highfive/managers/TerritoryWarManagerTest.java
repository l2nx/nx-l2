/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistrantType;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistration;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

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
