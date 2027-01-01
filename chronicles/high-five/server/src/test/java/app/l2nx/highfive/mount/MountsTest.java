/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.movement.Perils;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class MountsTest {
    private static final int WYVERN = 12_621;
    private static final int STRIDER = 12_526;
    private static final int GROUND = -3_000;
    private static final int HIGH_IN_THE_AIR = GROUND + 1_000;
    private static final int RENT_SECONDS = 30;
    private static final Duration UNTIL_A_MEAL = Duration.ofSeconds(10);
    private static final Duration UNTIL_THE_RENT_IS_OVER = Duration.ofSeconds(RENT_SECONDS);

    private final Player rider = mock(Player.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private MockedStatic<ZoneManager> zoneManager;
    private Object breathBefore;

    @BeforeEach
    void setUp() {
        when(rider.getLevel()).thenReturn(70);
        when(rider.disarmWeapons()).thenReturn(true);
        when(rider.disarmShield()).thenReturn(true);
        when(rider.getEffectList()).thenReturn(mock(EffectList.class));
        when(rider.getPort()).thenReturn(mock(ClientPort.class));

        zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        breathBefore = exchangeWyvernBreath(mock(Skill.class));
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(GROUND);
        WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
        exchangeWyvernBreath(breathBefore);
        zoneManager.close();
    }

    @Nested
    class Eat {
        @Test
        void eat_shouldEndTheRideAndBringTheRiderToTown_whenTheWyvernIsOutOfFood() {
            rideWithOneMealLeft(WYVERN);
            when(rider.getZ()).thenReturn(HIGH_IN_THE_AIR);

            WorldLoopExtension.passAfter(UNTIL_A_MEAL);
            WorldLoopExtension.passAfter(UNTIL_A_MEAL);

            assertThat(ridden()).isEqualTo(MountType.NONE);
            verify(rider).teleToLocation(TeleportWhereType.TOWN);
            verify(rider).tell(any(MessageKey.class));
            verify(rider).tell(MessageKey.YOU_ARE_OUT_OF_FEED_MOUNT_STATUS_CANCELED);
        }

        @Test
        void eat_shouldLeaveTheRiderInPlace_whenTheStriderIsOutOfFood() {
            rideWithOneMealLeft(STRIDER);

            WorldLoopExtension.passAfter(UNTIL_A_MEAL);

            assertThat(ridden()).isEqualTo(MountType.NONE);
            verify(rider, never()).teleToLocation(any(TeleportWhereType.class));
        }

        @Test
        void eat_shouldShowTheRiderOnceMore_whenItHasLandedInWater() {
            when(zones.getZone(anyInt(), anyInt(), anyInt(), eq(WaterZone.class)))
                    .thenReturn(mock(WaterZone.class));
            rideWithOneMealLeft(STRIDER);
            WorldLoopExtension.runInPass(() -> Perils.holdBreath(rider));
            WorldLoopExtension.passAfter(UNTIL_A_MEAL);
            clearInvocations(rider);

            WorldLoopExtension.passAfter(Duration.ofMillis(1_500));

            verify(rider).broadcastUserInfo();
        }

        private void rideWithOneMealLeft(int npcId) {
            when(rider.getZ()).thenReturn(GROUND);
            WorldLoopExtension.runInPass(() -> {
                Mounts.mount(rider, npcId, true);
                Mounts.feed(rider, 1 - Mounts.foodOf(rider));
            });
        }
    }

    @Nested
    class Rent {
        @ParameterizedTest(name = "at {0}, may land: {1}, ways to town: {2}")
        @CsvSource({HIGH_IN_THE_AIR + ", true, 1", GROUND + ", true, 0", GROUND + ", false, 1"})
        void rent_shouldEndWithItsTime(int z, boolean mayLand, int waysToTown) {
            when(rider.getZ()).thenReturn(z);
            when(rider.isInsideZone(ZoneId.NO_LANDING)).thenReturn(!mayLand);
            rentAWyvern();

            WorldLoopExtension.passAfter(UNTIL_THE_RENT_IS_OVER);
            WorldLoopExtension.passAfter(UNTIL_THE_RENT_IS_OVER);

            assertThat(ridden()).isEqualTo(MountType.NONE);
            verify(rider, times(waysToTown)).teleToLocation(TeleportWhereType.TOWN);
            verify(rider, never()).tell(any(MessageKey.class));
        }

        @Test
        void rent_shouldHaveNoTimer_whenTheRiderHasLeftTheGame() {
            when(rider.getZ()).thenReturn(HIGH_IN_THE_AIR);
            rentAWyvern();
            WorldLoopExtension.runInPass(() -> Mounts.leaveTheGame(rider));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            clearInvocations(rider);

            WorldLoopExtension.passAfter(UNTIL_THE_RENT_IS_OVER);

            verify(rider, never()).tell(any(MessageKey.class));
            verify(rider, never()).broadcastUserInfo();
            verify(rider, never()).teleToLocation(any(TeleportWhereType.class));
        }
    }

    @Nested
    class EndRent {
        @ParameterizedTest(name = "with the button: {0}")
        @ValueSource(booleans = {true, false})
        void endRent_shouldBeRefused_whenTheRiderIsHighInTheAir(boolean withTheButton) {
            when(rider.getZ()).thenReturn(HIGH_IN_THE_AIR);
            rentAWyvern();

            WorldLoopExtension.runInPass(() -> {
                if (withTheButton) {
                    Mounts.mountOrDismount(rider, null);
                } else {
                    Mounts.endRent(rider);
                }
            });

            assertThat(ridden()).isEqualTo(MountType.WYVERN);
            verify(rider).tell(MessageKey.YOU_CANNOT_DISMOUNT_FROM_THIS_ELEVATION);
            verify(rider, never()).teleToLocation(any(TeleportWhereType.class));
        }
    }

    private void rentAWyvern() {
        WorldLoopExtension.runInPass(() -> Mounts.rent(rider, WYVERN, RENT_SECONDS));
        assertThat(ridden()).isEqualTo(MountType.WYVERN);
    }

    private MountType ridden() {
        return WorldLoopExtension.callInPass(() -> Mounts.typeOf(rider));
    }

    /** A common skill is looked up once for the whole run of the tests. */
    private static Object exchangeWyvernBreath(Object skill) {
        final Object holder = ReflectionTestUtils.getField(CommonSkill.WYVERN_BREATH, "holder");
        final Object before = ReflectionTestUtils.getField(holder, "skill");
        ReflectionTestUtils.setField(holder, "skill", skill);
        return before;
    }
}
