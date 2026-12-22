/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.network.SystemMessageId;
import java.time.Duration;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Isolated("toggles MultilingualSupportConfig.MULTILANG_ENABLE")
class ReceiverDependentPacketsTest {
    private boolean multilang;

    @BeforeEach
    void remember() {
        multilang = MultilingualSupportConfig.MULTILANG_ENABLE;
    }

    @AfterEach
    void restore() {
        MultilingualSupportConfig.MULTILANG_ENABLE = multilang;
    }

    @Nested
    class ReceiverDependent {
        static Stream<Arguments> packets() {
            final Stream<Arguments> packets = Stream.of(
                    Arguments.of("ExShowScreenMessage", (Supplier<ServerPacket>)
                            () -> new ExShowScreenMessage(ScreenLineShown.of("hi", Duration.ofSeconds(1)))),
                    Arguments.of(
                            "SystemMessage", (Supplier<ServerPacket>) () -> new SystemMessage(SystemMessageId.S1_2)));
            return packets.flatMap(packet ->
                    Stream.of(true, false).map(enabled -> Arguments.of(packet.get()[0], packet.get()[1], enabled)));
        }

        @ParameterizedTest(name = "{0} with multilang {2}")
        @MethodSource("packets")
        void receiverDependent_shouldFollowMultilang(String name, Supplier<ServerPacket> packet, boolean enabled) {
            MultilingualSupportConfig.MULTILANG_ENABLE = enabled;

            assertThat(packet.get().receiverDependent()).isEqualTo(enabled);
        }
    }
}
