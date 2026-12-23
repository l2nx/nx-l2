/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** No real client confirms this packet: the layout comes from the client's scripts, the reader from l2-protocol. */
class SExCharInfoTest {
    private static final int LOOKS_BYTES = 417;
    private static final int PLACE_BYTES = 32;
    private static final int OPCODE_BYTES = 3;

    private static SExCharInfo.SExCharInfoBuilder character() {
        return SExCharInfo.builder()
                .objectId(0x10000001)
                .race(1)
                .sex(1)
                .baseClassId(18)
                .wornItemIds(Collections.nCopies(SExCharInfo.WORN_ITEMS, 1001))
                .augmentations(Collections.nCopies(
                        SExCharInfo.AUGMENTED_ITEMS,
                        SExCharInfo.Augmentation.builder()
                                .option1(11)
                                .option2(12)
                                .build()))
                .pvpFlag(1)
                .reputation(-240)
                .speeds(SExCharInfo.Speeds.builder().run(120).walk(80).build())
                .cubicIds(List.of())
                .visualEffectIds(List.of())
                .clanId(7)
                .allianceId(8)
                .classId(19)
                .x(1)
                .y(-2)
                .z(3)
                .vehicleId(9)
                .name("Alice")
                .classLevel(1);
    }

    @Test
    void write_shouldBeReadByTheClientSideRecordOfTheLibrary() {
        final ByteBuf body =
                body(character().title("Hi").cubicIds(List.of(5, 6)).build());

        assertThat(app.l2nx.protocol.game.p557.serverpackets.SExCharInfo.read(body))
                .isEqualTo(app.l2nx.protocol.game.p557.serverpackets.SExCharInfo.builder()
                        .objectId(0x10000001)
                        .race(1)
                        .sex(1)
                        .rootClassId(18)
                        .pvpFlag(1)
                        .reputation(-240)
                        .title("Hi")
                        .clanId(7)
                        .allianceId(8)
                        .classId(19)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .vehicleId(9)
                        .name("Alice")
                        .build());
        assertThat(body.isReadable()).isFalse();
    }

    @Test
    void write_shouldFillBothBlocksToTheSizeTheClientExpects() {
        final ByteBuf bare = body(character().build());

        assertThat(bare.getUnsignedShortLE(0)).isEqualTo(LOOKS_BYTES);
        assertThat(bare.getUnsignedShortLE(LOOKS_BYTES)).isEqualTo(PLACE_BYTES + (2 * "Alice".length()));
        assertThat(bare.readableBytes()).isEqualTo(LOOKS_BYTES + PLACE_BYTES + (2 * "Alice".length()));

        final ByteBuf dressed = body(character()
                .title("Hi")
                .cubicIds(List.of(5))
                .visualEffectIds(List.of(21, 22))
                .build());
        assertThat(dressed.getUnsignedShortLE(0)).isEqualTo(LOOKS_BYTES + (2 * (2 + 1 + 2)));
    }

    private static ByteBuf body(SExCharInfo packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out.skipBytes(OPCODE_BYTES).slice();
    }
}
