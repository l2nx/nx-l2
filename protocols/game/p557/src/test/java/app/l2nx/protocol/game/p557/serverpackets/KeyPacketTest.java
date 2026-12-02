/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.bytes;
import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.c;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Test;

class KeyPacketTest {
    private static final KeyPacket PACKET = KeyPacket.builder()
            .key(bytes("0102030405060708"))
            .encrypted(true)
            .serverId(3)
            .build();

    @Test
    void read_shouldFail_whenTheKeyIsShort() {
        assertThatThrownBy(() -> read(c(1) + "010203", KeyPacket::read)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void constructor_shouldRefuseAKeyThatIsNotItsTravellingHalf() {
        final KeyPacket.KeyPacketBuilder packet = PACKET.toBuilder().key(new byte[16]);

        assertThatIllegalArgumentException().isThrownBy(packet::build);
    }

    @Test
    void toString_shouldNotPrintTheKey() {
        assertThat(PACKET.toString()).isEqualTo("KeyPacket[accepted=true, encrypted=true, serverId=3]");
    }
}
