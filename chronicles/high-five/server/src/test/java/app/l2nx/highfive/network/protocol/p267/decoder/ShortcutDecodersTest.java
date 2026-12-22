/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ShortcutDecodersTest {
    private static final String REST = "0d000000" + "03000000" + "66000000" + "02000000";

    @ParameterizedTest
    @CsvSource({"02000000, SKILL", "06000000, BOOKMARK", "07000000, NONE", "00000000, NONE", "ffffffff, NONE"})
    void register_shouldReadAKindTheGameDoesNotKnowAsNone(String number, ShortcutType type) {
        assertThat(ShortcutDecoders.register(body(number + REST), null))
                .isEqualTo(PlaceShortcut.builder()
                        .type(type)
                        .position(13)
                        .id(3)
                        .level(102)
                        .ofSummon(true)
                        .build());
    }

    @Test
    void remove_shouldReadThePosition() {
        assertThat(ShortcutDecoders.remove(body("0d000000"), null)).isEqualTo(new RemoveShortcut(13));
    }

    @Test
    void decode_shouldFailAsABadPacket_whenTheBodyIsCutShort() {
        final ByteBuf cut = body("0200");

        assertThatThrownBy(() -> ShortcutDecoders.register(cut, null)).isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> ShortcutDecoders.remove(cut, null)).isInstanceOf(PacketDecodeException.class);
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
