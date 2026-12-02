/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.c;
import static app.l2nx.codec.test.WireHex.d;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import java.util.List;
import org.junit.jupiter.api.Test;

class CharSelectionInfoTest {
    @Test
    void read_shouldFail_whenTheCountExceedsTheBody() {
        final String body = d(3) + d(7) + c(0) + c(1) + d(2) + c(0) + c(0);

        assertThatThrownBy(() -> read(body, CharSelectionInfo::read)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void constructor_shouldRefuseAPaperdollOfAnotherSize() {
        final CharSelectionInfo.Slot.SlotBuilder slot =
                CharSelectionInfo.Slot.builder().name("Alice").login("alice").paperdollItemIds(List.of(1, 2));

        assertThatIllegalArgumentException().isThrownBy(slot::build);
    }
}
