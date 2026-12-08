/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import app.l2nx.codec.PacketDecodeException;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Frames captured from an Essence 557 server after entering the world: a fresh character with nine items, and a
 * level 15 character with twenty items, armor worn, recorded by a headless session.
 */
class ItemPacketsTest {
    private static final String HEADER = "11010000000009000000";

    private static final String PAGE =
            "110209000000090000000200a8ef79109a290000000500000000000000050000000000000000000000000001ffffffff"
                    + "f1d8ffff010000feff00000000000000000000000000000200abef7910069c0100010100000000000000050000000000"
                    + "000000000000000001fffffffff1d8ffff000000feff00000000000000000000000000000200aaef791079620a000201"
                    + "00000000000000050000000000000000000000000001fffffffff1d8ffff010000feff00000000000000000000000000"
                    + "000200adef79103381010003e803000000000000050000000000000000000000000001fffffffff1d8ffff010000feff"
                    + "00000000000000000000000000000200dc6509111a67010004de01000000000000050000000000000000000000000001"
                    + "fffffffff1d8ffff010000feff00000000000000000000000000000200a6ef791092600a0005c8000000000000000500"
                    + "00000000000000000000000001fffffffff1d8ffff010000feff00000000000000000000000000000200aeef7910e180"
                    + "0100ff0100000000000000000001000040000000000000000001fffffffff1d8ffff010000feff000000000000000000"
                    + "00000000000200afef7910a9010000ff0100000000000000010001000004000000000000000001fffffffff1d8ffff01"
                    + "0000feff00000000000000000000000000000200b0ef7910cd010000ff01000000000000000100010000080000000000"
                    + "00000001fffffffff1d8ffff010000feff0000000000000000000000000000";

    private static final String INVENTORY_UPDATE =
            "2100010000000100000002000200dc6509111a67010004dc01000000000000050000000000000000000000000001ffff"
                    + "fffff1d8ffff010000feff0000000000000000000000000000";

    private static final String RECORDED_HEADER = "11010000000014000000";

    private static final String RECORDED_PAGE =
            "110214000000140000000200416c4210ab720100000100000000000000050000000000000000000000000001ffffffff"
                    + "f1d8ffff010000feff000000000000000000000000000002003a6c42109a290000010500000000000000050000000000"
                    + "000000000000000001fffffffff1d8ffff010000feff000000000000000000000000000002003b6c421079620a000201"
                    + "00000000000000050000000000000000000000000001fffffffff1d8ffff010000feff00000000000000000000000000"
                    + "000200396c421092600a0003c800000000000000050000000000000000000000000001fffffffff1d8ffff010000feff"
                    + "00000000000000000000000000000200af7d421017670100044903000000000000050000000000000000000000000001"
                    + "fffffffff1d8ffff010000feff000000000000000000000000000002003c6c42107f610a000501000000000000000500"
                    + "00000000000000000000000001ffffffff00000000010000feff000000000000000000000000000002003d6c42103381"
                    + "010006e803000000000000050000000000000000000000000001fffffffff1d8ffff010000feff000000000000000000"
                    + "00000000000200406c4210b6740100ff0100000000000000000001000040000000000000000001fffffffff1d8ffff01"
                    + "0000feff000000000000000000000000000002004e89421039000000079c000000000000000400000000000000000000"
                    + "00000001fffffffff1d8ffff010000feff000000000000000000000000000002001b9542100867010008e80300000000"
                    + "0000050000000000000000000000000001fffffffff1d8ffff010000feff00000000000000000000000000000200f09f"
                    + "42100ac20000090600000000000000050000000000000000000000000001fffffffff1d8ffff010000feff0000000000"
                    + "000000000000000000020057d54210aa8001000a0100000000000000020000000600000000000000000001fffffffff1"
                    + "d8ffff010000feff000000000000000000000000000002003e6c42107a040000ff010000000000000001000100000400"
                    + "0000000000000001fffffffff1d8ffff010000feff0000000000000000000000000000020058d54210ab8001000b0100"
                    + "000000000000020000000600000000000000000001fffffffff1d8ffff010000feff0000000000000000000000000000"
                    + "02003f6c42107b040000ff0100000000000000010001000008000000000000000001fffffffff1d8ffff010000feff00"
                    + "00000000000000000000000000020059d54210ac8001000c0100000000000000020000003000000000000000000001ff"
                    + "fffffff1d8ffff010000feff000000000000000000000000000002005ad54210ad8001000d0100000000000000020000"
                    + "003000000000000000000001fffffffff1d8ffff010000feff000000000000000000000000000002005bd54210ae8001"
                    + "000e0100000000000000020000000800000000000000000001fffffffff1d8ffff010000feff00000000000000000000"
                    + "0000000002002f0443101b6301000f6400000000000000050000000000000000000000000001fffffffff1d8ffff0100"
                    + "00feff0000000000000000000000000000020030044310d70b000010f401000000000000050000000000000000000000"
                    + "000001fffffffff1d8ffff010000feff0000000000000000000000000000";

