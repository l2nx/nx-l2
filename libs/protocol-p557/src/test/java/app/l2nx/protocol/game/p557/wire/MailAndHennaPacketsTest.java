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

/** No real client confirms any of these; the layouts are those of a server the client is known to play on. */
class MailAndHennaPacketsTest {
    private static final Item ITEM =
            Item.builder().objectId(7).itemId(8).count(1).build();

    @Test
    void arrived_shouldTellWhetherToAnimate() {
        assertThat(hex(new SExNoticePostArrived(true))).isEqualTo("feaa00" + "01000000");
    }

    @Test
    void receivedList_shouldPutTheKindOfTheSenderBeforeEachMail() {
        final SExShowReceivedPostList list = SExShowReceivedPostList.builder()
                .serverTime(16)
                .mails(List.of(SExShowReceivedPostList.Mail.builder()
                        .senderType(3)
                        .mailId(5)
                        .subject("A")
                        .senderName("B")
                        .codPending(true)
                        .expiresAt(32)
                        .unread(true)
                        .withItems(true)
                        .build()))
                .build();

        assertThat(hex(list))
                .isEqualTo("feab00" + "10000000" + "01000000"
                        + ("03000000" + "05000000" + "41000000" + "42000000" + "01000000" + "20000000")
                        + ("01000000" + "01000000" + "01000000" + "00000000" + "00000000")
                        + "64000000" + "e8030000");
    }

    @Test
    void sentMail_shouldEndEachAttachmentWithItsObjectId() {
        final SExReplySentPost mail = SExReplySentPost.builder()
                .mailId(5)
                .receiverName("B")
                .subject("A")
                .attachments(List.of(ITEM))
                .codAdena(9)
                .withItems(true)
                .build();
        final String item = hexOfTheItem();

        assertThat(hex(mail))
                .isEqualTo("feae00" + "00000000" + "05000000" + "00000000" + "42000000" + "41000000" + "0000"
                        + "01000000" + item + "07000000"
                        + "0900000000000000" + "01000000" + "00000000");
    }

    @Test
    void mailableItems_shouldCarryThePagesOfTheItemList() {
        assertThat(hex(new SExReplyPostItemList.Header(1))).isEqualTo("feb300" + "01" + "01000000");
        assertThat(hex(new SExReplyPostItemList.Page(new SItemlist.Page(1, List.of(ITEM)))))
                .isEqualTo("feb300" + "02" + "01000000" + "01000000" + hexOfTheItem());
    }

    @Test
    void hennas_shouldHaveTheOrderOfStatsOfThisClient() {
        final SHennaInfo hennas = SHennaInfo.builder()
                .intel(1)
                .str(2)
                .con(3)
                .men(4)
                .dex(5)
                .wit(-1)
                .dyes(List.of(80))
                .build();

        assertThat(hex(hennas))
                .isEqualTo("e5" + "0100" + "0200" + "0300" + "0400" + "0500" + "ffff" + "0000" + "0000"
                        + "03000000" + "01000000" + "50000000" + "01000000"
                        + "00000000" + "00000000" + "00000000");
    }

    /** An item is the end of an item list that holds nothing else. */
    private static String hexOfTheItem() {
        final ByteBuf out = Unpooled.buffer();
        new SItemlist.Page(1, List.of(ITEM)).write(out);
        final int itemBytes = 45;
        return ByteBufUtil.hexDump(out, out.writerIndex() - itemBytes, itemBytes);
    }

    @Test
    void hennas_shouldNameThePrices_andEndEachRowWithTwoNumbers() {
        final SHennaList.Row row = SHennaList.Row.builder()
                .hennaId(7)
                .dyeTemplateId(8)
                .dyes(10)
                .fee(100)
                .allowed(true)
                .build();
        final String price = "07000000" + "08000000" + "0a00000000000000" + "6400000000000000";

        assertThat(hex(new SHennaList(false, 9, List.of(row))))
                .isEqualTo("ee" + "0900000000000000" + "03000000" + "01000000" + price + "01000000" + "00000000");
        assertThat(hex(new SHennaList(true, 9, List.of(row))))
                .isEqualTo("e6" + "0900000000000000" + "00000000" + "01000000" + price + "00000000" + "00000000");
    }

    @Test
    void preview_shouldPutEachStatBeforeAndAfter() {
        final SHennaPreview preview = SHennaPreview.builder()
                .hennaId(7)
                .dyeTemplateId(8)
                .dyes(10)
                .fee(100)
                .allowed(true)
                .adena(9)
                .intel(new SHennaPreview.Stat(1, 11))
                .str(new SHennaPreview.Stat(2, 12))
                .con(new SHennaPreview.Stat(3, 13))
                .men(new SHennaPreview.Stat(4, 14))
                .dex(new SHennaPreview.Stat(5, 15))
                .wit(new SHennaPreview.Stat(6, 16))
                .build();

        assertThat(hex(preview))
                .isEqualTo("e4" + "07000000" + "08000000" + "0a00000000000000" + "6400000000000000" + "01000000"
                        + "0900000000000000"
                        + ("010000000b00" + "020000000c00" + "030000000d00")
                        + ("040000000e00" + "050000000f00" + "060000001000")
                        + "00".repeat(16));
    }

    private static String hex(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return ByteBufUtil.hexDump(out);
    }
}
