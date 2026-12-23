/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.party.view.ChannelClosed;
import app.l2nx.highfive.party.view.ChannelInvited;
import app.l2nx.highfive.party.view.ChannelOpened;
import app.l2nx.highfive.party.view.PartyClosed;
import app.l2nx.highfive.party.view.PartyDistributionAsked;
import app.l2nx.highfive.party.view.PartyDistributionDecided;
import app.l2nx.highfive.party.view.PartyEvents;
import app.l2nx.highfive.party.view.PartyMemberLeft;
import app.l2nx.highfive.party.view.PartySummonChanged;
import app.l2nx.highfive.party.view.PartySummonLeft;
import app.l2nx.highfive.party.view.PartySummonShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PartyMappersTest {
    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new PartyMappers()));

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheOldPacketWas(ViewEvent event, String expected) {
        assertThat(mappers.frameVariant(event, null)).isNotNull();
        assertThat(bytes(event)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheOldPacketWas() {
        return Stream.of(
                arguments(
                        PartyEvents.SHOWN,
                        "4e" + "110000000300000002000000"
                                + "11000000410000000100000002000000030000000400000005000000060000005500000058000000"
                                + "00000000030000000000000000000000" + "210000006d710f0002000000" + "57000000"
                                + "1f000000200000002100000022000000" + "23000000"
                                + "12000000410000000100000002000000030000000400000005000000060000005500000058000000"
                                + "0000000003000000000000000000000000000000"),
                arguments(
                        PartyEvents.CHANGED,
                        "52" + "1100000041000000" + "0100000002000000030000000400000005000000060000005500000058000000"),
                arguments(new PartyClosed(), "50"),
                arguments(ChannelOpened.INSTANCE, "fe1200"),
                arguments(ChannelClosed.INSTANCE, "fe1300"),
                arguments(new ChannelInvited("A"), "fe1a0041000000"),
                arguments(PartyEvents.CHANNEL_CHANGED, "fe5b0041000000110000000900000001000000"),
                arguments(PartyEvents.CHANNEL, "fe310041000000000000001200000001000000410000001100000009000000"),
                arguments(PartyEvents.CHANNEL_MEMBERS, "fe4b0001000000410000001100000058000000"),
                arguments(
                        PartyEvents.JOINED,
                        "4f" + "1100000003000000"
                                + "12000000410000000100000002000000030000000400000005000000060000005500000058000000"
                                + "0000000000000000"),
                arguments(new PartyMemberLeft(0x11, "A"), "51" + "11000000" + "41000000"),
                arguments(
                        PartyEvents.EFFECTS,
                        "f4" + "020000001100000002000000" + "b4040000" + "6600" + "b0040000" + "050000000100ffffffff"),
                arguments(
                        new PartySummonShown(PartyEvents.SUMMON),
                        "fe1800" + "210000006d710f0002000000" + "11000000" + "57000000"
                                + "1f000000200000002100000022000000" + "23000000"),
                arguments(
                        new PartySummonChanged(PartyEvents.SUMMON),
                        "fe1900" + "210000006d710f0002000000" + "11000000" + "57000000"
                                + "1f000000200000002100000022000000" + "23000000"),
                arguments(new PartySummonLeft(PartyEvents.SUMMON), "fe6a00" + "2100000011000000" + "57000000"),
                arguments(PartyEvents.POSITIONS, "ba" + "01000000" + "110000000100000002000000fdffffff"),
                arguments(
                        new PartyDistributionAsked("A", PartyDistributionType.BY_TURN),
                        "febf00" + "41000000" + "03000000"),
                arguments(
                        new PartyDistributionDecided(true, PartyDistributionType.BY_TURN),
                        "fec000" + "0100000003000000"));
    }

    private String bytes(ViewEvent event) {
        final ByteBuf frame = mappers.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
