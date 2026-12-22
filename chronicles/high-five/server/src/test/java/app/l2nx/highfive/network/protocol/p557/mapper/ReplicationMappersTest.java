/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.GroundItemTaken;
import app.l2nx.highfive.replication.view.HealthShown;
import app.l2nx.highfive.replication.view.NpcShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.highfive.world.view.ClanCrests;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SStatusUpdate.Attribute;
import app.l2nx.protocol.game.p557.wire.SDropItem;
import app.l2nx.protocol.game.p557.wire.SExColosseumFenceInfo;
import app.l2nx.protocol.game.p557.wire.SGetItem;
import app.l2nx.protocol.game.p557.wire.SNpcInfo;
import app.l2nx.protocol.game.p557.wire.SServerObjectInfo;
import app.l2nx.protocol.game.p557.wire.SSpawnItem;
import app.l2nx.protocol.game.p557.wire.SStaticObjectInfo;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReplicationMappersTest {
    private static final DoorShown GATE = DoorShown.builder()
            .handle(0x10000001)
            .doorId(19210001)
            .meshIndex(1)
            .targetable(true)
            .enemy(true)
            .showHp(true)
            .hp(750)
            .maxHp(1_000)
            .damage(2)
            .build();
    private static final FenceShown FENCE = FenceShown.builder()
            .handles(List.of(5, 6))
            .state(FenceState.CLOSED)
            .x(1)
            .y(-2)
            .z(3)
            .width(100)
            .length(200)
            .build();

    private static Object packet(ViewEvent event) {
        return Rows.packet(new ReplicationMappers().rows(), event);
    }

    @Test
    void door_shouldCarryItsStateInTheObjectAlone() {
        assertThat(packet(GATE))
                .isEqualTo(SStaticObjectInfo.builder()
                        .staticId(19210001)
                        .objectId(0x10000001)
                        .type(1)
                        .targetable(true)
                        .meshIndex(1)
                        .closed(true)
                        .enemy(true)
                        .hp(750)
                        .maxHp(1_000)
                        .showHp(true)
                        .damage(2)
                        .build());
    }

    @Test
    void staticObject_shouldBeATargetWithoutHp() {
        assertThat(packet(
                        StaticObjectShown.builder().handle(7).staticId(24190101).build()))
                .isEqualTo(SStaticObjectInfo.builder()
                        .staticId(24190101)
                        .objectId(7)
                        .targetable(true)
                        .build());
    }

    @Test
    void fence_shouldBeOnePacketPerLayer() {
        final SExColosseumFenceInfo layer = SExColosseumFenceInfo.builder()
                .objectId(5)
                .state(2)
                .x(1)
                .y(-2)
                .z(3)
                .width(100)
                .length(200)
                .build();

        assertThat(packet(FENCE))
                .isEqualTo(List.of(layer, layer.toBuilder().objectId(6).build()));
    }

    @Test
    void npc_shouldCarryWhatEverybodySeesOfIt() {
        final SNpcInfo actual = (SNpcInfo) packet(npc(false));

        assertThat(actual)
                .isEqualTo(SNpcInfo.builder()
                        .objectId(7)
                        .attackable(true)
                        .npcId(20_120)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .heading(4)
                        .attackSpeed(278)
                        .castSpeed(333)
                        .movementMultiplier(1.1)
                        .attackSpeedMultiplier(1.2)
                        .rightHandItemId(15)
                        .running(true)
                        .waterOrFlight(2)
                        .team(2)
                        .hp(62)
                        .mp(44)
                        .maxHp(100)
                        .maxMp(50)
                        .reputation(-240)
                        .clan(SNpcInfo.Clan.builder().clanId(5).crestId(6).build())
                        .inCombat(true)
                        .nameShown(true)
                        .visualEffectIds(List.of(2, 33))
                        .build());
    }

    @Test
    void npc_shouldHaveAPacketOfItsOwn_whenItNeverMoves() {
        assertThat(packet(npc(true)))
                .isEqualTo(SServerObjectInfo.builder()
                        .objectId(7)
                        .npcId(20_120)
                        .attackable(true)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .heading(4)
                        .collisionRadius(9.5)
                        .collisionHeight(24.25)
                        .hp(62)
                        .maxHp(100)
                        .build());
    }

    @Test
    void health_shouldBeNobodysDoing() {
        assertThat(packet(new HealthShown(7, 62, 100)))
                .isEqualTo(SStatusUpdate.builder()
                        .objectId(7)
                        .attributes(List.of(
                                new Attribute(SStatusUpdate.MAX_HP, 100), new Attribute(SStatusUpdate.CUR_HP, 62)))
                        .build());
    }

    @Test
    void groundItem_shouldLieWhereItFell_withItsEnchant() {
        final GroundItemShown sword = groundItem().enchant(5).augmented(true).build();
        final SSpawnItem lying = SSpawnItem.builder()
                .objectId(7)
                .itemId(1_001)
                .x(1)
                .y(-2)
                .z(3)
                .count(1)
                .enchant(5)
                .augmented(true)
                .build();

        assertThat(packet(sword)).isEqualTo(lying);
        assertThat(packet(new GroundItemFell(9, sword)))
                .isEqualTo(SDropItem.builder()
                        .dropperId(9)
                        .objectId(7)
                        .itemId(1_001)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .count(1)
                        .enchant(5)
                        .augmented(true)
                        .build());
    }

    @Test
    void groundItem_shouldShowAPileAsOne() {
        final SSpawnItem actual = (SSpawnItem) packet(groundItem().count(57L).build());

        assertThat(actual.stackable()).isTrue();
        assertThat(actual.count()).isEqualTo(57);
    }

    @Test
    void groundItem_shouldBeTakenBySomebody() {
        assertThat(packet(new GroundItemTaken(7, 9, place()))).isEqualTo(new SGetItem(9, 7, 1, -2, 3));
    }

    private static GroundItemShown.GroundItemShownBuilder groundItem() {
        return GroundItemShown.builder().handle(7).displayId(1_001).place(place());
    }

    private static PlaceView place() {
        final PlaceView place = mock(PlaceView.class);
        when(place.x()).thenReturn(1);
        when(place.y()).thenReturn(-2);
        when(place.z()).thenReturn(3);
        when(place.heading()).thenReturn(4);
        return place;
    }

    private static NpcShown npc(boolean immobile) {
        final PlaceView place = place();
        final SpeedView speed = mock(SpeedView.class);
        when(speed.attackSpeed()).thenReturn(278);
        when(speed.castSpeed()).thenReturn(333);
        when(speed.movementMultiplier()).thenReturn(1.1);
        when(speed.attackMultiplier()).thenReturn(1.2);
        when(speed.running()).thenReturn(true);
        when(speed.flying()).thenReturn(true);
        final VitalsView vitals = mock(VitalsView.class);
        when(vitals.hp()).thenReturn(62.9);
        when(vitals.mp()).thenReturn(44.0);
        when(vitals.maxHp()).thenReturn(100);
        when(vitals.maxMp()).thenReturn(50);
        final NpcLooksView looks = mock(NpcLooksView.class);
        when(looks.displayId()).thenReturn(20_120);
        when(looks.name()).thenReturn(null);
        when(looks.title()).thenReturn(null);
        when(looks.collisionRadius()).thenReturn(9.5);
        when(looks.collisionHeight()).thenReturn(24.25);
        when(looks.rightHand()).thenReturn(15);
        when(looks.leftHand()).thenReturn(null);
        when(looks.visualEffects()).thenReturn(2);
        when(looks.specialVisualEffects()).thenReturn(1);
        when(looks.karma()).thenReturn(240);
        when(looks.team()).thenReturn(Team.RED);
        when(looks.crests())
                .thenReturn(ClanCrests.builder().clanId(5).crestId(6).build());
        when(looks.nameShown()).thenReturn(true);
        when(looks.immobile()).thenReturn(immobile);
        return NpcShown.builder()
                .handle(7)
                .attackable(true)
                .place(place)
                .speed(speed)
                .vitals(vitals)
                .looks(looks)
                .activity(() -> true)
                .build();
    }
}
