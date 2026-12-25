/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.INVENTORY")
class ManorDecodersTest {
    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=10", "slots.others=10", "slots.game-master=10");

    @AfterEach
    void restore() {
        slots.close();
    }

    private static ByteBuf body(int... ints) {
        final ByteBuf body = Unpooled.buffer();
        for (int value : ints) {
            body.writeIntLE(value);
        }
        return body;
    }

    /** One row each; its amount or its price is what no honest client sends. */
    private static Stream<Arguments> forged() {
        return Stream.of(
                Arguments.of(
                        "no seed bought",
                        decoder(ManorDecoders::buySeeds),
                        body(3, 1, 81).writeLongLE(0)),
                Arguments.of(
                        "seeds bought",
                        decoder(ManorDecoders::buySeeds),
                        body(3, 1, 81).writeLongLE(-1)),
                Arguments.of(
                        "crops sold",
                        decoder(ManorDecoders::sellCrops),
                        body(1, 7, 82, 3).writeLongLE(-1)),
                Arguments.of(
                        "seeds planned",
                        decoder(ManorDecoders::planSeeds),
                        body(3, 1, 81).writeLongLE(-1).writeLongLE(50)),
                Arguments.of(
                        "price of seeds",
                        decoder(ManorDecoders::planSeeds),
                        body(3, 1, 81).writeLongLE(4).writeLongLE(-1)),
                Arguments.of(
                        "crops planned",
                        decoder(ManorDecoders::planCrops),
                        body(3, 1, 82).writeLongLE(-1).writeLongLE(50).writeByte(1)),
                Arguments.of(
                        "price of crops",
                        decoder(ManorDecoders::planCrops),
                        body(3, 1, 82).writeLongLE(4).writeLongLE(-1).writeByte(1)));
    }

    private static InboundDecoder decoder(InboundDecoder decoder) {
        return decoder;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("forged")
    void decode_shouldRefuseTheBody(String name, InboundDecoder decoder, ByteBuf body) {
        assertThatExceptionOfType(PacketDecodeException.class)
                .isThrownBy(() -> decoder.decode(body, mock(GameConnection.class)));
    }
}