    private static final String RECORDED_REMOVAL =
            "21000100000001000000030002003c6c42107f610a00000000000000000000050000000000000000000000000001ffff"
                    + "ffff00000000010000feff0000000000000000000000000000";

    @Nested
    class ItemListCodec {
        @Test
        void read_shouldMatchTheCapturedHeader() {
            final ItemList actual = read(HEADER.substring(2), ItemList::read);

            assertThat(actual).isEqualTo(new ItemList.Header(false, null, List.of(), 9));
            assertThat(written(actual::write)).isEqualTo(HEADER);
        }

        @Test
        void read_shouldMatchTheCapturedPage() {
            final ItemList.Page actual = (ItemList.Page) read(PAGE.substring(2), ItemList::read);

            assertThat(actual.total()).isEqualTo(9);
            assertThat(actual.items()).hasSize(9);
            assertThat(actual.items().getFirst())
                    .isEqualTo(Item.builder()
                            .objectId(0x1079efa8)
                            .itemId(10650)
                            .slot(0)
                            .count(5)
                            .type2(5)
                            .reserved(1)
                            .mana(-1)
                            .timeSec(-9999)
                            .available(true)
                            .attribute(new Item.Attribute(-2, 0, List.of(0, 0, 0, 0, 0, 0)))
                            .build());
            assertThat(actual.items().get(1).available()).isFalse();
            assertThat(actual.items().get(3).count()).isEqualTo(1000);
            assertThat(actual.items().get(6))
                    .extracting(Item::slot, Item::equipped, Item::bodyPart, Item::type2)
                    .containsExactly(0xFF, 1, 0x4000L, 0);
            assertThat(written(actual::write)).isEqualTo(PAGE);
        }

        @Test
        void read_shouldMatchTheRecordedPage_whenTheCharacterWearsArmor() {
            final ItemList.Page actual = (ItemList.Page) read(RECORDED_PAGE.substring(2), ItemList::read);

            assertThat(read(RECORDED_HEADER.substring(2), ItemList::read))
                    .isEqualTo(new ItemList.Header(false, null, List.of(), 20));
            assertThat(actual.total()).isEqualTo(20);
            assertThat(actual.items()).hasSize(20);
            assertThat(actual.items())
                    .filteredOn(item -> item.equipped() == 1)
                    .extracting(Item::itemId, Item::type2, Item::bodyPart)
                    .containsExactlyInAnyOrder(
                            tuple(95414, 0, 0x4000L), tuple(1146, 1, 0x400L), tuple(1147, 1, 0x800L));
            assertThat(written(actual::write)).isEqualTo(RECORDED_PAGE);
        }

        @Test
        void read_shouldReadTheItemBlock_whenTheHeaderCarriesIt() {
            final ItemList.Header header = new ItemList.Header(true, 1, List.of(57, 1060), 3);

            assertThat(read(written(header::write).substring(2), ItemList::read))
                    .isEqualTo(header);
        }

