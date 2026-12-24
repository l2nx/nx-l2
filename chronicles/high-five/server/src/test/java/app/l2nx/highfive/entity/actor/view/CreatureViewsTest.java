/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.view.SpeedView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class CreatureViewsTest {
    private final Player player = mock(Player.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);
    private final MockedStatic<Helm> helm = mockStatic(Helm.class);

    @AfterEach
    void closeStatics() {
        ships.close();
        helm.close();
    }

    @Nested
    class Vitals {
        private final Creature creature = mock(Creature.class);
        private final CreatureVitals vitals = new CreatureVitals(creature);

        @Test
        void hpShare_shouldBeThePartOfTheMaximum() {
            when(creature.getCurrentHp()).thenReturn(150.0);
            when(creature.getMaxHp()).thenReturn(600);

            assertThat(vitals.hpShare()).isEqualTo(0.25);
        }

        @Test
        void cpShare_shouldBeZero_whenTheCreatureHasNoCp() {
            assertThat(vitals.cpShare()).isZero();
        }

        @Test
        void hpShare_shouldNotTellAFeignedDeath() {
            when(creature.isAlikeDead()).thenReturn(true);
            when(creature.getCurrentHp()).thenReturn(150.0);
            when(creature.getMaxHp()).thenReturn(600);

            assertThat(vitals.looksDead()).isTrue();
            assertThat(vitals.hpShare()).isZero();
        }
    }

    @Nested
    class Speed {
        private final Creature creature = mock(Creature.class);

        @Test
        void run_shouldLeaveOutTheMultiplier() {
            when(creature.getRunSpeed()).thenReturn(180.0);
            when(creature.getMovementSpeedMultiplier()).thenReturn(1.5);

            assertThat(new CreatureSpeed(creature).run()).isCloseTo(120, within(1e-9));
        }

        @Test
        void flying_shouldStay_whenTheMountGoesIntoWater() {
            when(creature.isFlying()).thenReturn(true);
            when(creature.isInsideZone(ZoneId.WATER)).thenReturn(true);

            final SpeedView speed = new CreatureSpeed(creature);

            assertThat(speed.flying()).isTrue();
            assertThat(speed.inWater()).isTrue();
        }
    }

    @Nested
    class Glow {
        @Test
        void enchantEffect_shouldBeNone_whenTheWeaponIsNotInTheHands() {
            when(player.getEnchantEffect()).thenReturn(16);
            final PlayerEquipment equipment = new PlayerEquipment(player);
            assertThat(equipment.enchantEffect()).isEqualTo(16);

            when(player.isMounted()).thenReturn(true);
            assertThat(equipment.enchantEffect()).isZero();
        }

        @Test
        void enchantEffect_shouldBeNone_whenThePlayerSteersAnAirship() {
            when(player.getEnchantEffect()).thenReturn(16);
            helm.when(() -> Helm.isHeldBy(player)).thenReturn(true);

            assertThat(new PlayerEquipment(player).enchantEffect()).isZero();
        }
    }

    @Nested
    class Absence {
        @Test
        void ids_shouldBeNull_whenThereIsNothing() {
            final PlayerAppearance appearance = mock(PlayerAppearance.class);
            when(player.getAppearance()).thenReturn(appearance);
            when(appearance.getVisibleTitle()).thenReturn("");
            final PlayerLooks looks = new PlayerLooks(player);
            final PlayerClan clan = new PlayerClan(player);

            assertThat(looks.title()).isNull();
            assertThat(looks.transformationId()).isNull();
            assertThat(WorldLoopExtension.<Integer>callInPass(looks::mountNpcId))
                    .isNull();
            assertThat(looks.agathionId()).isNull();
            assertThat(clan.clanId()).isNull();
            assertThat(clan.allianceCrestId()).isNull();
            assertThat(WorldLoopExtension.<Integer>callInPass(new PlayerStanding(player)::cursedWeaponLevel))
                    .isNull();
            assertThat(new ObjectPlace(player).vehicle()).isNull();
        }

        @Test
        void attackElement_shouldBeNull_whenTheAttackHasNone() {
            when(player.getAttackElement()).thenReturn((byte) -2);
            assertThat(new CreatureCombatStats(player).attackElement()).isNull();

            when(player.getAttackElement()).thenReturn((byte) 0);
            assertThat(new CreatureCombatStats(player).attackElement()).isZero();
        }

        @Test
        void vehicle_shouldBeTheHandleOfTheBoat() {
            final Vehicle boat = mock(Vehicle.class);
            when(boat.getObjectId()).thenReturn(9);
            ships.when(() -> Vehicle.of(player)).thenReturn(boat);

            assertThat(new ObjectPlace(player).vehicle()).isEqualTo(9);
        }
    }
}
