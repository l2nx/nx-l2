/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Frames captured from two tenants' Essence 557 servers; the own character's object id is replaced by 0x1079efa5. */
class MovementPacketsTest {
    @Nested
    class MoveToLocationCodec {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "own character click,2fa5ef791087450000e8b80000d1cfffff89450000cbb80000e0cfffff,"
                    + "1079efa5,17799,47336,-12335,17801,47307,-12320",
            "npc,2f6d830010e03d0000c0c5000058ceffff113e0000aac6000058ceffff,"
                    + "1000836d,15840,50624,-12712,15889,50858,-12712",
            "own character second tenant,2fa5ef7910bb26fffffe43feff60fdffff6e26fffff843feff60fdffff,"
                    + "1079efa5,-55621,-113666,-672,-55698,-113672,-672"
        })
        void read_shouldMatchTheCapturedFrame(
                String frame,
                String captured,
                String objectId,
                int targetX,
                int targetY,
                int targetZ,
                int x,
                int y,
                int z) {
            final MoveToLocation actual = read(captured.substring(2), MoveToLocation::read);

            assertThat(actual)
                    .isEqualTo(new MoveToLocation(
                            Integer.parseUnsignedInt(objectId, 16), targetX, targetY, targetZ, x, y, z));
            assertThat(written(actual::write)).isEqualTo(captured);
        }
    }

    @Nested
    class StopMoveCodec {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "arrived,47a5ef791087450000e8b80000c1cfffffce420000,17799,47336,-12351,17102",
            "keys released,47a5ef79101544000051b40000d0cfffff41e80000,17429,46161,-12336,59457",
            "keys released second tenant,47a5ef79109f23ffffb544feff60fdffff57fd0000,-56417,-113483,-672,64855"
        })
        void read_shouldMatchTheCapturedFrame(String frame, String captured, int x, int y, int z, int heading) {
            final StopMove actual = read(captured.substring(2), StopMove::read);

            assertThat(actual).isEqualTo(new StopMove(0x1079efa5, x, y, z, heading));
            assertThat(written(actual::write)).isEqualTo(captured);
        }
    }

    @Nested
    class ValidateLocationCodec {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "npc starts,797bac4510fc22ffff8e43feff60fdffff9907000000,1045ac7b,-56580,-113778,-672,1945",
            "npc stops,7992ab45105024ffff8444feff60fdffff6175000000,1045ab92,-56240,-113532,-672,30049"
        })
        void read_shouldMatchTheCapturedFrame(
                String frame, String captured, String objectId, int x, int y, int z, int heading) {
            final ValidateLocation actual = read(captured.substring(2), ValidateLocation::read);

            assertThat(actual)
                    .isEqualTo(new ValidateLocation(Integer.parseUnsignedInt(objectId, 16), x, y, z, heading));
            assertThat(written(actual::write)).isEqualTo(captured);
        }

        @Test
        void read_shouldFail_whenTheTrailingByteIsMissing() {
            assertThatThrownBy(() -> read("7bac4510fc22ffff8e43feff60fdffff99070000", ValidateLocation::read))
                    .isInstanceOf(PacketDecodeException.class);
        }
    }
}