        @Test
        void read_shouldRefuse_whenThePartIsUnknown() {
            assertThatThrownBy(() -> read("03", ItemList::read))
                    .isInstanceOf(PacketDecodeException.class)
                    .hasMessageContaining("part 3");
        }
    }

    @Nested
    class InventoryUpdateCodec {
        @Test
        void read_shouldMatchTheCapturedFrame() {
            final InventoryUpdate actual = read(INVENTORY_UPDATE.substring(2), InventoryUpdate::read);

            assertThat(actual.changes()).hasSize(1);
            assertThat(actual.changes().getFirst().type()).isEqualTo(InventoryUpdate.ChangeType.MODIFIED);
            assertThat(actual.changes().getFirst().item())
                    .extracting(Item::objectId, Item::itemId, Item::count)
                    .containsExactly(0x110965dc, 91930, 476L);
            assertThat(written(actual::write)).isEqualTo(INVENTORY_UPDATE);
        }

        @Test
        void read_shouldMatchTheRecordedRemoval() {
            final InventoryUpdate actual = read(RECORDED_REMOVAL.substring(2), InventoryUpdate::read);

            assertThat(actual.changes())
                    .singleElement()
                    .extracting(
                            InventoryUpdate.Change::type,
                            change -> change.item().itemId(),
                            change -> change.item().count())
                    .containsExactly(InventoryUpdate.ChangeType.REMOVED, 680319, 0L);
            assertThat(written(actual::write)).isEqualTo(RECORDED_REMOVAL);
        }

        @Test
        void read_shouldRefuse_whenTheChangeIsUnknown() {
            final String frame = INVENTORY_UPDATE.substring(2).replaceFirst("0200", "0400");

            assertThatThrownBy(() -> read(frame, InventoryUpdate::read))
                    .isInstanceOf(PacketDecodeException.class)
                    .hasMessageContaining("change 4");
        }
    }

    @Nested
    class ItemCodec {
        @Test
        void write_shouldReadBack_whenEveryOptionalPartIsPresent() {
            final Item item = Item.builder()
                    .objectId(7)
                    .itemId(6579)
                    .slot(0xFF)
                    .count(1)
                    .equipped(1)
                    .bodyPart(0x4000)
                    .enchantLevel(16)
                    .mana(-1)
                    .timeSec(-9999)
                    .available(true)
                    .augmentation(new Item.Augmentation(24000, 24100, 0))
                    .attribute(new Item.Attribute(0, 150, List.of(0, 0, 0, 0, 0, 0)))
                    .visualId(9999)
                    .ensoul(new Item.Ensoul(List.of(11, 12), List.of(30)))
                    .reuseDelaySec(30)
                    .petEvolve(new Item.PetEvolve(1, 2, 0, 0, 16025, 1_000_000L))
                    .blessed(true)
                    .build();
            final ItemList.Page page = new ItemList.Page(1, List.of(item));

            assertThat(read(written(page::write).substring(2), ItemList::read)).isEqualTo(page);
        }

        @Test
        void read_shouldReadTheReuseDelay_whenTheMaskCarriesIt() {
            final String frame = "0201000000010000001000" + "07000000b319000000" + "0100000000000000" + "0500"
                    + "0000" + "0000000000000000" + "0000" + "00" + "ffffffff" + "f1d8ffff" + "01" + "0000"
                    + "1e000000";

            final ItemList.Page actual = (ItemList.Page) read(frame, ItemList::read);

            assertThat(actual.items().getFirst())
                    .extracting(Item::itemId, Item::count, Item::reuseDelaySec)
                    .containsExactly(6579, 1L, 30);
            assertThat(written(actual::write)).isEqualTo("11" + frame);
        }

        @Test
        void read_shouldRefuse_whenTheMaskHasAnUnknownPart() {
            final String frame = PAGE.substring(2).replaceFirst("0200a8ef7910", "2200a8ef7910");

            assertThatThrownBy(() -> read(frame, ItemList::read))
                    .isInstanceOf(PacketDecodeException.class)
                    .hasMessageContaining("0x22");
        }
    }
}
