/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate.ChangeType;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class InventoryPacketsTest {
    private static final int ITEM_BYTES = 45;

    @Test
    void adenaInvenCount_shouldHaveTheLengthAClientConfirms() {
        assertThat(hex(new SExAdenaInvenCount(70, 2)))
                .isEqualTo("fe4101" + "4600000000000000" + "0200")
                .hasSize(2 * 13);
    }

    @Test
    void questItemList_shouldBeTheFramesAClientConfirms_whenThereIsNoQuestItem() {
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

    @Test
    void clientPackets_shouldReadWhatTheClientSends() {
        final CDropItem drop =
                CDropItem.builder().objectId(7).count(2).x(10).y(20).z(-1).build();
        assertThat(hex(drop)).isEqualTo("17" + "07000000" + "0200000000000000" + "0a000000" + "14000000" + "ffffffff");
        assertThat(CDropItem.decode(written(drop).skipBytes(1))).isEqualTo(drop);
        final CDestroyItem destroy = new CDestroyItem(7, 2);
        assertThat(hex(destroy)).isEqualTo("60" + "07000000" + "0200000000000000");
        assertThat(CDestroyItem.decode(written(destroy).skipBytes(1))).isEqualTo(destroy);
        final CUnequipItem unequip = new CUnequipItem(0x80);
        assertThat(hex(unequip)).isEqualTo("16" + "8000000000000000");
        assertThat(CUnequipItem.decode(written(unequip).skipBytes(1))).isEqualTo(unequip);
        assertThat(CUnequipItem.decode(Unpooled.buffer().writeIntLE(0x80))).isEqualTo(unequip);
        final CExAutoSoulshot shots = new CExAutoSoulshot(1463, true, 1);
        assertThat(hex(shots)).isEqualTo("d00d00" + "b7050000" + "01000000" + "01000000");
        assertThat(CExAutoSoulshot.decode(written(shots).skipBytes(3))).isEqualTo(shots);
    }

    @Test
    void petBag_shouldCountItsItemsInTwoBytes() {
        final Item item = Item.builder().objectId(7).itemId(8).slot(2).count(1).build();
        final String bytes = hex(new SExQuestItemList.Page(new SItemlist.Page(1, List.of(item))))
                .substring(2 * (3 + 1 + 4 + 4));

        assertThat(hex(new SPetItemList(List.of(item)))).isEqualTo("b3" + "0100" + bytes);
        assertThat(hex(new SPetInventoryUpdate(List.of(new SInventoryUpdate.Change(ChangeType.REMOVED, item)))))
                .isEqualTo("b4" + "0100" + "0300" + bytes);
    }

    /** No real client confirms these two: a header and a page, as the lists of the player's own items have them. */
    @Test
    void itemsOfAnother_shouldBeAHeaderAndAPage() {
        final Item item = Item.builder().objectId(7).itemId(8).slot(2).count(1).build();
        final SItemlist.Page page = new SItemlist.Page(1, List.of(item));
        final String bytes = hex(new SExQuestItemList.Page(page)).substring(2 * (3 + 1 + 4 + 4));

        assertThat(hex(new SGmViewItemlist.Header("A", 80, 1)))
                .isEqualTo("9a" + "01" + "41000000" + "50000000" + "0000" + "01000000");
        assertThat(hex(new SGmViewItemlist.Page(page))).isEqualTo("9a" + "02" + "01000000" + "01000000" + bytes);
        assertThat(hex(new SGmViewWarehouseWithdrawList.Header("A", 70, 1)))
                .isEqualTo("9b" + "01" + "41000000" + "4600000000000000" + "01000000");
        assertThat(hex(new SGmViewWarehouseWithdrawList.Page(List.of(item))))
                .isEqualTo("9b" + "02" + "01000000" + "01000000" + bytes + "07000000");
    }

    @Test
    void petPackets_shouldReadWhatTheClientSends() {
        final CGiveItemToPet give = new CGiveItemToPet(7, 2);
        assertThat(hex(give)).isEqualTo("95" + "07000000" + "0200000000000000");
        assertThat(CGiveItemToPet.decode(written(give).skipBytes(1))).isEqualTo(give);
        final CGetItemFromPet take = new CGetItemFromPet(7, 2);
        assertThat(hex(take)).isEqualTo("2c" + "07000000" + "0200000000000000" + "00000000");
        assertThat(CGetItemFromPet.decode(written(take).skipBytes(1))).isEqualTo(take);
        final CPetUseItem use = new CPetUseItem(7);
        assertThat(hex(use)).isEqualTo("94" + "07000000");
        assertThat(CPetUseItem.decode(written(use).skipBytes(1))).isEqualTo(use);
        final CPetGetItem pickUp = new CPetGetItem(7);
        assertThat(hex(pickUp)).isEqualTo("98" + "07000000");
        assertThat(CPetGetItem.decode(written(pickUp).skipBytes(1))).isEqualTo(pickUp);
    }

    @Test
    void autoSoulshot_shouldNameTheKindOfTheShot() {
        assertThat(hex(new SExAutoSoulshot(1463, false, AutoShotKind.SUMMON_SPIRITSHOT)))
                .isEqualTo("fe0c00" + "b7050000" + "00000000" + "03000000");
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
