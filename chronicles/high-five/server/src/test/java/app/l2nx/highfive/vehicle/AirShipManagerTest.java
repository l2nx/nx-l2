/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.repository.AirshipLicensesAggregate;
import app.l2nx.highfive.vehicle.repository.AirshipRepository;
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
        private static final int DOCK = 50_600;

        private final ScriptZone zone = mock(ScriptZone.class);
        private final MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
        private final DockKeeper keeper = new DockKeeper() {
            @Override
            public void arrived(Vehicle airship) {
                airship.setInDock(DOCK);
            }

            @Override
            public void left(Vehicle airship) {
                airship.setInDock(0);
            }
        };
        private AirShipManager manager;
        private Vehicle airship;

        @BeforeEach
        void aDockThatWaitsForAnAirship() {
            final ZoneManager zoneManager = mock(ZoneManager.class);
            zones.when(ZoneManager::getInstance).thenReturn(zoneManager);
            when(zoneManager.getZoneById(DOCK, ScriptZone.class)).thenReturn(zone);
            WorldLoopExtension.runInPass(() -> {
                manager = new AirShipManager(mock(AirshipRepository.class), mock(JdbcAggregateOperations.class));
                WorldPartition.writeBehind().move(() -> manager.registerLicense(CLAN));
                manager.registerDock(DOCK, keeper);
                try {
                    airship = manager.getNewAirShip(0, 0, 0, 0, CLAN);
                } catch (NullPointerException e) {
                    final StringBuilder who = new StringBuilder();
                    final app.l2nx.highfive.entity.WorldObject here = mock(app.l2nx.highfive.entity.WorldObject.class);
                    final app.l2nx.highfive.entity.WorldRegion centre = app.l2nx.highfive.entity.World.regionAt(here);
                    for (app.l2nx.highfive.entity.WorldRegion region : centre.getSurroundingRegions()) {
                        final java.util.Collection<app.l2nx.highfive.entity.WorldObject> seen =
                                org.springframework.test.util.ReflectionTestUtils.invokeMethod(region, "visibleObjectsView");
                        for (app.l2nx.highfive.entity.WorldObject object : seen) {
                            who.append("STANDS ").append(object.getClass()).append(" at ").append(object.getX()).append('\n');
                            if (org.mockito.Mockito.mockingDetails(object).isMock()) {
                                who.append(org.mockito.Mockito.mockingDetails(object).printInvocations());
                            }
                        }
                    }
                    throw new IllegalStateException(who.toString(), e);
                }
                manager.expect(DOCK, airship);
            });
        }

        @AfterEach
        void closeZones() {
            WorldLoopExtension.runInPass(() -> manager.putAway(airship));
            zones.close();
        }

        @Test
        void isFree_shouldBeFalse_whileTheAirshipIsOnItsWay_andForAnUnknownDock() {
            assertThat(isFree(DOCK)).isFalse();
            assertThat(isFree(DOCK + 1)).isFalse();
        }

        /** Without fuel it does not get there in time. */
        @Test
        void isFree_shouldBeTrue_onceTheAirshipIsPutAwayOnItsWay() {
            WorldLoopExtension.runInPass(() -> manager.putAway(airship));

            assertThat(isFree(DOCK)).isTrue();
        }

        @Test
        void isFree_shouldBeTrue_onceTheAirshipHasLeftTheDock() {
            when(zone.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(true);
            WorldLoopExtension.runInPass(() -> manager.lookForDock(airship));
            assertThat(isFree(DOCK)).isFalse();
            when(zone.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(false);

            WorldLoopExtension.runInPass(() -> manager.lookForDock(airship));

            assertThat(isFree(DOCK)).isTrue();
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

        private boolean isFree(int dock) {
            return WorldLoopExtension.callInPass(() -> manager.isFree(dock));
        }
    }
}
