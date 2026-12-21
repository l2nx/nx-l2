/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import static app.l2nx.protocol.codec.test.GoldenBytes.read;
import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p267.ChatChannel;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The bytes were captured from the legacy {@code NpcSay}. */
class SNpcSayTest {
    private static final SNpcSay SPEECH = SNpcSay.builder()
            .speakerId(0x10000001)
            .channel(ChatChannel.of(22))
            .npcId(1_020_120)
            .stringId(SNpcSay.NO_STRING)
            .build();

    @ParameterizedTest
    @MethodSource("packets")
    void codec_shouldKeepTheLegacyBytes(SNpcSay packet, String bytes) {
        assertThat(written(packet::write)).isEqualTo("30" + bytes);
        assertThat(read(bytes, SNpcSay::read)).isEqualTo(packet);
    }

    static Stream<Arguments> packets() {
        return Stream.of(
                argumentSet(
                        "text", SPEECH.toBuilder().text("Hi").build(), "0100001016000000d8900f00ffffffff480069000000"),
                argumentSet(
                        "string",
                        SPEECH.toBuilder()
                                .channel(ChatChannel.of(23))
                                .stringId(8)
                                .build(),
                        "0100001017000000d8900f0008000000"),
                argumentSet(
                        "string with parameters",
                        SPEECH.toBuilder()
                                .stringId(1)
                                .parameters(List.of("A", "B"))
                                .build(),
                        "0100001016000000d8900f00010000004100000042000000"));
    }

    @Test
    void read_shouldRefuseAnUnknownChannel() {
        assertThatThrownBy(() -> read("0100001063000000d8900f0008000000", SNpcSay::read))
                .isInstanceOf(PacketDecodeException.class);
    }
}
