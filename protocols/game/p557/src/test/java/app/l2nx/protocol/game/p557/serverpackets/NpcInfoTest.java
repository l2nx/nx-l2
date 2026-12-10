/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NpcInfoTest {
    private static final String OBJECT_ID = "01010010";
    private static final String HEAD = "00" + "2800";
    private static final String MASK = "edbc1cf008";
    private static final String BLOCKS =
            "09010000000000000000440092900f00e02bffff40c60100c0f3ffff9b5d00004d0100004a0100"
                    + "000000803f48e19a3f010000000000f104000000000000ea000000f104000000000000ea00000004010000";

    @Nested
    class Read {
        @ParameterizedTest(name = "{1}")
        @CsvSource({"edbc1cf00c, visual state bit", "edbc1cf009, last bit"})
        void read_shouldFail_whenTheMaskHasAComponentWithoutALayout(String mask, String component) {
            assertThatThrownBy(() -> read(OBJECT_ID + HEAD + mask + BLOCKS, NpcInfo::read))
                    .isInstanceOf(PacketDecodeException.class);
        }

        @Test
        void read_shouldFail_whenTheMaskIsNotFortyBits() {
            assertThatThrownBy(() -> read(OBJECT_ID + "00" + "3000" + MASK + "00" + BLOCKS, NpcInfo::read))
                    .isInstanceOf(PacketDecodeException.class);
        }
    }

    @Nested
    class Constructor {
        private final NpcInfo packet = read(OBJECT_ID + HEAD + MASK + BLOCKS, NpcInfo::read);

        @Test
        void constructor_shouldRefuse_whenAMaskedBlockIsMissing() {
            assertThatThrownBy(() -> packet.toBuilder().heading(null).build())
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void constructor_shouldRefuse_whenABlockIsNotInTheMask() {
            assertThatThrownBy(() -> packet.toBuilder().vehicleId(0x10000201).build())
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void constructor_shouldRefuse_whenTheNameFlagDisagreesWithTheVisualState() {
            assertThatThrownBy(() -> packet.toBuilder().visualState(0).build())
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
