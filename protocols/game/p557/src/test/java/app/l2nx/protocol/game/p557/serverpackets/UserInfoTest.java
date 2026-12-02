/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static app.l2nx.codec.test.WireHex.c;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.f;
import static app.l2nx.codec.test.WireHex.h;
import static app.l2nx.codec.test.WireHex.q;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Test;

class UserInfoTest {
    private static final int OBJECT_ID = 0x10000001;
    private static final String HEAD_BITS = h(UserInfo.COMPONENTS);
    private static final String CURRENT_POINTS =
            h(39) + d(1000) + d(500) + d(700) + q(1234) + q(836_000) + f(0.25) + c(0);
    private static final String POSITION = h(18) + d(-71338) + d(258271) + d(-3104) + d(0);
    private static final String INVENTORY_LIMIT = h(17) + h(0) + d(125) + c(0) + d(0) + d(0);

    @Test
    void read_shouldSkipOtherComponentsByTheirSizeAndStopAfterTheInventoryLimit() {
        // Components 0x02, 0x04, 0x0A, 0x15 and 0x1B; 0x1B is a block without a size prefix.
        final String body = d(OBJECT_ID)
                + d(0)
                + HEAD_BITS
                + "28200410"
                + h(6)
                + d(-1)
                + CURRENT_POINTS
                + POSITION
                + INVENTORY_LIMIT
                + "abcdef";

        final UserInfo actual = read(body, UserInfo::read);

        assertThat(actual.objectId()).isEqualTo(OBJECT_ID);
        assertThat(actual.currentPoints()).isNotNull();
        assertThat(actual.position()).isNotNull();
        assertThat(actual.inventoryLimit()).isEqualTo(125);
        assertThat(actual.basicInfo()).isNull();
        assertThat(actual.maxPoints()).isNull();
    }

    @Test
    void clan_shouldBeWrittenAndReadWithoutATitle() {
        final UserInfo packet = UserInfo.builder()
                .objectId(OBJECT_ID)
                .clan(UserInfo.Clan.builder().clanId(0x10000010).build())
                .build();

        final String frame = written(packet::write);

        assertThat(read(frame.substring(2), UserInfo::read)).isEqualTo(packet);
    }

    @Test
    void read_shouldFail_whenABlockSizeIsShorterThanItsPrefix() {
        final String body = d(OBJECT_ID) + d(0) + HEAD_BITS + "20000000" + h(1);

        assertThatThrownBy(() -> read(body, UserInfo::read)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void read_shouldFail_whenABlockRunsPastTheFrame() {
        final String body = d(OBJECT_ID) + d(0) + HEAD_BITS + "08000000" + h(39) + d(1000);

        assertThatThrownBy(() -> read(body, UserInfo::read)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void read_shouldReadThePosition_whenTheMaskAnnouncesMoreComponentsThanKnown() {
        final String body = d(OBJECT_ID) + d(0) + h(40) + "0020000000" + POSITION;

        final UserInfo actual = read(body, UserInfo::read);

        assertThat(actual.position()).isEqualTo(new UserInfo.Position(-71338, 258271, -3104, 0));
    }
}
