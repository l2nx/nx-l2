/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.shop.command.BuyFromShop;
import app.l2nx.highfive.shop.command.ExchangeByList;
import app.l2nx.highfive.shop.command.SellToShop;
import app.l2nx.highfive.shop.command.TakeRefund;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GameSettings.INVENTORY")
class ShopDecodersTest {
    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=2", "slots.others=2", "slots.game-master=2");

    @AfterEach
    void restore() {
        slots.close();
    }

    @Test
    void deals_shouldReadTheListAndItsRows() {
        assertThat(ShopDecoders.buy(
                        list(2).writeIntLE(57).writeLongLE(3).writeIntLE(58).writeLongLE(1), null))
                .isEqualTo(new BuyFromShop(9, List.of(new BuyFromShop.Line(57, 3), new BuyFromShop.Line(58, 1))));
        assertThat(ShopDecoders.sell(list(1).writeIntLE(7).writeIntLE(57).writeLongLE(3), null))
                .isEqualTo(new SellToShop(9, List.of(new SellToShop.Line(7, 3))));
        assertThat(ShopDecoders.refund(list(2).writeIntLE(1).writeIntLE(0), null))
                .isEqualTo(new TakeRefund(9, List.of(1, 0)));
    }

    @ParameterizedTest(name = "{0} rows named, {1} of the item {2}")
    @CsvSource({"0, 1, 57", "2, 1, 57", "3, 1, 57", "-1, 1, 57", "1, 0, 57", "1, -1, 57", "1, 1, 0"})
    void deals_shouldRefuseWhatNoClientSends(int rows, long count, int item) {
        assertThatThrownBy(() -> ShopDecoders.buy(list(rows).writeIntLE(item).writeLongLE(count), null))
                .isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> ShopDecoders.sell(
                        list(rows).writeIntLE(item).writeIntLE(57).writeLongLE(count), null))
                .isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void refund_shouldRefuseMoreRowsThanAPacketMayHave() {
        assertThatThrownBy(() ->
                        ShopDecoders.refund(list(3).writeIntLE(0).writeIntLE(1).writeIntLE(2), null))
                .isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void exchange_shouldReadTheLineAndTheAmount() {
        assertThat(ShopDecoders.exchange(line(200_004, 3), null)).isEqualTo(new ExchangeByList(9, 200_004, 3));
        assertThatThrownBy(() -> ShopDecoders.exchange(line(200_004, 0), null))
                .isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> ShopDecoders.exchange(list(1), null)).isInstanceOf(PacketDecodeException.class);
    }

    private static ByteBuf line(int entry, long amount) {
        return Unpooled.buffer()
                .writeIntLE(9)
                .writeIntLE(entry)
                .writeLongLE(amount)
                .writeShortLE(4)
                .writeZero(12);
    }

    private static ByteBuf list(int rows) {
        return Unpooled.buffer().writeIntLE(9).writeIntLE(rows);
    }
}
