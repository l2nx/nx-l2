/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class InventoryPacketsTest {
    private static final int ITEM_BYTES = 45;

    @Test
    void adenaInvenCount_shouldHaveTheRecordedLength() {
        assertThat(hex(new SExAdenaInvenCount(70, 2)))
                .isEqualTo("fe4101" + "4600000000000000" + "0200")
                .hasSize(2 * 13);
    }

    @Test
    void questItemList_shouldBeTheRecordedFrames_whenThereIsNoQuestItem() {
        assertThat(hex(new SExQuestItemList.Header(0))).isEqualTo("feca00" + "01" + "0000" + "00000000");
        assertThat(hex(new SExQuestItemList.Page(new SItemlist.Page(0, List.of()))))
                .isEqualTo("feca00" + "02" + "00000000" + "00000000");
    }

    @Test
    void questItemList_shouldCarryItsItemsAsTheItemListDoes() {
        final Item item =
                Item.builder().objectId(7).itemId(8).slot(0xFF).count(1).build();
        final SItemlist.Page page = new SItemlist.Page(1, List.of(item));

        final ByteBuf quest = written(new SExQuestItemList.Page(page));

        assertThat(quest.readableBytes()).isEqualTo(3 + 1 + 4 + 4 + ITEM_BYTES);
        final ByteBuf body = quest.skipBytes(3);
        assertThat(SItemlist.read(body)).isEqualTo(page);
        assertThat(body.isReadable()).isFalse();
    }

    private static String hex(WirePacket packet) {
        return ByteBufUtil.hexDump(written(packet));
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
