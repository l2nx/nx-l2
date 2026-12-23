/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.status.DoorStatus;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DoorInASiegeTest {
    private final Door door = mock(Door.class);

    private static SiegeZone zone(boolean active) {
        final SiegeZone zone = mock(SiegeZone.class);
        when(zone.isActive()).thenReturn(active);
        return zone;
    }

    @Nested
    class IsEnemy {
        @BeforeEach
        void askTheDoor() {
            doCallRealMethod().when(door).isEnemy();
        }

        private void showsHp(boolean shown) {
            when(door.isShowHp()).thenReturn(shown);
        }

        private boolean isEnemy() {
            return WorldLoopExtension.callInPass(door::isEnemy);
        }

        @ParameterizedTest(name = "siege {0}, HP shown {1}")
        @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
        void isEnemy_shouldFollowTheSiegeOfTheCastle(boolean active, boolean hpShown, boolean enemy) {
            final Castle castle = mock(Castle.class);
            final SiegeZone zone = zone(active);
            when(castle.getResidenceId()).thenReturn(1);
            when(castle.getZone()).thenReturn(zone);
            when(door.getCastle()).thenReturn(castle);
            showsHp(hpShown);

            assertThat(isEnemy()).isEqualTo(enemy);
        }

        @ParameterizedTest(name = "siege {0}, HP shown {1}")
        @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
        void isEnemy_shouldFollowTheSiegeOfTheFort(boolean active, boolean hpShown, boolean enemy) {
            final Fort fort = mock(Fort.class);
            final SiegeZone zone = zone(active);
            when(fort.getResidenceId()).thenReturn(101);
            when(fort.getZone()).thenReturn(zone);
            when(door.getFort()).thenReturn(fort);
            showsHp(hpShown);

            assertThat(isEnemy()).isEqualTo(enemy);
        }

        @ParameterizedTest(name = "siege {0}, HP shown {1}")
        @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
        void isEnemy_shouldFollowTheSiegeOfTheHall(boolean active, boolean hpShown, boolean enemy) {
            final SiegableHall hall = mock(SiegableHall.class);
            final SiegeZone zone = zone(active);
            when(hall.isSiegableHall()).thenReturn(true);
            when(hall.getSiegeZone()).thenReturn(zone);
            ReflectionTestUtils.setField(door, "clanHall", hall);
            showsHp(hpShown);

            assertThat(isEnemy()).isEqualTo(enemy);
        }

        @Test
        void isEnemy_shouldBeFalse_whereNobodyLaysASiege() {
            showsHp(true);
            assertThat(isEnemy()).as("no residence").isFalse();

            ReflectionTestUtils.setField(door, "clanHall", mock(ClanHall.class));
            assertThat(isEnemy()).as("a hall without a siege").isFalse();
        }
    }

    @Nested
    class ReduceCurrentHp {
        private final DoorStatus status = mock(DoorStatus.class);

        @BeforeEach
        void hitTheDoor() {
            ReflectionTestUtils.setField(door, "status", status);
            doCallRealMethod().when(door).reduceCurrentHp(anyDouble(), any(), anyBoolean(), anyBoolean(), any());
        }

        @ParameterizedTest(name = "wall {0}, instance {1}, servitor {2}, race {3}")
        @CsvSource({
            "false, false, false, HUMAN, true",
            "true, false, false, HUMAN, false",
            "true, false, false, SIEGE_WEAPON, false",
            "true, false, true, HUMAN, false",
            "true, false, true, SIEGE_WEAPON, true",
            "true, true, false, HUMAN, true"
        })
        void reduceCurrentHp_shouldSpareAWall_fromAllButSiegeWeapons(
                boolean wall, boolean inInstance, boolean servitor, Race race, boolean hurt) {
            when(door.isWall()).thenReturn(wall);
            when(door.isInInstance()).thenReturn(inInstance);
            final Creature attacker = mock(Creature.class);
            final CreatureTemplate template = mock(CreatureTemplate.class);
            when(template.getRace()).thenReturn(race);
            when(attacker.isServitor()).thenReturn(servitor);
            doReturn(template).when(attacker).getTemplate();

            WorldLoopExtension.runInPass(() -> door.reduceCurrentHp(10, attacker, true, false, null));

            verify(status, hurt ? times(1) : never())
                    .reduceHp(anyDouble(), any(), anyBoolean(), anyBoolean(), anyBoolean());
        }
    }
}
