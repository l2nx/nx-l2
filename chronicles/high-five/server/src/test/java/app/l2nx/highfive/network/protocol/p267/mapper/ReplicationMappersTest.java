/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.GroundItemFell;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.GroundItemTaken;
import app.l2nx.highfive.replication.view.HealthShown;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.RelationsShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.highfive.world.combat.Relation;
import app.l2nx.highfive.world.combat.Relations;
import app.l2nx.highfive.world.view.PlaceView;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

    private static final GroundItemShown PILE = GroundItemShown.builder()
            .handle(0x10000001)
            .displayId(57)
            .place(new Place(1, -2, 3))
            .count(1_000L)
            .build();
    private static final String PILE_FIELDS = "01000010" + "39000000" + "01000000" + "feffffff" + "03000000";

    private record Place(int x, int y, int z) implements PlaceView {
        @Override
        public int heading() {
            return 0;
        }

        @Override
        public Integer vehicle() {
            return null;
        }
    }

    private static List<String> frames(ViewEvent event) {
        return new P267Mappers(List.of(), List.of(new ReplicationMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT).stream()
                        .map(ReplicationMappersTest::hex)
                        .toList();
    }

    private static String hex(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }

    @Test
    void despawned_shouldBeTheDeleteObjectOfTheHandle() {
        assertThat(frames(new Despawned(0x10000001))).containsExactly("0801000010" + "01000000");
    }

    @Test
    void door_shouldBeTheObjectAndThenItsStatus() {
        assertThat(frames(GATE))
                .containsExactly(
                        "9f111f2501010000100100000001000000010000000100000001000000ee020000e80300000100000002000000",
                        "4d01000010010000000200000001000000111f2501ee020000e8030000");
    }

    @ParameterizedTest(name = "{0}, place in the party {1}")
    @CsvSource({
        "CLAN_MEMBER, , 40000000",
        "CLAN_LEADER, , 80000000",
        "SAME_CLAN, , 00010000",
        "IN_SIEGE, , 00020000",
        "SIEGE_ATTACKER, , 00040000",
        "SIEGE_ALLY, , 00080000",
        "SIEGE_ENEMY, , 00100000",
        "ONE_SIDED_WAR, , 00800000",
        "MUTUAL_WAR, , 00c00000",
        "ALLIANCE_MEMBER, , 00000100",
        "TERRITORY_WAR, , 00000800",
        ", 0, 30000000",
        ", 1, 28000000",
        ", 2, 27000000",
        ", 8, 21000000"
    })
    void relation_shouldBeTheBitsOfTheClient(Relation relation, Integer partyPlace, String bits) {
        final int flag = relation == null ? 0 : 1 << relation.ordinal();
        final int place = partyPlace == null ? 0 : (partyPlace + 1) << 16;
        final RelationShown shown = RelationShown.builder()
                .handle(5)
                .relations(new Relations(flag | place))
                .attackable(true)
                .karma(6)
                .pvpFlag(1)
                .build();

        assertThat(frames(shown))
                .containsExactly("ce" + "01000000" + "05000000" + bits + "01000000" + "06000000" + "01000000");
    }

    @Test
    void groundItem_shouldHaveACount_onlyWhenItMakesAPile() {
        assertThat(frames(PILE))
                .containsExactly("05" + PILE_FIELDS + "01000000" + "e803000000000000" + "00000000" + "00000000");
        assertThat(frames(PILE.toBuilder().count(null).build()))
                .containsExactly("05" + PILE_FIELDS + "00000000" + "0100000000000000" + "00000000" + "00000000");
    }

    @Test
    void groundItemThatFalls_shouldNameFromWhom() {
        assertThat(frames(new GroundItemFell(7, PILE)))
                .containsExactly("16" + "07000000" + PILE_FIELDS + "01000000" + "e803000000000000" + "01000000");
    }

    @Test
    void groundItemTaken_shouldNameWhoTakesIt() {
        assertThat(frames(new GroundItemTaken(5, 7, new Place(1, -2, 3))))
                .containsExactly("17" + "07000000" + "05000000" + "01000000" + "feffffff" + "03000000");
    }

    @Test
    void relations_shouldBeOnePacketWithAllOfThem() {
        final RelationShown stranger =
                RelationShown.builder().handle(5).relations(new Relations(0)).build();
        final RelationShown enemy =
                stranger.toBuilder().handle(6).attackable(true).build();

        assertThat(frames(new RelationsShown(List.of(stranger, enemy))))
                .containsExactly("ce" + "02000000" + "05000000" + "00000000".repeat(4) + "06000000" + "00000000"
                        + "01000000" + "00000000".repeat(2));
    }

    @Test
    void health_shouldBeTheMaximumAndThenTheHp() {
        assertThat(frames(new HealthShown(0x10000001, 150, 300)))
                .containsExactly("1801000010" + "02000000" + "0a0000002c010000" + "0900000096000000");
    }

    @Test
    void staticObject_shouldBeATargetWithoutHp() {
        final StaticObjectShown sign = StaticObjectShown.builder()
                .handle(7)
                .staticId(24190101)
                .meshIndex(1)
                .build();

        assertThat(frames(sign))
                .containsExactly(
                        "9f951c710107000000000000000100000001000000000000000000000000000000000000000000000000000000");
    }

    @Test
    void fence_shouldBeOnePacketPerLayer() {
        assertThat(frames(FENCE))
                .containsExactly(
                        "fe0300050000000200000001000000feffffff0300000064000000c8000000",
                        "fe0300060000000200000001000000feffffff0300000064000000c8000000");
    }

    @Test
    void emitter_shouldBeSwitchedByItsId() {
        assertThat(frames(new EmitterSwitched(17, true))).containsExactly("cf1100000001");
    }
}
