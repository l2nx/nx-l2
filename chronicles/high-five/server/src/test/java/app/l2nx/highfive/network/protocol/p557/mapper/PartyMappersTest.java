/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.protocol.Rows;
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
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PartyMappersTest {
    private final SkillData skills = mock(SkillData.class);

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheClientReadsIt(ViewEvent event, String expected) {
        when(skills.getMaxLevel(1_204)).thenReturn(30);

        final WirePacket packet = (WirePacket) Rows.packet(new PartyMappers(skills).rows(), event);
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheClientReadsIt() {
        return Stream.of(
                arguments(
                        PartyEvents.SHOWN,
                        "4e" + "11000000" + "0302"
                                + "1100000041003b0031003b003000000001000000020000000300000004000000050000000600000009000000555800"
                                + "01030000000000" + "01000000" + "210000006d710f0002" + "57000000"
                                + "1f000000200000002100000022000000" + "23"
                                + "1200000041003b0030003b003000000001000000020000000300000004000000050000000600000009000000555800"
                                + "01030000000000" + "00000000"),
                arguments(
                        PartyEvents.CHANGED,
                        "52" + "11000000ff02" + "01000000020000000300000004000000050000000600000055580009000000"),
                arguments(new PartyClosed(), "50"),
                arguments(ChannelOpened.INSTANCE, "fe1200"),
                arguments(ChannelClosed.INSTANCE, "fe1300"),
                arguments(new ChannelInvited("A"), "fe1a004100000000000000"),
                arguments(PartyEvents.CHANNEL_CHANGED, "fe5c0041000000110000000900000001000000"),
                arguments(PartyEvents.CHANNEL, "fe310041000000000000001200000001000000410000001100000009000000"),
                arguments(PartyEvents.CHANNEL_MEMBERS, "fe4c0001000000410000001100000058000000"),
                arguments(
                        PartyEvents.JOINED,
                        "4f" + "1100000003000000"
                                + "1200000041003b0030003b003000000001000000020000000300000004000000050000000600000009000000555800"
                                + "00030000000000"),
                arguments(new PartyMemberLeft(0x11, "A"), "51" + "11000000" + "41000000"),
                arguments(
                        PartyEvents.EFFECTS,
                        "f4" + "020000001100000002000000" + "b4040000" + "1e00ea03" + "00000000" + "b004"
                                + "050000000100000000000000ffff"),
                arguments(
                        new PartySummonShown(PartyEvents.SUMMON),
                        "fe1800" + "210000006d710f0002" + "11000000" + "1f000000200000002100000022000000"),
                arguments(
                        new PartySummonChanged(PartyEvents.SUMMON),
                        "fe1900" + "210000006d710f0002" + "11000000" + "1f000000200000002100000022000000"),
                arguments(new PartySummonLeft(PartyEvents.SUMMON), "fe6b00" + "21000000" + "02" + "11000000"),
                arguments(PartyEvents.POSITIONS, "ba" + "01000000" + "110000000100000002000000fdffffff"),
                arguments(
                        new PartyDistributionAsked("A", PartyDistributionType.BY_TURN),
                        "fec300" + "41000000" + "03000000"),
                arguments(
                        new PartyDistributionDecided(true, PartyDistributionType.BY_TURN),
                        "fec400" + "0100000003000000"));
    }
}
