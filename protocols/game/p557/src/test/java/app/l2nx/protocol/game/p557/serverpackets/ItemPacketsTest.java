/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Frames captured from an Essence 557 server after entering the world, a fresh character with nine items. */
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
