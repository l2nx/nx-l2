/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.repository.AirshipLicensesAggregate;
import app.l2nx.highfive.vehicle.repository.AirshipRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AirShipManagerTest {
    private static final int CLAN = 268_200_001;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class RegisterLicense {
        @Test
        void registerLicense_shouldCommitWithTheMoveThatTakesTheLicence() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final AirShipManager manager =
                        new AirShipManager(mock(AirshipRepository.class), mock(JdbcAggregateOperations.class));
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(EntityIds.next());
                    manager.registerLicense(CLAN);
                });
                return List.of(
                        manager.hasAirShipLicense(CLAN),
                        WorldPartition.writeBehind().isLinked(AggregateIds.named(AirshipLicensesAggregate.TYPE)));
            });

            assertThat(actual).containsExactly(true, true);
        }
    }

    @Nested
    class IsFree {
        private static final Location ANYWHERE = new Location(1_000, 0, 0);
        private static final AirshipDock DOCK = AirshipDock.builder()
                .zoneId(50_600)
                .summonedAt(new Location(0, 0, 0))
                .arrival(List.of(new VehiclePathPoint(1_000, 0, 0)))
                .departure(List.of(new VehiclePathPoint(2_000, 0, 0)))
                .ashore(ANYWHERE)
                .destinations(List.of(
                        new AirshipDock.Destination(new Location(5_000, 0, 0), 0),
                        new AirshipDock.Destination(new Location(9_000, 0, 0), 50)))
                .build();

        private final ScriptZone zone = mock(ScriptZone.class);
        private final MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
        private AirShipManager manager;
        private Vehicle airship;

        @BeforeEach
        void aDockThatWaitsForAnAirship() {
            final ZoneManager zoneManager = mock(ZoneManager.class);
            zones.when(ZoneManager::getInstance).thenReturn(zoneManager);
            when(zoneManager.getZoneById(DOCK.zoneId(), ScriptZone.class)).thenReturn(zone);
            WorldLoopExtension.runInPass(() -> {
                manager = new AirShipManager(mock(AirshipRepository.class), mock(JdbcAggregateOperations.class));
                WorldPartition.writeBehind().move(() -> manager.registerLicense(CLAN));
                manager.openDock(DOCK);
                airship = manager.summon(DOCK, CLAN);
            });
        }

        @AfterEach
        void closeZones() {
            WorldLoopExtension.runInPass(() -> manager.putAway(airship));
            zones.close();
        }

        @Test
        void isFree_shouldBeFalse_whileTheAirshipIsOnItsWay() {
            assertThat(isFree()).isFalse();
        }

        /** Without fuel it does not get there in time. */
        @Test
        void isFree_shouldBeTrue_onceTheAirshipIsPutAwayOnItsWay() {
            WorldLoopExtension.runInPass(() -> manager.putAway(airship));

            assertThat(isFree()).isTrue();
        }

        @Test
        void isFree_shouldBeTrue_onceTheAirshipHasLeftTheDock() {
            when(zone.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(true);
            WorldLoopExtension.runInPass(() -> manager.lookForDock(airship));
            assertThat(isFree()).isFalse();
            when(zone.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(false);

            WorldLoopExtension.runInPass(() -> manager.lookForDock(airship));

            assertThat(isFree()).isTrue();
        }

        @Test
        void airship_shouldLeaveTheDockAfterFiveMinutes_whenNobodyIsOnBoard() {
            when(zone.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                Voyages.stop(airship);
                manager.lookForDock(airship);
            });

            WorldLoopExtension.passAfter(Duration.ofMinutes(5).minusSeconds(1));
            assertThat(WorldLoopExtension.<Boolean>callInPass(airship::isMoving))
                    .isFalse();
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(WorldLoopExtension.<Boolean>callInPass(airship::isMoving))
                    .isTrue();
        }

        @Test
        void destination_shouldBeTheOneOfThatNumber_andTheWayToItBeginWithTheWayOut() {
            final VehiclePathPoint[] way = WorldLoopExtension.callInPass(() -> manager.wayTo(
                    DOCK.zoneId(), manager.destination(DOCK.zoneId(), 0).orElseThrow()));

            assertThat(way).extracting(VehiclePathPoint::getX).containsExactly(2_000, 9_000);
            assertThat(WorldLoopExtension.<List<Boolean>>callInPass(() -> List.of(
                            manager.destination(DOCK.zoneId(), -2).isPresent(),
                            manager.destination(DOCK.zoneId(), -1).isPresent(),
                            manager.destination(DOCK.zoneId(), 1).isPresent())))
                    .containsExactly(false, true, false);
        }

        @Test
        void paySummon_shouldTakeThePriceOnce_untilTheAirshipIsPutAway() {
            final Player player = mock(Player.class);
            when(player.getClanId()).thenReturn(CLAN);
            final ItemHolder price = new ItemHolder(13_277, 5);
            try (MockedStatic<Items> items = mockStatic(Items.class)) {
                items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(false, true);

                final List<Boolean> paid = WorldLoopExtension.callInPass(() -> List.of(
                        manager.paySummon(player, price, null),
                        manager.paySummon(player, price, null),
                        manager.paySummon(player, price, null)));

                assertThat(paid).as("too few, paid, paid already").containsExactly(false, true, true);
                items.verify(() -> Items.chargeAll(any(), eq(player), eq(List.of(price)), any()), times(2));
            }
        }

        /** Whoever still knows the last airship, by an id or in a set, must not find the next one there. */
        @Test
        void getNewAirShip_shouldGiveTheClanAnotherOne_withIdsOfItsOwnAndTheFuelOfTheLicence() {
            final Vehicle last = airship;
            final int lastHelm = WorldLoopExtension.callInPass(() -> last.helm().handle());
            WorldLoopExtension.runInPass(() -> {
                last.helm().setFuel(77);
                manager.putAway(last);
            });

            airship = WorldLoopExtension.callInPass(() -> manager.getNewAirShip(0, 0, 0, 0, CLAN));

            WorldLoopExtension.runInPass(() -> {
                assertThat(airship).isNotEqualTo(last);
                assertThat(airship.getObjectId()).isNotEqualTo(last.getObjectId());
                assertThat(airship.helm().handle()).isNotEqualTo(lastHelm);
                assertThat(airship.helm().captain()).isNull();
                assertThat(airship.helm().fuel()).isEqualTo(77);
            });
        }

        private boolean isFree() {
            return WorldLoopExtension.callInPass(() -> manager.isFree(DOCK));
        }
    }
}
