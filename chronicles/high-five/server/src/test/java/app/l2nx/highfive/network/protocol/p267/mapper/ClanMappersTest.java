/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clan.view.AllianceInvited;
import app.l2nx.highfive.clan.view.AllianceShown;
import app.l2nx.highfive.clan.view.AllianceShown.AlliedClan;
import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanClosed;
import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.clan.view.ClanJoined;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberJoined;
import app.l2nx.highfive.clan.view.ClanMemberLeft;
import app.l2nx.highfive.clan.view.ClanMemberShown;
import app.l2nx.highfive.clan.view.ClanMemberView;
import app.l2nx.highfive.clan.view.ClanNamed;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clan.view.ClanStatusShown;
import app.l2nx.highfive.clan.view.ClanSubunitView;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.clan.view.MemberRankShown;
import app.l2nx.highfive.clan.view.RankPrivilegesShown;
import app.l2nx.highfive.clan.view.RanksShown;
import app.l2nx.highfive.clan.view.WarsShown;
import app.l2nx.highfive.clan.view.WarsShown.War;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ClanMappersTest {
    private static final ClanDetails CLAN = ClanDetails.builder()
            .handle(1)
            .name("W")
            .leaderName("A")
            .crestId(2)
            .level(5)
            .castleId(3)
            .clanHallId(4)
            .fortId(6)
            .rank(7)
            .reputation(8)
            .allianceId(9)
            .allianceName("U")
            .allianceCrestId(10)
            .atWar(true)
            .build();
    private static final ClanMemberView HERE = ClanMemberView.builder()
            .handle(0x11)
            .name("A")
            .level(85)
            .classId(88)
            .female(true)
            .raceOrdinal(1)
            .online(true)
            .build();
    private static final ClanMemberView AWAY = ClanMemberView.builder()
            .handle(0x12)
            .name("B")
            .level(20)
            .classId(10)
            .subunit(-1)
            .sponsored(true)
            .build();

    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new ClanMappers()));

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheOldPacketsWere(ViewEvent event, List<String> expected) {
        assertThat(mappers.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT).stream()
                        .map(ClanMappersTest::hexOf)
                        .toList())
                .isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheOldPacketsWere() {
        return Stream.of(
                arguments(
                        new ClanShown(CLAN, List.of(new ClanSubunitView(-1, "G", null)), List.of(HERE, AWAY)),
                        List.of(
                                "5a000000000100000000000000570000004100000002000000050000000300000004000000060000000700000008000000000000000000000009000000550000000a00000001000000000000000100000041000000550000005800000001000000010000001100000000000000",
                                "fe400001000000ffffffff470000000000",
                                "5c42000000140000000a000000000000000100000000000000ffffffff")),
                arguments(new ClanJoined(1), List.of("2d01000000")),
                arguments(
                        new ClanStatusShown(0x11, CLAN),
                        List.of("cd110000000100000002000000090000000a0000000000000000000000")),
                arguments(
                        new ClanInspected("P", new ClanShown(CLAN, List.of(), List.of(HERE, AWAY))),
                        List.of(
                                "96500000000100000000000000570000004100000002000000050000000300000004000000060000000700000008000000000000000000000009000000550000000a0000000100000000000000020000004100000055000000580000000100000001000000110000000000000042000000140000000a00000000000000000000000000000001000000")),
                arguments(new AllianceInvited(0x11, "A", "U"), List.of("bb1100000055000000")),
                arguments(
                        new AllianceShown("U", "W", "A", List.of(new AlliedClan("W", 5, "A", 10, 3))),
                        List.of(
                                "b5550000000a00000003000000570000004100000001000000570000000000000005000000410000000a00000003000000")),
                arguments(
                        new ClanChanged(CLAN),
                        List.of(
                                "8e0100000002000000050000000300000004000000060000000700000008000000000000000000000009000000550000000a00000001000000")),
                arguments(
                        new ClanMemberJoined(HERE),
                        List.of("5c41000000550000005800000000000000010000001100000000000000")),
                arguments(
                        new ClanMemberChanged(AWAY),
                        List.of("5b42000000140000000a0000000000000000000000000000000000000001000000")),
                arguments(new ClanMemberLeft("A"), List.of("5d41000000")),
                arguments(new ClanClosed(), List.of("88")),
                arguments(new ClanInvited(0x11, "A", "W", 0, null), List.of("2c1100000057000000")),
                arguments(new ClanInvited(0x11, "A", "W", 100, "G"), List.of("2c11000000470000006400000057000000")),
                arguments(new ClanNamed(1, "W", null), List.of("8901000000570000000000")),
                arguments(new CrestShown(CrestType.PLEDGE, 5, 0, new byte[] {1, 2}), List.of("6a05000000020000000102")),
                arguments(new CrestShown(CrestType.PLEDGE, 5, 0, null), List.of("6a0500000000000000")),
                arguments(new CrestShown(CrestType.ALLY, 5, 0, new byte[] {1, 2}), List.of("af05000000020000000102")),
                arguments(
                        new CrestShown(CrestType.PLEDGE_LARGE, 5, 0, new byte[] {1, 2}),
                        List.of("fe1b000000000005000000020000000102")),
                arguments(
                        new RanksShown(1, 3),
                        List.of("fe3c0003000000010000000000000002000000000000000300000000000000")),
                arguments(new RankPrivilegesShown(1, 8), List.of("2a000000000000000008000000")),
                arguments(new MemberRankShown("B", 6, 8), List.of("fe3d00060000004200000008000000")),
                arguments(
                        ClanMemberShown.builder()
                                .name("B")
                                .title("T")
                                .titleColor(255)
                                .rank(6)
                                .subunit(100)
                                .unitName("G")
                                .linkedName("A")
                                .build(),
                        List.of("fe3e00640000004200000054000000060000004700000041000000")),
                arguments(
                        new WarsShown(true, List.of(new War("W", false), new War("U", true))),
                        List.of("fe3f00010000000000000002000000570000000100000001000000550000000100000001000000")));
    }

    private static String hexOf(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
