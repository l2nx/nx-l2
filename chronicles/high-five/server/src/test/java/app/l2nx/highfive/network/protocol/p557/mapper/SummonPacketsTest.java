/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.replication.view.SummonShown;
import app.l2nx.highfive.world.view.ActivityView;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.HealthView;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.SummonStateView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.wire.SExPetInfo;
import app.l2nx.protocol.game.p557.wire.SPetInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SummonPacketsTest {
    private final NpcLooksView looks = mock(NpcLooksView.class);
    private final SpeedView speed = mock(SpeedView.class);
    private final PlaceView place = mock(PlaceView.class);
    private final ActivityView activity = mock(ActivityView.class);

    @BeforeEach
    void dressAWolf() {
        when(looks.team()).thenReturn(Team.BLUE);
        when(looks.chest()).thenReturn(3_891);
        when(looks.colorEffect()).thenReturn(2);
        when(looks.karma()).thenReturn(5);
        when(speed.run()).thenReturn(119.6);
        when(speed.walk()).thenReturn(60.0);
        when(speed.swimRun()).thenReturn(50.0);
        when(speed.movementMultiplier()).thenReturn(1.5);
        when(speed.running()).thenReturn(true);
    }

    @Test
    void foreign_shouldTellTheShareOfTheHp_neverTheNumber() {
        final HealthView health = mock(HealthView.class);
        when(health.hpShare()).thenReturn(0.341);

        final SExPetInfo actual = SummonPackets.foreign(SummonShown.builder()
                .handle(7)
                .attackable(true)
                .place(place)
                .speed(speed)
                .health(health)
                .looks(looks)
                .activity(activity)
                .build());

        assertThat(actual.appears()).isFalse();
        assertThat(actual.looks().hp()).isEqualTo(35);
        assertThat(actual.looks().maxHp()).isEqualTo(100);
        assertThat(actual.looks().mp()).isZero();
        assertThat(actual.looks().chestItemId()).isEqualTo(3_891);
        assertThat(actual.looks().petForm()).isEqualTo(2);
        assertThat(actual.looks().reputation()).isEqualTo(-5);
    }

    @Test
    void own_shouldTellTheNumbers_andTheSpeedItMovesWith() {
        final VitalsView vitals = mock(VitalsView.class);
        when(vitals.hp()).thenReturn(900.7);
        when(vitals.maxHp()).thenReturn(1_000);
        final SummonStateView state = mock(SummonStateView.class);
        when(state.level()).thenReturn(65);
        when(speed.inWater()).thenReturn(true);

        final SPetInfo actual = SummonPackets.own(OwnSummonShown.builder()
                .handle(7)
                .pet(true)
                .place(place)
                .speed(speed)
                .vitals(vitals)
                .looks(looks)
                .activity(activity)
                .combatStats(mock(CombatStatsView.class))
                .state(state)
                .build());

        assertThat(actual.hp()).isEqualTo(900);
        assertThat(actual.level()).isEqualTo(65);
        assertThat(actual.form()).isEqualTo(2);
        assertThat(actual.speeds().run()).isEqualTo(120);
        assertThat(actual.speeds().flyRun()).isZero();
        assertThat(actual.combat().movementSpeed()).isEqualTo(75);
    }
}
