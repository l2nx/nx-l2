/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GatesTest {
    private final Door door = mock(Door.class);

    private static SiegeZone zone(boolean active) {
        final SiegeZone zone = mock(SiegeZone.class);
        when(zone.isActive()).thenReturn(active);
        return zone;
    }

    @Nested
    class IsEnemy {
        private void showsHp(boolean shown) {
            when(door.isShowHp()).thenReturn(shown);
        }

        private boolean isEnemy() {
            return WorldLoopExtension.callInPass(() -> Gates.isEnemy(door));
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
            when(hall.getSiegeZone()).thenReturn(zone);
            when(door.getClanHall()).thenReturn(hall);
            showsHp(hpShown);

            assertThat(isEnemy()).isEqualTo(enemy);
        }

        @Test
        void isEnemy_shouldBeFalse_whereNobodyLaysASiege() {
            showsHp(true);
            assertThat(isEnemy()).as("no residence").isFalse();

            when(door.getClanHall()).thenReturn(mock(ClanHall.class));
            assertThat(isEnemy()).as("a hall without a siege").isFalse();
        }
    }

    @Nested
    class CanBeHurtBy {
        @BeforeEach
        void askTheDoor() {
            when(door.canBeHurtBy(any(), anyBoolean(), any())).thenCallRealMethod();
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
        void canBeHurtBy_shouldSpareAWall_fromAllButSiegeWeapons(
                boolean wall, boolean inInstance, boolean servitor, Race race, boolean hurt) {
            when(door.isWall()).thenReturn(wall);
            when(door.isInInstance()).thenReturn(inInstance);
            final Creature attacker = mock(Creature.class);
            final CreatureTemplate template = mock(CreatureTemplate.class);
            when(template.getRace()).thenReturn(race);
            when(attacker.isServitor()).thenReturn(servitor);
            doReturn(template).when(attacker).getTemplate();

            WorldLoopExtension.runInPass(() -> {
                assertThat(door.canBeHurtBy(attacker, false, null)).isEqualTo(hurt);
                assertThat(door.canBeHurtBy(attacker, true, null))
                        .as("by a wound that goes on")
                        .isFalse();
            });
        }
    }

    @Nested
    class Destroyed {
        private void destroy(boolean told) {
            try (MockedStatic<Replication> replication = mockStatic(Replication.class)) {
                WorldLoopExtension.runInPass(() -> Gates.destroyed(door));
                replication.verify(
                        () -> Replication.emit(door, MessageShown.of(MessageKey.THE_CASTLE_GATE_HAS_BEEN_DESTROYED)),
                        times(told ? 1 : 0));
            }
        }

        @ParameterizedTest(name = "in a siege: {0}")
        @ValueSource(booleans = {true, false})
        void destroyed_shouldBeTold_inASiegeOfTheCastle(boolean siege) {
            final Castle castle = mock(Castle.class, RETURNS_DEEP_STUBS);
            when(castle.getResidenceId()).thenReturn(1);
            when(castle.getSiege().isInProgress()).thenReturn(siege);
            when(door.getCastle()).thenReturn(castle);

            destroy(siege);
        }

        @ParameterizedTest(name = "in a siege: {0}")
        @ValueSource(booleans = {true, false})
        void destroyed_shouldBeTold_inASiegeOfTheFort(boolean siege) {
            final Fort fort = mock(Fort.class, RETURNS_DEEP_STUBS);
            when(fort.getResidenceId()).thenReturn(101);
            when(fort.getSiege().isInProgress()).thenReturn(siege);
            when(door.getFort()).thenReturn(fort);

            destroy(siege);
        }

        @ParameterizedTest(name = "in a siege: {0}")
        @ValueSource(booleans = {true, false})
        void destroyed_shouldBeTold_inASiegeOfTheHall(boolean siege) {
            final SiegableHall hall = mock(SiegableHall.class);
            when(hall.isInSiege()).thenReturn(siege);
            when(door.getClanHall()).thenReturn(hall);

            destroy(siege);
        }
    }

    @ParameterizedTest(name = "cabal {0}")
    @CsvSource({"0, 1, 1", "1, 0.5, 0.6", "2, 1.5, 1.6"})
    @ResourceLock("FeatureConfig")
    void multipliers_shouldDependOnWhoHoldsTheSealOfStrife(int cabal, double pDef, double mDef) {
        final double[] before = {
            FeatureConfig.ALT_SIEGE_DAWN_GATES_PDEF_MULT,
            FeatureConfig.ALT_SIEGE_DUSK_GATES_PDEF_MULT,
            FeatureConfig.ALT_SIEGE_DAWN_GATES_MDEF_MULT,
            FeatureConfig.ALT_SIEGE_DUSK_GATES_MDEF_MULT
        };
        final SevenSigns signs = mock(SevenSigns.class);
        when(signs.getSealOwner(SevenSigns.SEAL_STRIFE)).thenReturn(cabal);
        try (MockedStatic<SevenSigns> sevenSigns = mockStatic(SevenSigns.class)) {
            sevenSigns.when(SevenSigns::getInstance).thenReturn(signs);
            set(cabal == SevenSigns.CABAL_DAWN, pDef, mDef);

            assertThat(Gates.pDefMultiplier()).isEqualTo(pDef);
            assertThat(Gates.mDefMultiplier()).isEqualTo(mDef);
        } finally {
            FeatureConfig.ALT_SIEGE_DAWN_GATES_PDEF_MULT = before[0];
            FeatureConfig.ALT_SIEGE_DUSK_GATES_PDEF_MULT = before[1];
            FeatureConfig.ALT_SIEGE_DAWN_GATES_MDEF_MULT = before[2];
            FeatureConfig.ALT_SIEGE_DUSK_GATES_MDEF_MULT = before[3];
        }
    }

    /** The other side gets a number that would show if it were taken. */
    private static void set(boolean dawn, double pDef, double mDef) {
        FeatureConfig.ALT_SIEGE_DAWN_GATES_PDEF_MULT = dawn ? pDef : 9;
        FeatureConfig.ALT_SIEGE_DUSK_GATES_PDEF_MULT = dawn ? 9 : pDef;
        FeatureConfig.ALT_SIEGE_DAWN_GATES_MDEF_MULT = dawn ? mDef : 9;
        FeatureConfig.ALT_SIEGE_DUSK_GATES_MDEF_MULT = dawn ? 9 : mDef;
    }
}
