/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.command.LoadKeyMapping;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.highfive.shortcut.command.SaveKeyMapping;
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
    void keyMapping_shouldBeThatOfThisClient() {
        assertThat(ShortcutDecoders.loadKeyMapping(body(""), null)).isEqualTo(new LoadKeyMapping("p267"));
        assertThat(ShortcutDecoders.saveKeyMapping(body("020000000506"), null))
                .isInstanceOfSatisfying(SaveKeyMapping.class, command -> {
                    assertThat(command.format()).isEqualTo("p267");
                    assertThat(command.mapping()).containsExactly(5, 6);
                });
        assertThat(ShortcutDecoders.saveKeyMapping(body("00000000"), null)).isSameAs(OpcodeTable.IGNORED);
        final ByteBuf longer = body("7fffffff0506");
        assertThatThrownBy(() -> ShortcutDecoders.saveKeyMapping(longer, null))
                .isInstanceOf(PacketDecodeException.class);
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
