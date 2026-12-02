/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557;

import static app.l2nx.codec.test.GoldenBytes.bytes;
import static app.l2nx.codec.test.GoldenBytes.hex;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class GameXorKeysTest {
    @Test
    void fromSent_shouldAppendTheFixedTail() {
        assertThat(hex(GameXorKeys.fromSent(bytes("0102030405060708")))).isEqualTo("0102030405060708c8279301a16c3197");
    }

    @Test
    void fromSent_shouldRefuseAnythingButTheEightSentBytes() {
        assertThatIllegalArgumentException().isThrownBy(() -> GameXorKeys.fromSent(new byte[7]));
    }

    @Test
    void random_shouldBeTheKeyTheClientRebuildsFromItsSentHalf() {
        final byte[] key = GameXorKeys.random();

        assertThat(GameXorKeys.fromSent(Arrays.copyOf(key, GameXorKeys.SENT_BYTES)))
                .containsExactly(key);
    }
}
